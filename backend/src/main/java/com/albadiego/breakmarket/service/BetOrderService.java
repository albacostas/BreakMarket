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
import org.springframework.data.jpa.domain.Specification;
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
public class BetOrderService {
    private final BetRepository betRepository;
    private final UserRepository userRepository;
    private final BetOptionRepository betOptionRepository;
    private final BetTicketRepository ticketRepository;
    private final BetOrderRepository betOrderRepository;


    public BetOrderDto findById(UUID betUUID, UUID orderUUID) throws BetOrderNotFoundException {
        BetOrder order = betOrderRepository.findById(orderUUID)
                .orElseThrow(() -> new BetOrderNotFoundException(orderUUID));

        // El pedido debe pertenecer a la apuesta indicada en la ruta
        if (!order.getBet().getUuid().equals(betUUID)) {
            throw new BetOrderNotFoundException(orderUUID);
        }

        return toDto(order);
    }

    public List<BetOrderDto> findByUser(UUID userUuid) {
        requireUser(userUuid);
        return betOrderRepository.findByUser_Uuid(userUuid).stream().map(this::toDto).toList();
    }

    public List<BetOrderDto> findByBet(UUID betUuid, UUID authorID, UUID option) {
        // Obligar a que se especifique un bet UUID
        requireBet(betUuid);

        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<BetOrder> betFilter = BetOrderSpecification.orderBetUuidEquals(betUuid);
        Specification<BetOrder> authorFilter = BetOrderSpecification.orderUserUuidEquals(authorID);
        Specification<BetOrder> optionFilter = BetOrderSpecification.orderOptionTypeEquals(option);

        Specification<BetOrder> specification = Specification.where(betFilter).and(authorFilter).and(optionFilter);

        List<BetOrder> results = betOrderRepository.findAll(specification);

        // Devolver los resultados como DTO
        return results
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public BetOrderDto create(UUID betUUID, CreateBetOrderDto createBetOrderDto, UUID userUUID) throws BetOptionNotFoundException, BetClosedException {
        // Comprobar que la apuesta existe
        Bet bet = requireBet(betUUID);

        // La identidad del usuario sale del JWT, nunca del cuerpo de la petición.
        // Se bloquea para que dos pedidos concurrentes no gasten las mismas monedas.
        User user = userRepository.findByIdForUpdate(userUUID)
                .orElseThrow(() -> new UserNotFoundException(userUUID));

        // Bloquear la opción y comprobar que pertenece a la apuesta
        BetOption selectedOption = betOptionRepository.findByIdForUpdate(createBetOrderDto.optionUUID())
                .orElseThrow(() -> new BetOptionNotFoundException(createBetOrderDto.optionUUID()));

        if (selectedOption.getBet() == null
                || !bet.getUuid().equals(selectedOption.getBet().getUuid())) {
            throw new BetOptionNotFoundException(createBetOrderDto.optionUUID());
        }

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
        order.setOrderType(BetOrderType.valueOf(createBetOrderDto.order()));
        order.setCreatedDate(Instant.now());
        order.setStatus(BetOrderStatus.PENDING);

        // Comprobar si se cumple la condición en el momento de su creación
        BetOrderType orderType = BetOrderType.valueOf(createBetOrderDto.order());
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
        return toDto(savedOrder);
    }

    @Transactional
    public BetTicket buyPosition(Bet bet, BetOption option, User user, BetOrder order) throws NotEnoughCoinsException {
        // Bloquear apuesta, opción y usuario para que la ejecución sea atómica
        Bet managedBet = betRepository.findByIdForUpdate(bet.getUuid())
                .orElseThrow(() -> new BetNotFoundException(bet.getUuid()));
        BetOption managedOption = betOptionRepository.findByIdForUpdate(option.getUuid())
                .orElseThrow(() -> new BetOptionNotFoundException(option.getUuid()));
        User managedUser = userRepository.findByIdForUpdate(user.getUuid())
                .orElseThrow(() -> new UserNotFoundException(user.getUuid()));

        // Comprobar que el usuario tiene las monedas suficientes
        BigDecimal totalAmount = managedOption.getCurrentRate().multiply(BigDecimal.valueOf(order.getQuantity()));
        if (managedUser.getCoins().compareTo(totalAmount) < 0) {
            // Update the order status
            order.setStatus(BetOrderStatus.FAILED);
            order.setErrorMessage("El usuario no tiene monedas suficientes para ejecutar el pedido");
            throw new NotEnoughCoinsException(managedUser.getCoins(), totalAmount);
        }

        // Actualizar el número de monedas del usuario
        managedUser.setCoins(managedUser.getCoins().subtract(totalAmount));
        userRepository.save(managedUser);

        // Crear el ticket para el usuario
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

        // Actualizar el número de opciones asociadas a una opción
        managedOption.setTotalPool(managedOption.getTotalPool() + order.getQuantity());

        // Obtener el número total de options
        Integer totalOptions = managedBet.getBetOptions().stream().map(BetOption::getTotalPool).reduce(0, Integer::sum);

        // Actualizar los rates de todas las opciones (cuota decimal = pool total / pool opción)
        for (BetOption op : managedBet.getBetOptions()) {
            BigDecimal rate = op.getTotalPool() <= 0
                    ? BigDecimal.valueOf(totalOptions)
                    : BigDecimal.valueOf(totalOptions)
                            .divide(BigDecimal.valueOf(op.getTotalPool()), 4, RoundingMode.HALF_UP);
            op.setCurrentRate(rate.max(BigDecimal.ONE));
        }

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
    public void delete(UUID betUUID, UUID orderUUID) throws BetOrderNotFoundException, BetOrderAlreadyExecutedException {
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
    }

    private User requireUser(UUID uuid) {
        return userRepository.findById(uuid)
                .orElseThrow(() -> new UserNotFoundException(uuid));
    }

    private Bet requireBet(UUID uuid) {
        return betRepository.findById(uuid)
                .orElseThrow(() -> new BetNotFoundException(uuid));
    }

    private BetOrderDto toDto(BetOrder order) {
        return new BetOrderDto(
                order.getUuid(),
                order.getUser().getUuid(),
                order.getBet().getUuid(),
                order.getOption().getUuid(),
                order.getCreatedDate(),
                order.getOrderType(),
                order.getTargetRate(),
                order.getQuantity(),
                order.getStatus(),
                order.getBetTicket() == null ? null : order.getBetTicket().getUuid(),
                order.getErrorMessage()
        );
    }
}
