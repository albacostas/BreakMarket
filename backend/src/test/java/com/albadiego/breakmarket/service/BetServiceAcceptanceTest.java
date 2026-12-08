package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.BetDto;
import com.albadiego.breakmarket.dto.CreateBetDto;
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
import com.albadiego.breakmarket.service.BetService;
import com.albadiego.breakmarket.service.PatchUtils;
import com.albadiego.breakmarket.utils.enums.BetState;
import com.albadiego.breakmarket.utils.enums.BetType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.springframework.context.ApplicationEventPublisher;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BetServiceAcceptanceTest {

    private static final UUID BET_UUID = UUID.randomUUID();
    private static final UUID YES_UUID = UUID.randomUUID();
    private static final UUID NO_UUID = UUID.randomUUID();
    private static final UUID USER_UUID = UUID.randomUUID();

    @Mock private BetRepository betRepository;
    @Mock private BetTicketRepository betTicketRepository;
    @Mock private UserRepository userRepository;
    @Mock private CoupleRepository coupleRepository;
    @Mock private PersonRepository personRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    private BetService service;
    private Bet bet;
    private User user;
    private Couple couple;
    private BetOption yes;
    private BetOption no;
    private List<BetTicket> tickets;
    private Instant startDate;
    private Instant endDate;

    @BeforeEach
    void setUp() {
        JsonMapper mapper = JsonMapper.builder().build();
        service = new BetService(betRepository, betTicketRepository, userRepository,
                coupleRepository, personRepository, mapper, new PatchUtils(mapper), eventPublisher);

        user = new User();
        user.setUuid(USER_UUID);
        user.setCoins(new BigDecimal("100"));

        couple = new Couple();
        couple.setUuid(UUID.randomUUID());
        couple.setPersonA(new Person());
        couple.setPersonB(new Person());

        startDate = Instant.now().minusSeconds(120);
        endDate = Instant.now().plusSeconds(3600);

        bet = new Bet();
        bet.setUuid(BET_UUID);
        bet.setCreator(user);
        bet.setCouple(couple);
        bet.setType(BetType.YES_NO);
        bet.setDescription("¿Romperán?");
        bet.setState(BetState.ACTIVE);
        bet.setStartDate(startDate);
        bet.setEndDate(endDate);

        yes = option(YES_UUID, 1);
        no = option(NO_UUID, 1);
        bet.setBetOptions(List.of(yes, no));
        tickets = new ArrayList<>();
        bet.setBetTickets(tickets);

        when(betRepository.findById(BET_UUID)).thenReturn(Optional.of(bet));
        when(betRepository.save(any(Bet.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(betRepository.existsByUuidAndCreator_Uuid(BET_UUID, USER_UUID)).thenReturn(true);
    }

    @Test
    void createBetInitialisesUniformDecimalRates() throws Exception {
        when(userRepository.findById(USER_UUID)).thenReturn(Optional.of(user));
        when(coupleRepository.findById(couple.getUuid())).thenReturn(Optional.of(couple));

        service.createBet(new CreateBetDto(
                couple.getUuid(), BetType.YES_NO, "¿Romperán?", LocalDate.now().plusDays(7), null), USER_UUID);

        ArgumentCaptor<Bet> captor = ArgumentCaptor.forClass(Bet.class);
        verify(betRepository).save(captor.capture());
        Bet saved = captor.getValue();

        assertThat(saved.getBetOptions()).hasSize(2);
        assertThat(saved.getBetOptions()).allSatisfy(option -> {
            // Cuota decimal inicial uniforme: pool total (2) / pool de la opción (1)
            assertThat(option.getCurrentRate()).isEqualByComparingTo(new BigDecimal("2"));
            assertThat(option.getTotalPool()).isEqualByComparingTo(BigDecimal.ONE);
        });
    }

    @Test
    void createBetWithMultipleOptionsStartsWithNumberOfOptionsAsRate() throws Exception {
        when(userRepository.findById(USER_UUID)).thenReturn(Optional.of(user));
        when(coupleRepository.findById(couple.getUuid())).thenReturn(Optional.of(couple));

        service.createBet(new CreateBetDto(
                couple.getUuid(), BetType.PERSON, "¿Con quién?", LocalDate.now().plusDays(7),
                List.of("Ana", "Luis", "Marta")), USER_UUID);

        ArgumentCaptor<Bet> captor = ArgumentCaptor.forClass(Bet.class);
        verify(betRepository).save(captor.capture());
        Bet saved = captor.getValue();

        assertThat(saved.getBetOptions()).hasSize(3);
        assertThat(saved.getBetOptions()).allSatisfy(option -> {
            assertThat(option.getCurrentRate()).isEqualByComparingTo(new BigDecimal("3"));
            assertThat(option.getTotalPool()).isEqualByComparingTo(BigDecimal.ONE);
        });
    }

    @Test
    void updateBetDoesNotRecreateEntityAndKeepsRelationsAndDates() throws Exception {
        List<Map<String, Object>> changes = List.of(
                Map.of("op", "replace", "path", "/state", "value", "CLOSED"));

        BetDto result = service.updateBet(USER_UUID, BET_UUID, changes);

        assertThat(result.state()).isEqualTo(BetState.CLOSED);
        ArgumentCaptor<Bet> captor = ArgumentCaptor.forClass(Bet.class);
        verify(betRepository).save(captor.capture());
        Bet saved = captor.getValue();
        assertThat(saved).isSameAs(bet);
        assertThat(saved.getCreator()).isSameAs(user);
        assertThat(saved.getCouple()).isSameAs(couple);
        assertThat(saved.getStartDate()).isEqualTo(startDate);
        assertThat(saved.getEndDate()).isEqualTo(endDate);
        assertThat(saved.getBetOptions()).containsExactly(yes, no);
        assertThat(saved.getBetTickets()).isSameAs(tickets);
    }

    @Test
    void closeExpiredBetsClosesOnlyActiveBetsWithPastEndDate() {
        Bet expired = new Bet();
        expired.setUuid(UUID.randomUUID());
        expired.setState(BetState.ACTIVE);
        expired.setEndDate(Instant.now().minusSeconds(60));

        Bet future = new Bet();
        future.setUuid(UUID.randomUUID());
        future.setState(BetState.ACTIVE);
        future.setEndDate(Instant.now().plusSeconds(3600));

        // El repositorio solo devuelve las ACTIVE con endDate pasada
        when(betRepository.findByStateAndEndDateBefore(eq(BetState.ACTIVE.name()), any(Instant.class)))
                .thenReturn(List.of(expired));

        int closed = service.closeExpiredBets();

        assertThat(closed).isEqualTo(1);
        assertThat(expired.getState()).isEqualTo(BetState.CLOSED);
        assertThat(future.getState()).isEqualTo(BetState.ACTIVE);
        verify(betRepository).saveAll(List.of(expired));
    }

    private BetOption option(UUID uuid, int pool) {
        BetOption option = new BetOption();
        option.setUuid(uuid);
        option.setBet(bet);
        option.setDescription(uuid.toString());
        option.setCurrentRate(BigDecimal.valueOf(2));
        option.setTotalPool(BigDecimal.valueOf(pool));
        return option;
    }
}
