package com.albadiego.breakmarket.events;

import com.albadiego.breakmarket.model.BetOption;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BetClosedEvent(
    UUID betUUID,
    Instant updateDate
) {}
