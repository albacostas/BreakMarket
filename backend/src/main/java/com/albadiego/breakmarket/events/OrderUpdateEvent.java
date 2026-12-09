package com.albadiego.breakmarket.events;

import com.albadiego.breakmarket.dto.BetOrderDto;

import java.util.List;

public record OrderUpdateEvent(
        List<BetOrderDto> orders
) {}
