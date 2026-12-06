package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.BetTicketDto;
import com.albadiego.breakmarket.dto.CreateBetTicketDto;
import com.albadiego.breakmarket.events.BetRateUpdatedEvent;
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
import com.albadiego.breakmarket.utils.enums.TicketState;
import com.albadiego.breakmarket.utils.specifications.BetSpecification;
import com.albadiego.breakmarket.utils.specifications.TicketSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.domain.Specification;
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
public class BetTicketService {
    private final BetRepository betRepository;
    private final UserRepository userRepository;
    private final BetOptionRepository optionRepository;
    private final BetTicketRepository ticketRepository;
    private final ApplicationEventPublisher eventPublisher;

    public BetTicketDto findById(UUID uuid) {
        return ticketRepository.findById(uuid).map(this::toDto)
                .orElseThrow(() -> new BetTicketNotFoundException(uuid));
    }

    public List<BetTicket> findByUser(UUID userUuid) {
        requireUser(userUuid);
        return ticketRepository.findByUserUuid(userUuid);
    }

    public List<BetTicketDto> findTicketsByUser(UUID userUuid) {
        return ticketRepository.findByUserUuid(userUuid).stream()
                .map(this::toDto)
                .toList();
    }

    public List<BetTicketDto> findByBet(UUID betUuid, LocalDate date, UUID authorID, UUID option) {
        // Obligar a que se especifique un bet UUID
        requireBet(betUuid);

        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<BetTicket> betFilter = TicketSpecification.ticketBetUuidEquals(betUuid);
        Specification<BetTicket> authorFilter = TicketSpecification.ticketUserUuidEquals(authorID);
        Specification<BetTicket> optionFilter = TicketSpecification.ticketOptionTypeEquals(option);
        Specification<BetTicket> dateFilter = TicketSpecification.ticketCreatedDateAfterOrEqual(date);

        Specification<BetTicket> specification = Specification.where(betFilter)
                .and(authorFilter)
                .and(optionFilter)
                .and(dateFilter);

        List<BetTicket> results =  ticketRepository.findAll(specification);

        // Devolver los resultados como DTO
        return results
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public BetTicketDto create(UUID betUuid, CreateBetTicketDto createBetTicketDto, UUID userUuid) throws BetOptionNotFoundException, BetClosedException, InvalidBetTicketQuantityException, NotEnoughCoinsException {
        // Comprobar que la apuesta existe
        Bet bet = requireBet(betUuid);

        // Comprobar que el usuario existe (identidad tomada del JWT, no del body)
        User user = requireUser(userUuid);

        // Bloquear la opción para que dos compras concurrentes no se pisen al
        // actualizar el pool (sin necesidad de migración ni @Version)
        BetOption selectedOption = optionRepository.findByIdForUpdate(createBetTicketDto.optionUUID())
                .orElseThrow(() -> new BetOptionNotFoundException(createBetTicketDto.optionUUID()));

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

        // Comprobar que la cantidad especificada es
        Integer quantity = createBetTicketDto.quantity();
        if (quantity == null || quantity <= 0) {
            throw new InvalidBetTicketQuantityException(quantity);
        }

        // El coste del ticket son las monedas apostadas
        BigDecimal totalAmount = BigDecimal.valueOf(quantity);
        if (user.getCoins().compareTo(totalAmount) < 0) {
            throw new NotEnoughCoinsException(user.getCoins(), totalAmount);
        }

        // Actualizar el número de monedas del usuario
        user.setCoins(user.getCoins().subtract(totalAmount));
        userRepository.save(user);

        // Crear el ticket para el usuario
        BetTicket ticket = new BetTicket();
        ticket.setUser(user);
        ticket.setBet(bet);
        ticket.setOption(selectedOption);
        ticket.setRate(selectedOption.getCurrentRate().floatValue());
        ticket.setQuantity(quantity);
        ticket.setState(TicketState.PENDING);
        ticket.setCreatedDate(Instant.now());

        // Guardar el ticket en la base de datos
        BetTicket createdTicket = ticketRepository.save(ticket);

        // Actualizar el pool de la opción elegida
        selectedOption.setTotalPool(selectedOption.getTotalPool() + quantity);

        // Obtener el pool total del mercado
        int totalPool = bet.getBetOptions().stream()
                .mapToInt(BetOption::getTotalPool)
                .sum();

        // Recalcular las cuotas decimales: rate = totalPool / pool de la opción (siempre >= 1)
        for (BetOption option: bet.getBetOptions()) {
            BigDecimal rate = option.getTotalPool() <= 0
                    ? BigDecimal.valueOf(totalPool)
                    : BigDecimal.valueOf(totalPool)
                            .divide(BigDecimal.valueOf(option.getTotalPool()), 4, RoundingMode.HALF_UP);
            option.setCurrentRate(rate.max(BigDecimal.ONE));
        }

        // Guardar la apuesta modificada
        Bet savedBet = betRepository.save(bet);

        // Emitir el evento de actualización del precio una vez que ha sido guardado en la BD
        eventPublisher.publishEvent(new BetRateUpdatedEvent(
                savedBet.getUuid(),
                savedBet.getBetOptions(),
                Instant.now()
        ));

        // Devolver el ticket creado
        return toDto(createdTicket);
    }

    @Transactional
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
            return toDto(ticket);
        }

        if (targetState == TicketState.REDEEMED) {
            BigDecimal payout = BigDecimal.valueOf(ticket.getQuantity())
                    .multiply(BigDecimal.valueOf(ticket.getRate().doubleValue()))
                    .setScale(2, RoundingMode.HALF_UP);
            User user = ticket.getUser();
            user.setCoins(user.getCoins().add(payout));
            userRepository.save(user);
        }

        ticket.setState(targetState);
        ticket.setResolvedDate(Instant.now());
        return toDto(ticketRepository.save(ticket));
    }

    private User requireUser(UUID uuid) {
        return userRepository.findById(uuid)
                .orElseThrow(() -> new UserNotFoundException(uuid));
    }

    private Bet requireBet(UUID uuid) {
        return betRepository.findById(uuid)
                .orElseThrow(() -> new BetNotFoundException(uuid));
    }

    private BetTicketDto toDto(BetTicket ticket) {
        return new BetTicketDto(
                ticket.getUuid(),
                ticket.getUser().getUuid(),
                ticket.getBet().getUuid(),
                ticket.getOption().getUuid(),
                ticket.getRate(),
                ticket.getQuantity(),
                ticket.getState(),
                ticket.getCreatedDate(),
                ticket.getResolvedDate()
        );
    }
}
