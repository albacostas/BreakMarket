package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.BetDto;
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
import com.albadiego.breakmarket.utils.enums.TicketState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
                coupleRepository, personRepository, mapper, new PatchUtils(mapper));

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
    }

    @Test
    void updateBetDoesNotRecreateEntityAndKeepsRelationsAndDates() throws Exception {
        List<Map<String, Object>> changes = List.of(
                Map.of("op", "replace", "path", "/state", "value", "CLOSED"));

        BetDto result = service.updateBet(BET_UUID, changes);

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
    void resolveBetPaysWinnerMarksLoserAndClosesMarket() {
        yes.setTotalPool(5);
        no.setTotalPool(5);
        BetTicket winner = ticket(UUID.randomUUID(), 3, yes);
        BetTicket loser = ticket(UUID.randomUUID(), 2, no);
        tickets.add(winner);
        tickets.add(loser);

        BetDto result = service.resolveBet(BET_UUID, YES_UUID);

        assertThat(result.state()).isEqualTo(BetState.CLOSED);
        assertThat(bet.getState()).isEqualTo(BetState.CLOSED);
        assertThat(winner.getState()).isEqualTo(TicketState.REDEEMED);
        assertThat(winner.getRate()).isEqualTo(2.0f);
        assertThat(winner.getResolvedDate()).isNotNull();
        assertThat(loser.getState()).isEqualTo(TicketState.LOST);
        assertThat(loser.getResolvedDate()).isNotNull();
        assertThat(user.getCoins()).isEqualByComparingTo(new BigDecimal("106"));
        verify(userRepository).save(user);
        verify(betTicketRepository).saveAll(tickets);
    }

    @Test
    void resolveBetRefundsEveryPendingTicketWhenWinningOptionHasNoPool() {
        User secondUser = new User();
        secondUser.setUuid(UUID.randomUUID());
        secondUser.setCoins(new BigDecimal("50"));

        // Nadie apostó por la opción ganadora, por lo que no hay premio que repartir
        yes.setTotalPool(0);
        no.setTotalPool(5);

        BetTicket onWinningOption = ticket(UUID.randomUUID(), 3, yes, user);
        BetTicket onOtherOption = ticket(UUID.randomUUID(), 4, no, secondUser);
        tickets.add(onWinningOption);
        tickets.add(onOtherOption);

        BetDto result = service.resolveBet(BET_UUID, YES_UUID);

        assertThat(result.state()).isEqualTo(BetState.CLOSED);
        assertThat(bet.getState()).isEqualTo(BetState.CLOSED);

        // Todos los tickets pendientes se reembolsan, ninguno se marca como perdido
        assertThat(onWinningOption.getState()).isEqualTo(TicketState.REDEEMED);
        assertThat(onOtherOption.getState()).isEqualTo(TicketState.REDEEMED);
        assertThat(onWinningOption.getResolvedDate()).isNotNull();
        assertThat(onOtherOption.getResolvedDate()).isNotNull();

        // Cada usuario recupera exactamente las fichas apostadas, sin ganancia
        assertThat(user.getCoins()).isEqualByComparingTo(new BigDecimal("103"));
        assertThat(secondUser.getCoins()).isEqualByComparingTo(new BigDecimal("54"));

        verify(userRepository).save(user);
        verify(userRepository).save(secondUser);
        verify(betTicketRepository).saveAll(tickets);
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

    @Test
    void resolveBetAllowsClosedMarketWhenAllTicketsArePending() {
        bet.setState(BetState.CLOSED);
        yes.setTotalPool(5);
        no.setTotalPool(5);
        BetTicket winner = ticket(UUID.randomUUID(), 3, yes);
        tickets.add(winner);

        BetDto result = service.resolveBet(BET_UUID, YES_UUID);

        assertThat(result.state()).isEqualTo(BetState.CLOSED);
        assertThat(winner.getState()).isEqualTo(TicketState.REDEEMED);
        assertThat(winner.getResolvedDate()).isNotNull();
        assertThat(user.getCoins()).isEqualByComparingTo(new BigDecimal("106"));
    }

    @Test
    void resolveBetRejectsClosedMarketWithAlreadyResolvedTickets() {
        bet.setState(BetState.CLOSED);
        BetTicket alreadyResolved = ticket(UUID.randomUUID(), 3, yes);
        alreadyResolved.setState(TicketState.REDEEMED);
        alreadyResolved.setResolvedDate(Instant.now().minusSeconds(60));
        tickets.add(alreadyResolved);

        assertThatThrownBy(() -> service.resolveBet(BET_UUID, YES_UUID))
                .isInstanceOf(IllegalStateException.class);
    }

    private BetOption option(UUID uuid, int pool) {
        BetOption option = new BetOption();
        option.setUuid(uuid);
        option.setBet(bet);
        option.setDescription(uuid.toString());
        option.setCurrentRate(BigDecimal.valueOf(2));
        option.setTotalPool(pool);
        return option;
    }

    private BetTicket ticket(UUID uuid, int quantity, BetOption option) {
        return ticket(uuid, quantity, option, user);
    }

    private BetTicket ticket(UUID uuid, int quantity, BetOption option, User owner) {
        BetTicket ticket = new BetTicket();
        ticket.setUuid(uuid);
        ticket.setUser(owner);
        ticket.setBet(bet);
        ticket.setOption(option);
        ticket.setQuantity(quantity);
        ticket.setRate(1.5f);
        ticket.setState(TicketState.PENDING);
        ticket.setCreatedDate(Instant.now().minusSeconds(30));
        return ticket;
    }
}
