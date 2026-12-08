package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.BetOrderDto;
import com.albadiego.breakmarket.dto.BetTicketDto;
import com.albadiego.breakmarket.dto.CreateBetOrderDto;
import com.albadiego.breakmarket.dto.CreateBetTicketDto;
import com.albadiego.breakmarket.events.BetRateUpdatedEvent;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.model.*;
import com.albadiego.breakmarket.repository.*;
import com.albadiego.breakmarket.utils.enums.BetOrderStatus;
import com.albadiego.breakmarket.utils.enums.BetOrderType;
import com.albadiego.breakmarket.utils.enums.BetState;
import com.albadiego.breakmarket.utils.enums.TicketState;
import com.albadiego.breakmarket.utils.specifications.BetOrderSpecification;
import com.albadiego.breakmarket.utils.specifications.TicketSpecification;
import lombok.RequiredArgsConstructor;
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
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("isAuthenticated()")
public class BetOrderService {
    private final BetRepository betRepository;
    private final UserRepository userRepository;
    private final BetOptionRepository betOptionRepository;
    private final BetTicketRepository ticketRepository;
    private final BetOrderRepository betOrderRepository;

    @PostAuthorize("hasRole('ADMIN') or @userAuthorization.authorize(authentication.principal, returnObject.userUUID)")
    public BetOrderDto findById(UUID betUUID, UUID orderUUID) throws BetNotFoundException, BetOrderNotFoundException {
        // Comprobar que existe la apuesta a la que pertenece el pedido
        boolean existsBet = betRepository.existsById(betUUID);
        if(!existsBet){
            throw new BetNotFoundException(betUUID);
        }

        BetOrderDto order = betOrderRepository.findById(orderUUID).map(BetOrderDto::from)
                .orElseThrow(() -> new BetOrderNotFoundException(orderUUID));

        // El pedido debe pertenecer a la apuesta indicada en la ruta
        if (!order.betUUID().equals(betUUID)) {
            throw new BetOrderNotFoundException(orderUUID);
        }

        return order;
    }

    @PreAuthorize("hasRole('ADMIN') or @userAuthorization.authorize(authentication.principal, #userUuid)")
    public List<BetOrderDto> findByUser(UUID userUuid) {
        requireUser(userUuid);
        return betOrderRepository.findByUser_Uuid(userUuid).stream().map(BetOrderDto::from).toList();
    }

    @PreAuthorize("hasRole('ADMIN')")
    public Page<BetOrderDto> findByBet(
            UUID betUuid,
            UUID option,
            BetOrderType orderType,
            BetOrderStatus orderStatus,
            LocalDate dateStart,
            LocalDate dateEnd,
            Pageable page
    ) throws BetNotFoundException{
        // Obligar a que se especifique un bet UUID
        requireBet(betUuid);

        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<BetOrder> optionFilter = BetOrderSpecification.orderOptionEquals(option);
        Specification<BetOrder> betFilter = BetOrderSpecification.orderBetUuidEquals(betUuid);
        Specification<BetOrder> orderTypeFilter = BetOrderSpecification.orderTypeEquals(orderType);
        Specification<BetOrder> orderStatusFilter = BetOrderSpecification.orderStatusEquals(orderStatus);
        Specification<BetOrder> orderDateStartFilter = BetOrderSpecification.orderDateStarts(dateStart);
        Specification<BetOrder> orderDateEndFilter = BetOrderSpecification.orderDateEnds(dateEnd);

        Specification<BetOrder> specification = Specification.where(betFilter)
                .and(optionFilter)
                .and(orderTypeFilter)
                .and(orderStatusFilter)
                .and(orderDateStartFilter)
                .and(orderDateEndFilter);

        Page<BetOrder> results = betOrderRepository.findAll(specification, page);

        // Devolver los resultados como DTO
        return results.map(BetOrderDto::from);
    }

    // Solo usuarios autenticados
    @Transactional
    public BetOrderDto create(UUID betUUID, UUID userUUID, CreateBetOrderDto createBetOrderDto) throws BetNotFoundException, UserNotFoundException, BetOptionNotFoundException, BetClosedException {
        // Comprobar que la apuesta existe
        Bet bet = betRepository.findByIdForUpdate(betUUID)
                .orElseThrow(() -> new BetNotFoundException(betUUID));

        BetOption selectedOption = betOptionRepository.findByIdForUpdate(createBetOrderDto.optionUUID())
                .orElseThrow(() -> new BetOptionNotFoundException(createBetOrderDto.optionUUID()));
        if (selectedOption.getBet() == null || !bet.getUuid().equals(selectedOption.getBet().getUuid())) {
            throw new BetOptionNotFoundException(createBetOrderDto.optionUUID());
        }

        // La identidad del usuario sale del JWT, nunca del cuerpo de la petición.
        // Los bloqueos siguen el mismo orden que en las compras directas.
        User user = userRepository.findByIdForUpdate(userUUID)
                .orElseThrow(() -> new UserNotFoundException(userUUID));

        // Comprobar que el estado de la Bet es OPEN
        if(!bet.getState().equals(BetState.ACTIVE)) {
            throw new BetClosedException(bet.getUuid());
        }

        // Comprobar que la apuesta no ha pasado ya su fecha de cierre
        if(bet.getEndDate() == null || bet.getEndDate().isBefore(Instant.now())) {
            throw new BetClosedException(bet.getUuid());
        }

        // Crear el pedido
        BetOrder order = new BetOrder();
        order.setUser(user);
        order.setBet(bet);
        order.setOption(selectedOption);
        order.setTargetRate(createBetOrderDto.targetRate());
        order.setQuantity(createBetOrderDto.quantity());
        order.setOrderType(createBetOrderDto.order());
        order.setCreatedDate(Instant.now());
        order.setStatus(BetOrderStatus.PENDING);

        // Comprobar si se cumple la condición en el momento de su creación
        BetOrderType orderType = createBetOrderDto.order();
        BigDecimal targetRate = createBetOrderDto.targetRate();

        if(orderType.equals(BetOrderType.BUY_HIGHER)) {
            // Comprobar si el precio cumple la condición
            if(selectedOption.getCurrentRate().compareTo(targetRate) > 0) {
                // Comprar la posición por el precio actual
                buyPosition(bet, selectedOption, user, order);
            }
        }
        else {
            // Comprobar si el precio cumple la condición
            if(selectedOption.getCurrentRate().compareTo(targetRate) < 0) {
                // Comprar la posición por el precio actual
                buyPosition(bet, selectedOption, user, order);
            }
        }

        // Insertar el pedido en la base de datos
        BetOrder savedOrder = betOrderRepository.save(order);

        // Devolver el pedido realizado
        return BetOrderDto.from(savedOrder);
    }

