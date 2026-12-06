package com.albadiego.breakmarket.events;

import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.BetOrder;
import com.albadiego.breakmarket.model.BetTicket;
import com.albadiego.breakmarket.repository.BetOrderRepository;
import com.albadiego.breakmarket.service.BetOrderService;
import com.albadiego.breakmarket.utils.enums.BetOrderStatus;
import com.albadiego.breakmarket.utils.enums.BetOrderType;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

@Component
@RequiredArgsConstructor
public class BetEventListener {
    private final BetOrderRepository betOrderRepository;
    private final BetOrderService betOrderService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void whenBetRateUpdated(BetRateUpdatedEvent event) {
        // Obtener la lista de pedidos de apuesta para este evento
        List<BetOrder> orders = betOrderRepository.findByBet_Uuid(event.betUUID());

        // Filtrar los pedidos que aún siguen activos
        List<BetOrder> activeOrders = orders.stream().filter(o -> o.getStatus().equals(BetOrderStatus.PENDING)).toList();

        // Comprobar cuáles de los pedidos se cumplen con las nuevas condiciones
        for (BetOrder order : activeOrders) {
            // Obtener el precio de su opción
            int index = event.options().indexOf(order.getOption());
            BetOption updatedOption = event.options().get(index);

            // Comprobar si se cumple la condición
            if(order.getOrderType().equals(BetOrderType.BUY_HIGHER)) {
                // Comprobar si el precio cumple la condición
                if(updatedOption.getCurrentRate().compareTo(order.getTargetRate()) > 0) {
                    // Comprar la posición por el precio actual
                    BetTicket ticket = betOrderService.buyPosition(order.getBet(), updatedOption, order.getUser(), order);
                }
            }
            else {
                // Comprobar si el precio cumple la condición
                if(updatedOption.getCurrentRate().compareTo(order.getTargetRate()) < 0) {
                    // Comprar la posición por el precio actual
                    BetTicket ticket = betOrderService.buyPosition(order.getBet(), updatedOption, order.getUser(), order);
                }
            }
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void whenBetClosedEventListener(BetClosedEvent event) {
        // Obtener la lista de pedidos para esta apuesta
        List<BetOrder> orders = betOrderRepository.findByBet_Uuid(event.betUUID());

        // Cancelarlos todos por haberse cerrado la apuesta
        for (BetOrder order : orders) {
            order.setStatus(BetOrderStatus.FAILED);
            order.setErrorMessage("La apuesta ha cerrado antes de poder completar el pedido");
        }
    }
}
