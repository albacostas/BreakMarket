package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.BetDto;
import com.albadiego.breakmarket.dto.BetOptionDto;
import com.albadiego.breakmarket.dto.BetTicketDto;
import com.albadiego.breakmarket.dto.CreateBetTicketDto;
import com.albadiego.breakmarket.events.BetClosedEvent;
import com.albadiego.breakmarket.events.BetRateUpdatedEvent;
import com.albadiego.breakmarket.events.BetUpdateEvent;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.BetTicket;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.BetOptionRepository;
import com.albadiego.breakmarket.repository.BetTicketRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import com.albadiego.breakmarket.utils.enums.BetState;
import com.albadiego.breakmarket.utils.enums.BetUpdateType;
import com.albadiego.breakmarket.utils.enums.TicketState;
import com.albadiego.breakmarket.utils.specifications.BetSpecification;
import com.albadiego.breakmarket.utils.specifications.TicketSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("isAuthenticated()")
public class BetTicketService {
    private final BetRepository betRepository;
    private final UserRepository userRepository;
    private final BetOptionRepository optionRepository;
    private final BetTicketRepository ticketRepository;
    private final ApplicationEventPublisher eventPublisher;

    @PostAuthorize("hasRole('ADMIN') or @userAuthorization.authorize(authentication.principal, returnObject.userUuid)")
    public BetTicketDto findById(UUID betUUID, UUID ticketUUID) throws BetNotFoundException, BetTicketNotFoundException {
        // Comprobar que existe la apuesta especificada
        betRepository.findById(betUUID)
                .orElseThrow(() -> new BetNotFoundException(betUUID));

        BetTicket ticket = ticketRepository.findById(ticketUUID)
                .orElseThrow(() -> new BetTicketNotFoundException(ticketUUID));
        if (!ticket.getBet().getUuid().equals(betUUID)) {
            throw new BetTicketNotFoundException(ticketUUID);
        }
        return BetTicketDto.from(ticket);
    }

    @PreAuthorize("hasRole('ADMIN') or @userAuthorization.authorize(authentication.principal, #userUuid)")
    public List<BetTicketDto> findTicketsByUser(UUID userUuid) {
        return ticketRepository.findByUserUuid(userUuid).stream()
                .map(BetTicketDto::from)
                .toList();
    }

    // Solo usuarios autenticados
    public Page<BetTicketDto> findByBet(UUID betUuid, UUID option, LocalDate dateStart, LocalDate dateEnd, Pageable page) throws BetNotFoundException {
        // Obligar a que se especifique un bet UUID
        requireBet(betUuid);

        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<BetTicket> betFilter = TicketSpecification.ticketBetUuidEquals(betUuid);
        Specification<BetTicket> optionFilter = TicketSpecification.ticketOptionTypeEquals(option);
        Specification<BetTicket> dateFilterStart = TicketSpecification.ticketDateRangeStarts(dateStart);
        Specification<BetTicket> dateFilterEnd = TicketSpecification.ticketDateRangeEnds(dateEnd);

        Specification<BetTicket> specification = Specification.where(betFilter)
                .and(optionFilter)
                .and(dateFilterStart)
                .and(dateFilterEnd);

        Page<BetTicket> results = ticketRepository.findAll(specification, page);

        // Devolver los resultados como DTO
        return results.map(BetTicketDto::from);
    }

