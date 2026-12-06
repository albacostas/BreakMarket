package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.*;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.BetTicket;
import com.albadiego.breakmarket.model.Couple;
import com.albadiego.breakmarket.model.Person;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.BetTicketRepository;
import com.albadiego.breakmarket.repository.CoupleRepository;
import com.albadiego.breakmarket.repository.PersonRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import com.albadiego.breakmarket.utils.enums.BetState;
import com.albadiego.breakmarket.utils.enums.BetType;
import com.albadiego.breakmarket.utils.enums.CoupleState;
import com.albadiego.breakmarket.utils.enums.TicketState;
import com.albadiego.breakmarket.utils.patch.JsonPatch;
import com.albadiego.breakmarket.utils.patch.JsonPatchOperation;
import com.albadiego.breakmarket.utils.patch.JsonPatchValidation;
import com.albadiego.breakmarket.utils.specifications.BetSpecification;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Stream;

@Service
@AllArgsConstructor
@Transactional(readOnly = true)
public class BetService {

    private final BetRepository betRepository;
    private final BetTicketRepository betTicketRepository;
    private final UserRepository userRepository;
    private final CoupleRepository coupleRepository;
    private final PersonRepository personRepository;
    private final JsonMapper mapper;
    private final PatchUtils patchUtils;

    public List<BetDto> findAllOpenBets() {
        return betRepository.findByState(BetState.ACTIVE.name()).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public int closeExpiredBets() {
        List<Bet> expiredBets = betRepository.findByStateAndEndDateBefore(
                BetState.ACTIVE.name(), Instant.now());

        for (Bet bet : expiredBets) {
            bet.setState(BetState.CLOSED);
        }

        betRepository.saveAll(expiredBets);
        return expiredBets.size();
    }

    public BetDto findById(UUID uuid) throws BetNotFoundException {
        return betRepository.findById(uuid)
                .map(this::toDto)
                .orElseThrow(() -> new BetNotFoundException(uuid));
    }

    @Transactional
    public BetDto createBet(CreateBetDto dto, UUID creatorUuid) throws UserNotFoundException, CoupleNotFoundException, BetTypeNotSupportedException, InvalidBetOptionDateException, BetOptionsNotSpecifiedException {
        User creator = userRepository.findById(creatorUuid)
                .orElseThrow(() -> new UserNotFoundException(creatorUuid));

        Couple couple = coupleRepository.findById(dto.coupleUuid())
                .orElseThrow(() -> new CoupleNotFoundException(dto.coupleUuid()));

        // Comprobar que el tipo de apuesta especificado es válido
        BetType betType = null;
        try {
            betType = Enum.valueOf(BetType.class, dto.type());
        } catch (IllegalArgumentException e) {
            // Si no es válido, lanzar una excepción
            throw new BetTypeNotSupportedException(dto.type());
        }

        Bet bet = new Bet();
        bet.setCreator(creator);
        bet.setCouple(couple);
        bet.setType(betType);
        bet.setDescription(dto.description());
        bet.setState(BetState.ACTIVE);
        bet.setStartDate(Instant.now());
        bet.setEndDate(dto.endDate());

        // Crear las opciones dependiendo del tipo de apuesta
        if(betType.equals(BetType.DATE)) {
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
                betOption.setCurrentRate(BigDecimal.valueOf(numberOfOptions));
                betOption.setTotalPool(1);

                // Añadir la opción a la lista
                betOptionList.add(betOption);
            }

            bet.setBetOptions(betOptionList);
        }
        else if(betType.equals(BetType.PERSON)) {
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
                betOption.setCurrentRate(BigDecimal.valueOf(numberOfOptions));
                betOption.setTotalPool(1);

                // Añadir la opción a la lista
                betOptionList.add(betOption);
            }

            bet.setBetOptions(betOptionList);
        }
        else if(betType.equals(BetType.YES_NO)) {
            // Crear la apuesta para SÍ
            BetOption betOptionYes = new BetOption();
            betOptionYes.setBet(bet);
            betOptionYes.setDescription("Sí");
            betOptionYes.setCurrentRate(BigDecimal.valueOf(2));
            betOptionYes.setTotalPool(1);

            // Crear la opción para NO
            BetOption betOptionNo = new BetOption();
            betOptionNo.setBet(bet);
            betOptionNo.setDescription("No");
            betOptionNo.setCurrentRate(BigDecimal.valueOf(2));
            betOptionNo.setTotalPool(1);

            bet.setBetOptions(List.of(betOptionYes, betOptionNo));
        }
        else {
            throw new BetTypeNotSupportedException(dto.type().toString());
        }

