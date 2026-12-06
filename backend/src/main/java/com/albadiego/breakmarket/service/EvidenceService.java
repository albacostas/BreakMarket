package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.BetDto;
import com.albadiego.breakmarket.dto.CreateEvidenceDto;
import com.albadiego.breakmarket.dto.EvidenceDto;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.model.*;
import com.albadiego.breakmarket.repository.BetOptionRepository;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.EvidenceRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import com.albadiego.breakmarket.utils.enums.EvidenceState;
import com.albadiego.breakmarket.utils.specifications.CoupleSpecification;
import com.albadiego.breakmarket.utils.specifications.EvidenceSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EvidenceService {

    private final EvidenceRepository evidenceRepository;
    private final BetRepository betRepository;
    private final UserRepository userRepository;
    private final BetOptionRepository betOptionRepository;

    public List<EvidenceDto> findAll(String state, UUID betID, LocalDate submittedDate) {
        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<Evidence> stateFilter = EvidenceSpecification.evidenceStateEquals(state);
        Specification<Evidence> betIDFilter = EvidenceSpecification.evidenceBetUuidEquals(betID);

        Specification<Evidence> specification = Specification.where(stateFilter)
                .and(betIDFilter);

        List<Evidence> results =  evidenceRepository.findAll(specification);

        // Devolver los resultados como DTO
        return results
                .stream()
                .map(EvidenceDto::from)
                .toList();
    }

    public EvidenceDto findById(UUID uuid) {
        return evidenceRepository
                .findById(uuid)
                .map(EvidenceDto::from)
                .orElseThrow(() -> new EvidenceNotFoundException(uuid));
    }

    public List<EvidenceDto> findByBet(UUID betUuid) {
        requireBet(betUuid);
        return evidenceRepository
                .findByBetUuid(betUuid)
                .stream()
                .map(EvidenceDto::from)
                .toList();
    }

    public Page<EvidenceDto> filterByBet(
            UUID betUuid,
            String state,
            UUID optionUuid,
            LocalDate dateStart,
            LocalDate dateEnd,
            PageRequest page
    ) throws BetNotFoundException {
        requireBet(betUuid);

        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<Evidence> stateFilter = EvidenceSpecification.evidenceStateEquals(state);
        Specification<Evidence> optionFilter = EvidenceSpecification.optionUuidEquals(optionUuid);
        Specification<Evidence> dateStartFilter = EvidenceSpecification.dateRangeStarts(dateStart);
        Specification<Evidence> dateEndFilter = EvidenceSpecification.dateRangeEnds(dateEnd);

        Specification<Evidence> specification = Specification.where(stateFilter)
                .and(stateFilter)
                .and(optionFilter)
                .and(dateStartFilter)
                .and(dateEndFilter);

        Page<Evidence> results = evidenceRepository.findAll(specification, page);

        return results.map(EvidenceDto::from);
    }

    public List<EvidenceDto> findPending() {
        return evidenceRepository
                .findByState("PENDING")
                .stream()
                .map(EvidenceDto::from)
                .toList();
    }

    @Transactional
    public EvidenceDto submit(UUID betUuid, CreateEvidenceDto createEvidenceDto, UUID authorUuid) throws BetNotFoundException, BetOptionNotFoundException, BetClosedException {
        Bet bet = requireBet(betUuid);
        User author = requireUser(authorUuid);
        BetOption option = requireOption(createEvidenceDto.optionUUID());

        Evidence evidence = new Evidence();
        evidence.setBet(bet);
        evidence.setAuthor(author);
        evidence.setComment(createEvidenceDto.comment());
        evidence.setSubmittedDate(Instant.now());
        evidence.setState(EvidenceState.PENDING);
        evidence.setOption(option);

        return EvidenceDto.from(evidenceRepository.save(evidence));
    }

    @Transactional
    public EvidenceDto review(UUID uuid, UUID reviewerUuid, String state) {
        User reviewer = requireUser(reviewerUuid);
        String normalizedState = state == null ? null : state.trim().toUpperCase(java.util.Locale.ROOT);
        if (normalizedState == null || (!"VALIDATED".equals(normalizedState)
                && !"NOT_ACCEPTED".equals(normalizedState))) {
            throw new IllegalArgumentException("Review state must be VALIDATED or NOT_ACCEPTED");
        }

        // Comprobar si el UUID corresponde a una prueba existente
        Evidence evidence = evidenceRepository
                .findById(uuid)
                .orElseThrow(() -> new EvidenceNotFoundException(uuid));
        if (evidence.getState() != EvidenceState.PENDING) {
            throw new IllegalArgumentException("Only pending evidence can be reviewed");
        }

        evidence.setReviewer(reviewer);
        evidence.setReviewedDate(Instant.now());
        evidence.setState(EvidenceState.valueOf(normalizedState));
        return EvidenceDto.from(evidenceRepository.save(evidence));
    }

    @Transactional
    public void delete(UUID uuid) throws EvidenceNotFoundException, EvidenceAlreadyReviewedException {
        // Comprobar que existe la prueba indicada
        Evidence evidence = evidenceRepository.findById(uuid)
                .orElseThrow(() -> new EvidenceNotFoundException(uuid));

        // Comprobar que la apuesta no ha sido procesada
        if(!evidence.getState().equals(EvidenceState.PENDING)) {
            throw new EvidenceAlreadyReviewedException(uuid);
        }

        // Eliminar la apuesta de la BD
        evidenceRepository.delete(evidence);
    }

    private Bet requireBet(UUID uuid) {
        return betRepository.findById(uuid)
                .orElseThrow(() -> new BetNotFoundException(uuid));
    }

    private User requireUser(UUID uuid) {
        return userRepository.findById(uuid)
                .orElseThrow(() -> new UserNotFoundException(uuid));
    }

    private BetOption requireOption(UUID uuid) {
        return betOptionRepository.findById(uuid)
                .orElseThrow(() -> new BetOptionNotFoundException(uuid));
    }
}
