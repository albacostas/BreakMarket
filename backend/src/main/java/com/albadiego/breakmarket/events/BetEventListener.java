package com.albadiego.breakmarket.events;

import com.albadiego.breakmarket.exceptions.BetClosedException;
import com.albadiego.breakmarket.exceptions.NotEnoughCoinsException;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.BetOrder;
import com.albadiego.breakmarket.repository.BetOrderRepository;
import com.albadiego.breakmarket.service.BetOrderService;
import com.albadiego.breakmarket.utils.enums.BetOrderStatus;
import com.albadiego.breakmarket.utils.enums.BetOrderType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

@Component
@RequiredArgsConstructor
public class BetEventListener {
    private final BetOrderRepository betOrderRepository;
    private final BetOrderService betOrderService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void whenBetRateUpdated(BetRateUpdatedEvent event) {
        // Obtener la lista de pedidos de apuesta para este evento
        List<BetOrder> orders = betOrderRepository.findByBet_Uuid(event.betUUID());

        // Filtrar los pedidos que aún siguen activos
        List<BetOrder> activeOrders = orders.stream().filter(o -> o.getStatus().equals(BetOrderStatus.PENDING)).toList();

        // Comprobar cuáles de los pedidos se cumplen con las nuevas condiciones
        for (BetOrder order : activeOrders) {
            // Localizar la opción actualizada del pedido por su UUID
            BetOption updatedOption = event.options().stream()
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
                    betOrderService.buyPosition(order.getBet(), updatedOption, order.getUser(), order);
                } catch (NotEnoughCoinsException e) {
                    order.setStatus(BetOrderStatus.FAILED);
                    order.setErrorMessage("El usuario no tiene monedas suficientes para ejecutar el pedido");
                } catch (BetClosedException e) {
                    order.setStatus(BetOrderStatus.FAILED);
                    order.setErrorMessage("La apuesta ha cerrado antes de poder completar el pedido");
                }
                // El pedido se ejecuta fuera de una transacción abierta: hay que guardarlo explícitamente
                betOrderRepository.save(order);
            }
        }
    }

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
