package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.BetDto;
import com.albadiego.breakmarket.dto.BetOptionDto;
import com.albadiego.breakmarket.dto.CreateEvidenceDto;
import com.albadiego.breakmarket.dto.EvidenceDto;
import com.albadiego.breakmarket.events.BetUpdateEvent;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.model.*;
import com.albadiego.breakmarket.repository.*;
import com.albadiego.breakmarket.events.BetClosedEvent;
import com.albadiego.breakmarket.utils.enums.*;
import com.albadiego.breakmarket.utils.patch.JsonPatchValidation;
import com.albadiego.breakmarket.utils.specifications.EvidenceSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("isAuthenticated()")
public class EvidenceService {

    private final EvidenceRepository evidenceRepository;
    private final BetRepository betRepository;
    private final UserRepository userRepository;
    private final BetOptionRepository betOptionRepository;
    private final BetTicketRepository betTicketRepository;
    private final ObjectMapper mapper;
    private final PatchUtils patchUtils;
    private final ApplicationEventPublisher eventPublisher;

    @PreAuthorize("hasRole('ADMIN')")
    public Page<EvidenceDto> findAll(
            String state,
            UUID betID,
            UUID authorID,
            String description,
            LocalDate startRange,
            LocalDate endRange,
            Pageable page
    ) {
        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<Evidence> stateFilter = EvidenceSpecification.evidenceStateEquals(state);
        Specification<Evidence> betIDFilter = EvidenceSpecification.evidenceBetUuidEquals(betID);
        Specification<Evidence> authorIDFilter = EvidenceSpecification.evidenceAuthorUuidEquals(authorID);
        Specification<Evidence> descriptionFilter = EvidenceSpecification.evidenceDescriptionContains(description);
        Specification<Evidence> dateStartFilter = EvidenceSpecification.dateRangeStarts(startRange);
        Specification<Evidence> dateEndFilter = EvidenceSpecification.dateRangeEnds(endRange);

        Specification<Evidence> specification = Specification.where(stateFilter)
                .and(betIDFilter)
                .and(authorIDFilter)
                .and(descriptionFilter)
                .and(dateStartFilter)
                .and(dateEndFilter);

        Page<Evidence> results =  evidenceRepository.findAll(specification, page);

        // Devolver los resultados como DTO
        return results.map(EvidenceDto::from);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public EvidenceDto findById(UUID uuid) {
        return evidenceRepository
                .findById(uuid)
                .map(EvidenceDto::from)
                .orElseThrow(() -> new EvidenceNotFoundException(uuid));
    }

    @PreAuthorize("hasRole('ADMIN')")
    public Page<EvidenceDto> filterByBet(
            UUID betUuid,
            String state,
            UUID optionUuid,
            LocalDate dateStart,
            LocalDate dateEnd,
            Pageable page
    ) throws BetNotFoundException {
        requireBet(betUuid);

        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<Evidence> betFilter = EvidenceSpecification.evidenceBetUuidEquals(betUuid);
        Specification<Evidence> stateFilter = EvidenceSpecification.evidenceStateEquals(state);
        Specification<Evidence> optionFilter = EvidenceSpecification.optionUuidEquals(optionUuid);
        Specification<Evidence> dateStartFilter = EvidenceSpecification.dateRangeStarts(dateStart);
        Specification<Evidence> dateEndFilter = EvidenceSpecification.dateRangeEnds(dateEnd);

        Specification<Evidence> specification = Specification.where(betFilter)
                .and(stateFilter)
                .and(optionFilter)
                .and(dateStartFilter)
                .and(dateEndFilter);

        Page<Evidence> results = evidenceRepository.findAll(specification, page);

        return results.map(EvidenceDto::from);
    }

    // Solo disponible para usuarios autenticados
    @Transactional
    public EvidenceDto submit(UUID betUuid, CreateEvidenceDto createEvidenceDto, UUID authorUuid) throws BetNotFoundException, BetOptionNotFoundException, BetClosedException {
        Bet bet = requireBet(betUuid);
        User author = requireUser(authorUuid);
        BetOption option = requireOption(createEvidenceDto.optionUUID());
        if (option.getBet() == null || !betUuid.equals(option.getBet().getUuid())) {
            throw new BetOptionNotFoundException(createEvidenceDto.optionUUID());
        }
        if (bet.getState() != BetState.ACTIVE || bet.getEndDate() == null
                || !bet.getEndDate().isAfter(Instant.now())) {
            throw new BetClosedException(betUuid);
        }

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
    @PreAuthorize("hasRole('ADMIN')")
    public EvidenceDto review(UUID uuid, UUID reviewerUuid, List<Map<String, Object>> changes) throws UserNotFoundException, UnsupportedPatchPathException, InvalidEnumStateException {
        // Comprobar que el usuario existe
        User reviewer = requireUser(reviewerUuid);

        // Comprobar que no haya ninguna operación que no sea válida
        List<String> validPaths = List.of("/state");
        List<String> invalidPaths = JsonPatchValidation.validatePaths(validPaths, changes);
        List<List<String>> invalidStates = JsonPatchValidation.validateState(changes, EvidenceState.class, "/state");

        // Si hay algún invalid path, lanzar una excepción
        if(!invalidPaths.isEmpty()){
            throw new UnsupportedPatchPathException(invalidPaths, validPaths);
        }

        // Si hay algún estado inválido, lanzar una excepción
        if(!invalidStates.isEmpty()){
            throw new InvalidEnumStateException(invalidStates, Stream.of(EvidenceState.values()).map(EvidenceState::name).toList());
        }

        // Comprobar si el UUID corresponde a una prueba existente
        Evidence evidence = evidenceRepository
                .findById(uuid)
                .orElseThrow(() -> new EvidenceNotFoundException(uuid));

        // Comprobar que la prueba no ha sido revisada anteriormente
        if (evidence.getState() != EvidenceState.PENDING) {
            throw new EvidenceAlreadyReviewedException(uuid);
        }

        // Convertir la prueba a su DTO, ya que solo los campos del DTO se pueden modificar
        EvidenceDto evidenceDto = EvidenceDto.from(evidence);

        // Aplicar todos los cambios pasados por JSON Patch
        JsonNode node = mapper.convertValue(evidenceDto, JsonNode.class);
        JsonNode patched = patchUtils.applyPatch(node, changes);

        // Convertir el JSON Node de vuelta a DTO
        EvidenceDto updatedDto = mapper.convertValue(patched, EvidenceDto.class);

        // Aplicar los cambios del DTO a la prueba de la BD. Solo puede cambiar el state y las fechas de revisión
        evidence.setState(updatedDto.state());

        Instant resolvedDate = Instant.now();

        // Actualizar también los campos del revisor
        evidence.setReviewer(reviewer);
        evidence.setReviewedDate(resolvedDate);

        if(evidence.getState().equals(EvidenceState.VALIDATED)){
            // Cerrar la apuesta
            Bet bet = betRepository.findById(evidenceDto.betUuid())
                    .orElseThrow(() -> new BetNotFoundException(evidenceDto.betUuid()));
            bet.setState(BetState.CLOSED);
            bet.setEndDate(resolvedDate);

            // Marcar como resuelta la opción propuesta, y como perdedoras las otras
            List<BetOption> options = betOptionRepository.findByBetUuid(evidence.getBet().getUuid());

            for (BetOption option : options) {
                // Si es la opción ganadora, marcarla y pagar todos sus tickets
                if(option.getUuid().equals(evidence.getOption().getUuid())){
                    option.setStatus(BetOptionStatus.WINNER);

                    // Buscar todos los tickets de este tipo
                    List<BetTicket> winnerOptions = betTicketRepository.findByOption_Uuid(option.getUuid());

            // Calcular bote total y cuota decimal de la opción ganadora (pool total / pool ganador)
            BigDecimal totalPool = BigDecimal.ZERO;
            for (BetOption opt : options) {
                totalPool = totalPool.add(opt.getTotalPool());
            }
            BigDecimal poolWinner = option.getTotalPool();
            BigDecimal winningRate = poolWinner.compareTo(BigDecimal.ZERO) > 0
                    ? totalPool.divide(poolWinner, 4, RoundingMode.HALF_UP)
                    : BigDecimal.ONE;
            option.setCurrentRate(winningRate);

            // Aplicar la cuota final del mercado a todos los tickets ganadores.
            for(BetTicket winner : winnerOptions){
                winner.setState(TicketState.REDEEMED);
                winner.setResolvedDate(resolvedDate);

                User user = winner.getUser();
                BigDecimal payout = BigDecimal.valueOf(winner.getQuantity())
                        .multiply(winningRate)
                        .setScale(2, RoundingMode.HALF_UP);
                user.setCoins(user.getCoins().add(payout));
                userRepository.save(user);
            }
                }
                else {
                    // Marcar todos los tickets como perdedores
                    option.setStatus(BetOptionStatus.LOSER);
                    List<BetTicket> loserOptions = betTicketRepository.findByOption_Uuid(option.getUuid());
                    for(BetTicket loser : loserOptions){
                        loser.setState(TicketState.LOST);
                        loser.setResolvedDate(resolvedDate);
                    }
                }
            }

            // Emitir un evento de resolución de la apuesta
            eventPublisher.publishEvent(new BetUpdateEvent(
                    BetDto.from(bet),
                    options.stream().map(BetOptionDto::from).toList(),
                    BetUpdateType.RESOLVED,
                    bet.getBetTickets() == null ? List.of()
                            : bet.getBetTickets().stream().map(it -> it.getUser().getUuid()).toList()
            ));
        }

        Evidence savedEvidence = evidenceRepository.save(evidence);
        if (savedEvidence.getState() == EvidenceState.VALIDATED) {
            eventPublisher.publishEvent(new BetClosedEvent(savedEvidence.getBet().getUuid(), resolvedDate));
        }
        return EvidenceDto.from(savedEvidence);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAuthorization.authorizeEvidenceDelete(authentication.principal, #uuid)")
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