    @Transactional
    public BetTicket buyPosition(Bet bet, BetOption option, User user, BetOrder order) throws NotEnoughCoinsException {
        // Bloquear apuesta, opción y usuario para que la ejecución sea atómica
        Bet managedBet = betRepository.findByIdForUpdate(bet.getUuid())
                .orElseThrow(() -> new BetNotFoundException(bet.getUuid()));
        if (managedBet.getState() != BetState.ACTIVE || managedBet.getEndDate() == null || !managedBet.getEndDate().isAfter(Instant.now())) {
            throw new BetClosedException(managedBet.getUuid());
        }
        BetOption managedOption = betOptionRepository.findByIdForUpdate(option.getUuid())
                .orElseThrow(() -> new BetOptionNotFoundException(option.getUuid()));
        User managedUser = userRepository.findByIdForUpdate(user.getUuid())
                .orElseThrow(() -> new UserNotFoundException(user.getUuid()));

        // El coste del ticket son las fichas apostadas (quantity)
        BigDecimal totalAmount = BigDecimal.valueOf(order.getQuantity());
        if (managedUser.getCoins().compareTo(totalAmount) < 0) {
            throw new NotEnoughCoinsException(managedUser.getCoins(), totalAmount);
        }

        // Actualizar el número de monedas del usuario
        managedUser.setCoins(managedUser.getCoins().subtract(totalAmount));
        userRepository.save(managedUser);

        // Actualizar el número de opciones asociadas a una opción
        managedOption.setTotalPool(managedOption.getTotalPool().add(totalAmount));

        // Obtener el pool total del mercado
        BigDecimal totalPool = managedBet.getBetOptions().stream()
                .map(BetOption::getTotalPool)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Actualizar las cuotas decimales: currentRate = pool total / pool de la opción
        for (BetOption op : managedBet.getBetOptions()) {
            if (op.getTotalPool().compareTo(BigDecimal.ZERO) == 0) {
                op.setCurrentRate(BigDecimal.ZERO);
            } else {
                op.setCurrentRate(totalPool.divide(op.getTotalPool(), 4, RoundingMode.HALF_UP));
            }
        }

        // Crear el ticket para el usuario con la cuota decimal vigente
        BetTicket ticket = new BetTicket();
        ticket.setUser(managedUser);
        ticket.setBet(managedBet);
        ticket.setOption(managedOption);
        ticket.setRate(managedOption.getCurrentRate().floatValue());
        ticket.setQuantity(order.getQuantity());
        ticket.setState(TicketState.PENDING);
        ticket.setCreatedDate(Instant.now());

        // Guardar el ticket en la base de datos
        BetTicket createdTicket = ticketRepository.save(ticket);

        // Guardar la apuesta modificada
        betRepository.save(managedBet);

        // Actualizar el estado del pedido
        order.setStatus(BetOrderStatus.COMPLETED);
        order.setResolvedDate(Instant.now());
        order.setBetTicket(createdTicket);

        // Devolver el ticket comprado
        return createdTicket;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAuthorization.authorizeOrderOwner(authentication.principal, #orderUUID)")
    public BetOrderDto delete(UUID betUUID, UUID orderUUID) throws BetNotFoundException, BetOrderNotFoundException, BetOrderAlreadyExecutedException {
        // Comprobar que existe la apuesta indicada
        Bet bet = betRepository.findById(betUUID)
                .orElseThrow(() -> new BetNotFoundException(betUUID));

        // Comprobar que existe el pedido solicitado
        BetOrder order = betOrderRepository.findById(orderUUID)
                .orElseThrow(() -> new BetOrderNotFoundException(orderUUID));

        // El pedido debe pertenecer a la apuesta indicada en la ruta
        if (!order.getBet().getUuid().equals(betUUID)) {
            throw new BetOrderNotFoundException(orderUUID);
        }

        // Comprobar que el pedido no ha sido ejecutado
        if(!order.getStatus().equals(BetOrderStatus.PENDING)) {
            throw new BetOrderAlreadyExecutedException(orderUUID);
        }

        // Eliminar el pedido de la base de datos
        betOrderRepository.delete(order);

        // Devuelve el pedido eliminado
        return BetOrderDto.from(order);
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
