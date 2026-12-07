package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.BetOptionDto;
import com.albadiego.breakmarket.exceptions.BetNotFoundException;
import com.albadiego.breakmarket.exceptions.BetOptionNotFoundException;
import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.repository.BetOptionRepository;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.BetTicketRepository;
import com.albadiego.breakmarket.utils.enums.BetOptionStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
@PreAuthorize("isAuthenticated()")
public class BetOptionService {

    private final BetOptionRepository optionRepository;
    private final BetRepository betRepository;
    private final BetTicketRepository ticketRepository;

    public BetOptionService(BetOptionRepository optionRepository, BetRepository betRepository,
                            BetTicketRepository ticketRepository) {
        this.optionRepository = optionRepository;
        this.betRepository = betRepository;
        this.ticketRepository = ticketRepository;
    }

    @PreAuthorize("permitAll()")
    public BetOptionDto findById(UUID betUuid, UUID optionUuid) throws BetNotFoundException, BetOptionNotFoundException {
        // Comprobar que existe la apuesta
        boolean betExists = betRepository.existsById(betUuid);

        if(!betExists){
            throw new BetNotFoundException(betUuid);
        }

        return optionRepository.findById(optionUuid).map(BetOptionDto::from)
                .orElseThrow(() -> new BetOptionNotFoundException(optionUuid));
    }
}
