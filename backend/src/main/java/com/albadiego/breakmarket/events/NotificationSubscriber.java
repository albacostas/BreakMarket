package com.albadiego.breakmarket.events;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

public record NotificationSubscriber(
        SseEmitter emitter,
        UUID userUUID
) {}