        // Guardar la apuesta creada
        Bet saved = betRepository.save(bet);
        return toDto(saved);
    }

    public List<BetOptionDto> findOptionsByBet(UUID betUuid) throws BetNotFoundException {
        // Buscar la apuesta dentro de la base de datos por UUID
        Bet bet = betRepository.findById(betUuid).orElseThrow(() -> new BetNotFoundException(betUuid));

        // Parsear las opciones de la apuesta
        List<BetOptionDto> betOptions = bet.getBetOptions().stream().map(this::toDto).toList();

        // Devolver la lista de opciones
        return betOptions;
    }

    @Transactional
    public BetDto updateBet(UUID uuid, List<Map<String, Object>> changes) throws BetNotFoundException, UnsupportedPatchPathException, InvalidEnumStateException {
        // Buscar la apuesta dentro de la base de datos por UUID
        Bet bet = betRepository.findById(uuid).orElseThrow(() -> new BetNotFoundException(uuid));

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
        BetDto betDto = toDto(bet);

        // Aplicar todos los cambios pasados por JSON Patch
        JsonNode patched = patchUtils.applyPatch(mapper.convertValue(betDto, JsonNode.class), changes);

        // Convertir el JSON Node de vuelta a DTO
        BetDto updatedDto = mapper.convertValue(patched, BetDto.class);

        // Validar la transición de estado: solo se permite ACTIVE -> CLOSED (no reabrir)
        if (updatedDto.state() != null && updatedDto.state() != bet.getState()
                && !(bet.getState() == BetState.ACTIVE && updatedDto.state() == BetState.CLOSED)) {
            throw new IllegalStateException("Solo se permite pasar una apuesta de ACTIVE a CLOSED");
        }

        // Aplicar los cambios del DTO al objeto cargado de la BD. Solo se puede modificar la descripción y el estado
        bet.setDescription(updatedDto.description());
        if (updatedDto.state() != null) {
            bet.setState(updatedDto.state());
        }

        // Guardar la entidad cargada para no perder sus relaciones ni fechas
        return toDto(betRepository.save(bet));
    }

    @Transactional
    public BetDto resolveBet(UUID betUuid, UUID winningOptionUuid) throws BetNotFoundException, BetOptionNotFoundException {
        Bet bet = betRepository.findById(betUuid)
                .orElseThrow(() -> new BetNotFoundException(betUuid));

        // Idempotencia: un mercado solo se considera liquidado si está CLOSED y
        // alguno de sus tickets ya tiene fecha de resolución. Si está CLOSED pero
        // todos los tickets siguen PENDING (o no hay), todavía se puede liquidar.
        boolean alreadyResolved = bet.getState() == BetState.CLOSED
                && bet.getBetTickets() != null
                && bet.getBetTickets().stream()
                        .anyMatch(ticket -> ticket.getResolvedDate() != null);
        if (alreadyResolved) {
            throw new IllegalStateException("La apuesta " + betUuid + " ya está liquidada");
        }

        // La opción ganadora debe pertenecer a esta apuesta
        BetOption winner = bet.getBetOptions().stream()
                .filter(option -> option.getUuid().equals(winningOptionUuid))
                .findFirst()
                .orElseThrow(() -> new BetOptionNotFoundException(winningOptionUuid));

        int total = bet.getBetOptions().stream()
                .mapToInt(BetOption::getTotalPool)
                .sum();
        int winningPool = winner.getTotalPool();
        BigDecimal finalRate = winningPool <= 0
                ? BigDecimal.ONE
                : BigDecimal.valueOf(total).divide(BigDecimal.valueOf(winningPool), 4, RoundingMode.HALF_UP);

        Instant resolvedAt = Instant.now();
        for (BetTicket ticket : bet.getBetTickets()) {
            if (ticket.getState() != TicketState.PENDING) {
                continue;
            }

            BigDecimal payout;
            if (winningPool <= 0) {
                // Nadie apostó por el ganador: se reembolsa a todos
                payout = BigDecimal.valueOf(ticket.getQuantity());
                ticket.setState(TicketState.REDEEMED);
            } else if (ticket.getOption().getUuid().equals(winningOptionUuid)) {
                payout = BigDecimal.valueOf(ticket.getQuantity())
                        .multiply(finalRate)
                        .setScale(2, RoundingMode.HALF_UP);
                ticket.setRate(finalRate.floatValue());
                ticket.setState(TicketState.REDEEMED);
            } else {
                ticket.setState(TicketState.LOST);
                ticket.setResolvedDate(resolvedAt);
                continue;
            }

            User user = ticket.getUser();
            user.setCoins(user.getCoins().add(payout));
            userRepository.save(user);
            ticket.setResolvedDate(resolvedAt);
        }

        bet.setState(BetState.CLOSED);
        Bet saved = betRepository.save(bet);
        betTicketRepository.saveAll(bet.getBetTickets());
        return toDto(saved);
    }

    public Page<BetDto> filterBets(
            UUID coupleId,
            UUID authorId,
            String description,
            String type,
            String state,
            LocalDate startDate,
            Pageable pageable
    ) {
        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<Bet> coupleFilter = BetSpecification.betCoupleUuidEquals(coupleId);
        Specification<Bet> descriptionFilter = BetSpecification.betDescriptionContains(description);
        Specification<Bet> creatorFilter = BetSpecification.betCreatorUuidEquals(authorId);
        Specification<Bet> typeFilter = BetSpecification.betTypeEquals(type);
        Specification<Bet> stateFilter = BetSpecification.betStateEquals(state);
        Specification<Bet> startDateFilter = BetSpecification.betStartDateAfterOrEqual(startDate);

        Specification<Bet> specification = Specification.where(coupleFilter)
                .and(descriptionFilter)
                .and(creatorFilter)
                .and(typeFilter)
                .and(stateFilter)
                .and(startDateFilter);

        // Buscar apuestas dentro de la base de datos dependiendo de los parámetros que se hayan especificado
        return betRepository.findAll(specification, pageable)
                .map(this::toDto);
    }

    private BetDto toDto(Bet bet) {
        return new BetDto(
                bet.getUuid(),
                bet.getCreator().getUuid(),
                bet.getCouple().getUuid(),
                bet.getType(),
                bet.getDescription(),
                bet.getState(),
                bet.getStartDate(),
                bet.getEndDate()
        );
    }

    private BetOptionDto toDto(BetOption betOption) {
        return new BetOptionDto(
                betOption.getUuid(),
                betOption.getDescription(),
                betOption.getCurrentRate(),
                betOption.getTotalPool()
        );
    }
}