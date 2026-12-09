package com.albadiego.breakmarket.events;

import com.albadiego.breakmarket.dto.BetDto;
import com.albadiego.breakmarket.dto.BetOptionDto;
import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.utils.enums.BetUpdateType;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.List;
import java.util.UUID;

public record BetUpdateEvent(
        BetDto bet,
        List<BetOptionDto> options,
        BetUpdateType type,
        @JsonIgnore
        List<UUID> affectedUsers
) {}
