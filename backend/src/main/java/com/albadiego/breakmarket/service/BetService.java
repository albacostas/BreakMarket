package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.*;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.Couple;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.BetTicketRepository;
import com.albadiego.breakmarket.repository.CoupleRepository;
import com.albadiego.breakmarket.repository.PersonRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import com.albadiego.breakmarket.events.BetClosedEvent;
import com.albadiego.breakmarket.utils.enums.*;
import com.albadiego.breakmarket.utils.patch.JsonPatchValidation;
import com.albadiego.breakmarket.utils.specifications.BetSpecification;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Stream;

@Service
@AllArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("isAuthenticated()")
public class BetService {

    private final BetRepository betRepository;
    private final BetTicketRepository betTicketRepository;
    private final UserRepository userRepository;
    private final CoupleRepository coupleRepository;
    private final PersonRepository personRepository;
    private final JsonMapper mapper;
    private final PatchUtils patchUtils;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    @PreAuthorize("permitAll()")
    public int closeExpiredBets() {
        List<Bet> expiredBets = betRepository.findByStateAndEndDateBefore(
                BetState.ACTIVE.name(), Instant.now());

        for (Bet bet : expiredBets) {
            bet.setState(BetState.CLOSED);
        }

        betRepository.saveAll(expiredBets);
        expiredBets.forEach(bet -> eventPublisher.publishEvent(new BetClosedEvent(bet.getUuid(), Instant.now())));
        return expiredBets.size();
    }

    @PreAuthorize("permitAll()")
    public BetDto findById(UUID uuid) throws BetNotFoundException {
        return betRepository.findById(uuid)
                .map(BetDto::from)
                .orElseThrow(() -> new BetNotFoundException(uuid));
    }

