package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.events.BetUpdateEvent;
import com.albadiego.breakmarket.events.NotificationSubscriber;
import com.albadiego.breakmarket.exceptions.UserNotFoundException;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

@RestController
@RequestMapping("/api/bets/notifications")
@Tag(name = "Notificaciones de Apuestas", description = "Operaciones para subscribirse y recibir notificaciones sobre las apuestas")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class BetSseAdapter {
    // Lista segura para concurrencia con los clientes suscritos en tiempo real
    private final List<NotificationSubscriber> subscribers = new CopyOnWriteArrayList<>();
    private final UserService userService;

    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribeToBets(@AuthenticationPrincipal Jwt principal) throws UserNotFoundException {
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

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void whenBetChanges(BetUpdateEvent event) {
        // Obtener la lista de afectados por este evento
        List<UUID> affectedUsers = event.affectedUsers();

        for (NotificationSubscriber sub : subscribers) {
            SseEmitter emitter = sub.emitter();

            // Comprobar si el suscriptor está entre los afectados
            if(affectedUsers.contains(sub.userUUID())) {
                try {
                    emitter.send(SseEmitter.event()
                            .name("bet-update")
                            .data(event));
                }
                catch (IOException e) {
                    subscribers.remove(sub);
                }
            }
        }
    }
}
