package com.albadiego.breakmarket.events;

import com.albadiego.breakmarket.dto.BetOrderDto;
import com.albadiego.breakmarket.exceptions.BetClosedException;
import com.albadiego.breakmarket.exceptions.NotEnoughCoinsException;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.BetOrder;
import com.albadiego.breakmarket.repository.BetOrderRepository;
import com.albadiego.breakmarket.service.BetOrderService;
import com.albadiego.breakmarket.utils.enums.BetOrderStatus;
import com.albadiego.breakmarket.utils.enums.BetOrderType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class BetEventListener {
    private final BetOrderRepository betOrderRepository;
    private final BetOrderService betOrderService;
    private final ApplicationEventPublisher eventPublisher;


    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void whenBetRateUpdated(BetRateUpdatedEvent event) {
        // Obtener la lista de pedidos de apuesta para este evento
        List<BetOrder> orders = betOrderRepository.findByBet_Uuid(event.betUUID());

        // Filtrar los pedidos que aún siguen activos
        List<BetOrder> activeOrders = orders.stream().filter(o -> o.getStatus().equals(BetOrderStatus.PENDING)).toList();

        // Comprobar cuáles de los pedidos se cumplen con las nuevas condiciones, hasta que no cambie ninguno
        boolean hasChanged = true;
        List<BetOrder> updatedOrders = new ArrayList<>();
        List<BetOption> betOptions = event.options();

        while (hasChanged) {
            // Se comprueba mientras cambia para aplicar también las consecuencias de ejecutar los pedidos
            hasChanged = false;

            for (BetOrder order : activeOrders) {
                if (updatedOrders.contains(order)) {
                    continue;
                }

                // Localizar la opción actualizada del pedido por su UUID
                BetOption updatedOption = betOptions.stream()
                        .filter(option -> option.getUuid().equals(order.getOption().getUuid()))
                        .findFirst()
                        .orElse(null);

                if (updatedOption == null) {
                    continue;
                }

                // Comprobar si se cumple la condición
                boolean conditionMet = order.getOrderType().equals(BetOrderType.BUY_HIGHER)
                        ? updatedOption.getCurrentRate().compareTo(order.getTargetRate()) > 0
                        : updatedOption.getCurrentRate().compareTo(order.getTargetRate()) < 0;

                if (conditionMet) {
                    try {
                        // Comprar la posición por el precio actual
                        List<BetOption> newOptions = betOrderService.buyPosition(order.getBet(), updatedOption, order.getUser(), order);

                        // Se guarda el pedido como completado y se sigue en el bucle de comprobación
                        updatedOrders.add(order);
                        hasChanged = true;
                        betOptions = newOptions;
                    } catch (NotEnoughCoinsException e) {
                        order.setStatus(BetOrderStatus.FAILED);
                        order.setErrorMessage("El usuario no tiene monedas suficientes para ejecutar el pedido");
                        betOrderRepository.save(order);
                        updatedOrders.add(order);
                    } catch (BetClosedException e) {
                        order.setStatus(BetOrderStatus.FAILED);
                        order.setErrorMessage("La apuesta ha cerrado antes de poder completar el pedido");
                        betOrderRepository.save(order);
                        updatedOrders.add(order);
                    }
                }
            }
        }

        // Enviar una notificación a los usuarios a los que se les ha ejecutado el pedido
        if (!updatedOrders.isEmpty()) {
            eventPublisher.publishEvent(new OrderUpdateEvent(
                    updatedOrders.stream().map(BetOrderDto::from).toList()
            ));
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void whenBetClosedEventListener(BetClosedEvent event) {
        // Obtener la lista de pedidos para esta apuesta
        List<BetOrder> orders = betOrderRepository.findByBet_Uuid(event.betUUID());

        // Cancelarlos todos por haberse cerrado la apuesta
        for (BetOrder order : orders) {
            if (order.getStatus() == BetOrderStatus.PENDING) {
                order.setStatus(BetOrderStatus.FAILED);
                order.setResolvedDate(event.updateDate());
                order.setErrorMessage("La apuesta ha cerrado antes de poder completar el pedido");
            }
        }

        // El listener se ejecuta fuera de la transacción original: persistir los cambios
        betOrderRepository.saveAll(orders);
    }
}
