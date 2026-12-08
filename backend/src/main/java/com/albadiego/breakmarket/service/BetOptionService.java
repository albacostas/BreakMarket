package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.BetOptionDto;
import com.albadiego.breakmarket.exceptions.BetNotFoundException;
import com.albadiego.breakmarket.exceptions.BetOptionNotFoundException;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.repository.BetOptionRepository;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.BetTicketRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

        BetOption option = optionRepository.findById(optionUuid)
                .orElseThrow(() -> new BetOptionNotFoundException(optionUuid));
        if (option.getBet() == null || !option.getBet().getUuid().equals(betUuid)) {
            throw new BetOptionNotFoundException(optionUuid);
        }
        return BetOptionDto.from(option);
    }
}
