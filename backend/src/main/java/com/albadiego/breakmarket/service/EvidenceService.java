package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.CreateEvidenceDto;
import com.albadiego.breakmarket.dto.EvidenceDto;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.model.Couple;
import com.albadiego.breakmarket.model.Evidence;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.EvidenceRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import com.albadiego.breakmarket.utils.enums.EvidenceState;
import com.albadiego.breakmarket.utils.specifications.CoupleSpecification;
import com.albadiego.breakmarket.utils.specifications.EvidenceSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    public Page<EvidenceDto> findAll(String state, UUID betID, LocalDate submittedDate, Pageable pageable) {
        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<Evidence> stateFilter = EvidenceSpecification.evidenceStateEquals(state);
        Specification<Evidence> betIDFilter = EvidenceSpecification.evidenceBetUuidEquals(betID);

        Specification<Evidence> submittedDateFilter =
                EvidenceSpecification.evidenceSubmittedDateAfterOrEqual(submittedDate);

        Specification<Evidence> specification = Specification.where(stateFilter)
                .and(betIDFilter)
                .and(submittedDateFilter);

        // Devolver los resultados como DTO
        return evidenceRepository.findAll(specification, pageable)
                .map(this::toDto);
    }

    public EvidenceDto findById(UUID uuid) {
        return evidenceRepository
                .findById(uuid)
                .map(this::toDto)
                .orElseThrow(() -> new EvidenceNotFoundException(uuid));
    }

    public List<EvidenceDto> findByBet(UUID betUuid) {
        requireBet(betUuid);
        return evidenceRepository
                .findByBetUuid(betUuid)
                .stream()
                .map(this::toDto)
                .toList();
    }

    public List<EvidenceDto> filterByBet(UUID betUuid, String state) throws InvalidEvidenceStateException {
        requireBet(betUuid);

        if(state != null) {
            try {
                EvidenceState evidenceState = EvidenceState.valueOf(state);
                return evidenceRepository
                        .findByBetUuid(betUuid)
                        .stream()
                        .filter(e -> e.getState().equals(evidenceState))
                        .map(this::toDto)
                        .toList();
            }
            catch (IllegalArgumentException e) {
                throw new InvalidEvidenceStateException(state, Stream.of(EvidenceState.values()).map(EvidenceState::name).toList());
            }
        }
        else{
            return evidenceRepository
                    .findByBetUuid(betUuid)
                    .stream()
                    .map(this::toDto)
                    .toList();
        }
    }

    public List<EvidenceDto> findPending() {
        return evidenceRepository
                .findByState("PENDING")
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public EvidenceDto submit(UUID betUuid, CreateEvidenceDto createEvidenceDto, UUID authorUuid) {
        Bet bet = requireBet(betUuid);
        User author = requireUser(authorUuid);
        String comment = createEvidenceDto.comment();

        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("Comment is required");
        }

        Evidence evidence = new Evidence();
        evidence.setBet(bet);
        evidence.setAuthor(author);
        evidence.setComment(comment);
        evidence.setSubmittedDate(Instant.now());
        evidence.setState(EvidenceState.PENDING);
        return toDto(evidenceRepository.save(evidence));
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
        return toDto(evidenceRepository.save(evidence));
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

    private EvidenceDto toDto(Evidence evidence) {
        return new EvidenceDto(
                evidence.getUuid(),
                evidence.getBet().getUuid(),
                evidence.getAuthor().getUuid(),
                evidence.getComment(),
                evidence.getSubmittedDate(),
                evidence.getState(),
                evidence.getReviewer() == null ? null : evidence.getReviewer().getUuid(),
                evidence.getReviewedDate()
        );
    }
}
