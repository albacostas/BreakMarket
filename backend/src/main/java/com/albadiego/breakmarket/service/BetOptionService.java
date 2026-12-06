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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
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

    public List<BetOption> findByBet(UUID betUuid) {
        requireBet(betUuid);
        return optionRepository.findByBetUuid(betUuid);
    }

    public BetOptionDto findById(UUID betUuid, UUID optionUuid) throws BetNotFoundException, BetOptionNotFoundException {
        // Comprobar que existe la apuesta
        boolean betExists = betRepository.existsById(betUuid);

        if(!betExists){
            throw new BetNotFoundException(betUuid);
        }

        return optionRepository.findById(optionUuid).map(BetOptionDto::from)
                .orElseThrow(() -> new BetOptionNotFoundException(optionUuid));
    }

    @Transactional
    public BetOptionDto create(UUID betUuid, String description, BigDecimal currentRate) {
        Bet bet = requireBet(betUuid);
        if (description == null || description.isBlank() || currentRate == null
                || currentRate.signum() <= 0) {
            throw new IllegalArgumentException("Description and a positive rate are required");
        }

        // Añadir opciones a un mercado con tickets rompería el reparto de pools
        if (!ticketRepository.findByBetUuid(betUuid).isEmpty()) {
            throw new IllegalStateException("No se pueden añadir opciones a una apuesta que ya tiene tickets");
        }

        BetOption option = new BetOption();
        option.setBet(bet);
        option.setDescription(description);
        option.setCurrentRate(currentRate);
        option.setTotalPool(1);
        option.setStatus(BetOptionStatus.PENDING);
        return BetOptionDto.from(optionRepository.save(option));
    }

    @Transactional
    public BetOptionDto updateRate(UUID uuid, BigDecimal currentRate) throws BetOptionNotFoundException {
        if (currentRate == null || currentRate.signum() <= 0) {
            throw new IllegalArgumentException("Rate must be positive");
        }
        BetOption option = optionRepository.findById(uuid)
                .orElseThrow(() -> new BetOptionNotFoundException(uuid));

        option.setCurrentRate(currentRate);
        return BetOptionDto.from(optionRepository.save(option));
    }

    @Transactional
    public void delete(UUID uuid) throws BetOptionNotFoundException {
        BetOption option = optionRepository.findById(uuid)
                .orElseThrow(() -> new BetOptionNotFoundException(uuid));

        optionRepository.delete(option);
    }

    private Bet requireBet(UUID uuid) {
        return betRepository.findById(uuid)
                .orElseThrow(() -> new BetNotFoundException(uuid));
    }
}