    // Solo disponible para usuarios autenticados
    @Transactional
    public BetDto createBet(CreateBetDto dto, UUID creatorUuid) throws UserNotFoundException, CoupleNotFoundException, BetOptionsNotSpecifiedException {
        User creator = userRepository.findById(creatorUuid)
                .orElseThrow(() -> new UserNotFoundException(creatorUuid));

        Couple couple = coupleRepository.findById(dto.coupleUuid())
                .orElseThrow(() -> new CoupleNotFoundException(dto.coupleUuid()));

        BetType type = dto.type();

        Bet bet = new Bet();
        bet.setCreator(creator);
        bet.setCouple(couple);
        bet.setType(type);
        bet.setDescription(dto.description());
        bet.setState(BetState.ACTIVE);
        bet.setStartDate(Instant.now());
        bet.setEndDate(dto.endDate().plusDays(1).atStartOfDay(ZoneId.of("Europe/Madrid")).minusNanos(1).toInstant());

        // Crear las opciones dependiendo del tipo de apuesta
        if(type.equals(BetType.DATE)) {
            // Comprobar si las opciones son válidas o no
            if(dto.options() == null || dto.options().isEmpty()) {
                throw new BetOptionsNotSpecifiedException();
            }

            List<LocalDate> validDates = new ArrayList<>();
            List<String> invalidDates = new ArrayList<>();

            for(String date : dto.options()) {
                try {
                    validDates.add(LocalDate.parse(date, DateTimeFormatter.ofPattern("yyyy-MM-dd")));
                } catch (DateTimeParseException e) {
                    invalidDates.add(date);
                }
            }

            // Comprobar si alguna fecha es inválida
            if(!invalidDates.isEmpty()) {
                throw new InvalidBetOptionDateException(invalidDates);
            }

            // Procesar como opciones todas las opciones válidas
            int numberOfOptions = validDates.size();
            List<BetOption> betOptionList = new ArrayList<>();
            for(LocalDate date : validDates) {
                // Crear la opción para esta persona
                BetOption betOption = new BetOption();
                betOption.setBet(bet);
                betOption.setDescription(date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
                // Cuota decimal inicial uniforme: pool total (= n) / pool de la opción (= 1)
                betOption.setCurrentRate(BigDecimal.valueOf(numberOfOptions));
                betOption.setTotalPool(BigDecimal.ONE);
                betOption.setStatus(BetOptionStatus.PENDING);

                // Añadir la opción a la lista
                betOptionList.add(betOption);
            }

            bet.setBetOptions(betOptionList);
        }
        else if(type.equals(BetType.PERSON)) {
            // Comprobar si las opciones son válidas o no
            if(dto.options() == null || dto.options().isEmpty()) {
                throw new BetOptionsNotSpecifiedException();
            }

            int numberOfOptions = dto.options().size();
            List<BetOption> betOptionList = new ArrayList<>();

            for(String person : dto.options()) {
                // Crear la opción para esta persona
                BetOption betOption = new BetOption();
                betOption.setBet(bet);
                betOption.setDescription(person);
                // Cuota decimal inicial uniforme: pool total (= n) / pool de la opción (= 1)
                betOption.setCurrentRate(BigDecimal.valueOf(numberOfOptions));
                betOption.setTotalPool(BigDecimal.ONE);
                betOption.setStatus(BetOptionStatus.PENDING);

                // Añadir la opción a la lista
                betOptionList.add(betOption);
            }

            bet.setBetOptions(betOptionList);
        }
        else if(type.equals(BetType.YES_NO)) {
            // Crear la apuesta para SÍ
            BetOption betOptionYes = new BetOption();
            betOptionYes.setBet(bet);
            betOptionYes.setDescription("Sí");
            betOptionYes.setCurrentRate(BigDecimal.valueOf(2));
            betOptionYes.setTotalPool(BigDecimal.ONE);
            betOptionYes.setStatus(BetOptionStatus.PENDING);

            // Crear la opción para NO
            BetOption betOptionNo = new BetOption();
            betOptionNo.setBet(bet);
            betOptionNo.setDescription("No");
            betOptionNo.setCurrentRate(BigDecimal.valueOf(2));
            betOptionNo.setTotalPool(BigDecimal.ONE);
            betOptionNo.setStatus(BetOptionStatus.PENDING);

            bet.setBetOptions(List.of(betOptionYes, betOptionNo));
        }

        // Guardar la apuesta creada
        Bet saved = betRepository.save(bet);
        return BetDto.from(saved);
    }

    @PreAuthorize("permitAll()")
    public List<BetOptionDto> findOptionsByBet(UUID betUuid) throws BetNotFoundException {
        // Buscar la apuesta dentro de la base de datos por UUID
        Bet bet = betRepository.findById(betUuid).orElseThrow(() -> new BetNotFoundException(betUuid));

        // Parsear las opciones de la apuesta
        List<BetOptionDto> betOptions = bet.getBetOptions().stream().map(BetOptionDto::from).toList();

        // Devolver la lista de opciones
        return betOptions;
    }

    @Transactional
    @PreAuthorize("@userAuthorization.authorize(authentication.principal, #creatorUUID)")
    public BetDto updateBet(UUID creatorUUID, UUID uuid, List<Map<String, Object>> changes) throws BetNotFoundException, UnsupportedPatchPathException, InvalidEnumStateException, BetClosedException, UserIsNotResourceCreator {
        // Buscar la apuesta dentro de la base de datos por UUID
        Bet bet = betRepository.findById(uuid).orElseThrow(() -> new BetNotFoundException(uuid));

        // Comprobar que quien modifica la apuesta es su dueño
        boolean isAuthor = betRepository.existsByUuidAndCreator_Uuid(uuid, creatorUUID);

        if(!isAuthor) {
            throw new UserIsNotResourceCreator(uuid, uuid);
        }

        // Comprobar que no hay ninguna operación que no sea válida
        List<String> validPaths = List.of("/description", "/state");
        List<String> invalidPaths = JsonPatchValidation.validatePaths(validPaths, changes);
        List<List<String>> invalidStates = JsonPatchValidation.validateState(changes, BetState.class, "/state");

        // Si hay algún invalid path, lanzar una excepción
        if(!invalidPaths.isEmpty()){
            throw new UnsupportedPatchPathException(invalidPaths, validPaths);
        }

        // Si hay algún estado inválido, lanzar una excepción
        if(!invalidStates.isEmpty()){
            throw new InvalidEnumStateException(invalidStates, Stream.of(BetState.values()).map(BetState::name).toList());
        }

        // Convertir la apuesta a DTO, ya que solo los campos del DTO se pueden modificar
        BetDto betDto = BetDto.from(bet);

        // Aplicar todos los cambios pasados por JSON Patch
        JsonNode patched = patchUtils.applyPatch(mapper.convertValue(betDto, JsonNode.class), changes);

        // Convertir el JSON Node de vuelta a DTO
        BetDto updatedDto = mapper.convertValue(patched, BetDto.class);

        // Validar la transición de estado: solo se permite ACTIVE -> CLOSED (no reabrir)
        if (updatedDto.state() != null && updatedDto.state() != bet.getState()
                && !(bet.getState() == BetState.ACTIVE && updatedDto.state() == BetState.CLOSED)) {
            throw new BetClosedException(uuid);
        }

        // Aplicar los cambios del DTO al objeto cargado de la BD. Solo se puede modificar la descripción y el estado
        bet.setDescription(updatedDto.description());
        boolean closedNow = updatedDto.state() == BetState.CLOSED && bet.getState() == BetState.ACTIVE;
        if (updatedDto.state() != null) {
            bet.setState(updatedDto.state());
        }

        // Guardar la entidad cargada para no perder sus relaciones ni fechas
        Bet saved = betRepository.save(bet);
        if (closedNow) {
            eventPublisher.publishEvent(new BetClosedEvent(saved.getUuid(), Instant.now()));
        }
        return BetDto.from(saved);
    }

    @PreAuthorize("permitAll()")
    public Page<BetDto> filterBets(
            UUID coupleId,
            List<UUID> personId,
            UUID authorId,
            String description,
            String type,
            String state,
            LocalDate rangeStart,
            LocalDate rangeEnd,
            Pageable page
    ) {
        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<Bet> coupleFilter = BetSpecification.betCoupleUuidEquals(coupleId);
        Specification<Bet> personFilter = BetSpecification.betPersonUuidEquals(personId);
        Specification<Bet> descriptionFilter = BetSpecification.betDescriptionContains(description);
        Specification<Bet> creatorFilter = BetSpecification.betCreatorUuidEquals(authorId);
        Specification<Bet> typeFilter = BetSpecification.betTypeEquals(type);
        Specification<Bet> stateFilter = BetSpecification.betStateEquals(state);
        Specification<Bet> startDateFilter = BetSpecification.betRangeStart(rangeStart);
        Specification<Bet> endDateFilter = BetSpecification.betRangeEnd(rangeEnd);

        Specification<Bet> specification = Specification.where(coupleFilter)
                .and(descriptionFilter)
                .and(creatorFilter)
                .and(personFilter)
                .and(typeFilter)
                .and(stateFilter)
                .and(startDateFilter)
                .and(endDateFilter);

        // Buscar apuestas dentro de la base de datos dependiendo de los parámetros que se hayan especificado
        Page<Bet> results = betRepository.findAll(specification, page);

        return results.map(BetDto::from);
    }
}