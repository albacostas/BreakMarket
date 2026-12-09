package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.dto.BetOrderDto;
import com.albadiego.breakmarket.events.NotificationSubscriber;
import com.albadiego.breakmarket.events.OrderUpdateEvent;
import com.albadiego.breakmarket.exceptions.UserNotFoundException;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/orders/notifications")
@Tag(name = "Notificaciones de Pedidos", description = "Operaciones para subscribirse y recibir notificaciones sobre los pedidos")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class OrderSseAdapter {
    // Lista segura para concurrencia con los clientes suscritos en tiempo real
    private final List<NotificationSubscriber> subscribers = new CopyOnWriteArrayList<>();
    private final UserService userService;

    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribeToOrders(@AuthenticationPrincipal Jwt principal) throws UserNotFoundException {
        // Comprobar que el usuario es correcto
        User user = userService.getUserFromSub(principal.getSubject());

        SseEmitter emitter = new SseEmitter(0L);
        NotificationSubscriber subscriber = new NotificationSubscriber(emitter, user.getUuid());
        subscribers.add(subscriber);

        emitter.onCompletion(() -> subscribers.remove(subscriber));
        emitter.onTimeout(() -> subscribers.remove(subscriber));
        emitter.onError(e -> subscribers.remove(subscriber));

        return emitter;
    }

    @EventListener
    public void whenOrderChanges(OrderUpdateEvent event) {
        // Agrupar los pedidos ejecutados por usuario sin descartar ejecuciones múltiples
        Map<UUID, List<BetOrderDto>> executedOrders = event.orders().stream().collect(Collectors.groupingBy(
                BetOrderDto::userUUID,
                Collectors.toList()
        ));

        for (NotificationSubscriber sub : subscribers) {
            List<BetOrderDto> userOrders = executedOrders.get(sub.userUUID());
            if (userOrders != null) {
                for (BetOrderDto betOrder : userOrders) {
                    SseEmitter emitter = sub.emitter();
                    try {
                        emitter.send(SseEmitter.event()
                                .name("order-update")
                                .data(betOrder));
                    } catch (IOException e) {
                        subscribers.remove(sub);
                        break;
                    }
                }
            }
        }
    }
}