    // Solo usuarios autenticados
    @Transactional
    public BetTicketDto create(UUID betUuid, CreateBetTicketDto createBetTicketDto, UUID userUuid) throws BetNotFoundException, BetOptionNotFoundException, BetClosedException, InvalidBetTicketQuantityException, NotEnoughCoinsException {
        // Comprobar que la apuesta existe
        Bet bet = betRepository.findByIdForUpdate(betUuid)
                .orElseThrow(() -> new BetNotFoundException(betUuid));

        // Bloquear la opción para que dos compras concurrentes no se pisen al
        // actualizar el pool (sin necesidad de migración ni @Version)
        BetOption selectedOption = optionRepository.findByIdForUpdate(createBetTicketDto.optionUUID())
                .orElseThrow(() -> new BetOptionNotFoundException(createBetTicketDto.optionUUID()));

        // Bloquea el saldo después del mercado/opción para mantener un orden de bloqueo común.
        User user = userRepository.findByIdForUpdate(userUuid)
                .orElseThrow(() -> new UserNotFoundException(userUuid));

        // Comprobar que la opción pertenece a la apuesta
        if(selectedOption.getBet() == null
                || !bet.getUuid().equals(selectedOption.getBet().getUuid())) {
            throw new BetOptionNotFoundException(createBetTicketDto.optionUUID());
        }

        // Comprobar que el estado de la Bet es OPEN
        if(!bet.getState().equals(BetState.ACTIVE)) {
            throw new BetClosedException(bet.getUuid());
        }

        // No se pueden comprar tickets en mercados cuya fecha de cierre ya pasó
        if(bet.getEndDate() == null || bet.getEndDate().isBefore(Instant.now())) {
            throw new BetClosedException(bet.getUuid());
        }

        // El coste del ticket son las fichas apostadas (quantity)
        Integer quantity = createBetTicketDto.quantity();
        BigDecimal totalAmount = BigDecimal.valueOf(quantity);
        if (user.getCoins().compareTo(totalAmount) < 0) {
            throw new NotEnoughCoinsException(user.getCoins(), totalAmount);
        }

        // Capturar la cuota vigente ANTES de actualizar el pool (la que ve el usuario)
        BigDecimal rateBeforeBet = selectedOption.getCurrentRate();

        // Actualizar el número de monedas del usuario
        user.setCoins(user.getCoins().subtract(totalAmount));
        userRepository.save(user);

        // Actualizar el pool de la opción elegida
        selectedOption.setTotalPool(selectedOption.getTotalPool().add(totalAmount));

        // Obtener el pool total del mercado
        BigDecimal totalPool = bet.getBetOptions().stream()
                .map(BetOption::getTotalPool)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Recalcular las cuotas decimales: currentRate = pool total / pool de la opción.
        // Así, el premio de un ticket es quantity * currentRate.
        for (BetOption option: bet.getBetOptions()) {
            if(option.getTotalPool().compareTo(BigDecimal.ZERO) == 0) {
                option.setCurrentRate(BigDecimal.ZERO);
            }
            else{
                option.setCurrentRate(totalPool.divide(option.getTotalPool(), 4, RoundingMode.HALF_UP));
            }
        }

        // Crear el ticket para el usuario con la cuota vigente ANTES del bet
        // (la que el usuario vio al apostar). Así el ticket es coherente con lo mostrado.
        BetTicket ticket = new BetTicket();
        ticket.setUser(user);
        ticket.setBet(bet);
        ticket.setOption(selectedOption);
        ticket.setRate(rateBeforeBet.floatValue());
        ticket.setQuantity(quantity);
        ticket.setState(TicketState.PENDING);
        ticket.setCreatedDate(Instant.now());

        // Guardar el ticket en la base de datos
        BetTicket createdTicket = ticketRepository.save(ticket);

        // Guardar la apuesta modificada
        Bet savedBet = betRepository.save(bet);

        // Emitir el evento de notificación a los usuarios
        eventPublisher.publishEvent(new BetUpdateEvent(
                BetDto.from(bet),
                bet.getBetOptions().stream().map(BetOptionDto::from).toList(),
                BetUpdateType.NEW_TICKET,
                bet.getBetTickets().stream().map(it -> it.getUser().getUuid()).toList()
        ));

        // Emitir el evento de actualización del precio una vez que ha sido guardado en la BD
        eventPublisher.publishEvent(new BetRateUpdatedEvent(
                savedBet.getUuid(),
                savedBet.getBetOptions(),
                Instant.now()
        ));

        // Devolver el ticket creado
        return BetTicketDto.from(createdTicket);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public BetTicketDto resolve(UUID uuid, String state) {
        if (state == null || state.isBlank()) {
            throw new IllegalArgumentException("State is required");
        }

        TicketState targetState;
        try {
            targetState = TicketState.valueOf(state.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("State must be REDEEMED or LOST");
        }
        if (targetState != TicketState.REDEEMED && targetState != TicketState.LOST) {
            throw new IllegalArgumentException("State must be REDEEMED or LOST");
        }

        BetTicket ticket = ticketRepository.findById(uuid)
                .orElseThrow(() -> new BetTicketNotFoundException(uuid));

        // Idempotencia: un ticket ya resuelto no se vuelve a pagar
        if (ticket.getState() != TicketState.PENDING) {
            return BetTicketDto.from(ticket);
        }

        if (targetState == TicketState.REDEEMED) {
            BigDecimal rate = ticket.getOption().getCurrentRate();
            BigDecimal payout = BigDecimal.valueOf(ticket.getQuantity())
                    .multiply(rate)
                    .setScale(2, RoundingMode.HALF_UP);
            User user = ticket.getUser();
            user.setCoins(user.getCoins().add(payout));
            userRepository.save(user);
        }

        ticket.setState(targetState);
        ticket.setResolvedDate(Instant.now());
        return BetTicketDto.from(ticketRepository.save(ticket));
    }

    private User requireUser(UUID uuid) {
        return userRepository.findById(uuid)
                .orElseThrow(() -> new UserNotFoundException(uuid));
    }

    private Bet requireBet(UUID uuid) {
        return betRepository.findById(uuid)
                .orElseThrow(() -> new BetNotFoundException(uuid));
    }
}
