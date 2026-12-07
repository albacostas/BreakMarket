package com.albadiego.breakmarket.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Cierra automáticamente las apuestas cuya fecha de cierre ya ha pasado.
 * Es un bean separado para que el proxy transaccional de {@link BetService}
 * se aplique al invocar {@link BetService#closeExpiredBets()}.
 */
@Component
@RequiredArgsConstructor
public class BetClosingScheduler {

    private final BetService betService;

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void closeExpiredBets() {
        betService.closeExpiredBets();
    }
}
