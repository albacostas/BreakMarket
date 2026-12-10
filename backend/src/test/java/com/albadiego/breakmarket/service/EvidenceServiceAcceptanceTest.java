package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.EvidenceDto;
import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.model.Couple;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.BetTicket;
import com.albadiego.breakmarket.model.Evidence;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.BetOptionRepository;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.BetTicketRepository;
import com.albadiego.breakmarket.repository.EvidenceRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import com.albadiego.breakmarket.utils.enums.BetOptionStatus;
import com.albadiego.breakmarket.utils.enums.BetState;
import com.albadiego.breakmarket.utils.enums.EvidenceState;
import com.albadiego.breakmarket.utils.enums.TicketState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EvidenceServiceAcceptanceTest {

    private static final UUID BET_UUID = UUID.randomUUID();
    private static final UUID EVIDENCE_UUID = UUID.randomUUID();
    private static final UUID REVIEWER_UUID = UUID.randomUUID();
    private static final UUID AUTHOR_UUID = UUID.randomUUID();
    private static final UUID WINNER_UUID = UUID.randomUUID();
    private static final UUID LOSER_UUID = UUID.randomUUID();

    @Mock private EvidenceRepository evidenceRepository;
    @Mock private BetRepository betRepository;
    @Mock private UserRepository userRepository;
    @Mock private BetOptionRepository betOptionRepository;
    @Mock private BetTicketRepository betTicketRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    private EvidenceService service;
    private User reviewer;
    private User author;
    private User better;
    private Bet bet;
    private BetOption winner;
    private BetOption loser;
    private Evidence evidence;

    @BeforeEach
    void setUp() {
        JsonMapper mapper = JsonMapper.builder().build();
        service = new EvidenceService(evidenceRepository, betRepository, userRepository,
                betOptionRepository, betTicketRepository, mapper, new PatchUtils(mapper), eventPublisher);

        reviewer = new User();
        reviewer.setUuid(REVIEWER_UUID);

        author = new User();
        author.setUuid(AUTHOR_UUID);

        better = new User();
        better.setUuid(UUID.randomUUID());
        better.setCoins(new BigDecimal("100.00"));

        bet = new Bet();
        bet.setUuid(BET_UUID);
        bet.setState(BetState.ACTIVE);
        Couple couple = new Couple();
        couple.setUuid(UUID.randomUUID());
        bet.setCouple(couple);
        bet.setCreator(reviewer);
        bet.setBetTickets(new java.util.ArrayList<>());

        // Pools: ganador 40, perdedor 60 -> bote total 100 -> cuota decimal 100/40 = 2.50
        winner = option(WINNER_UUID, new BigDecimal("40"));
        loser = option(LOSER_UUID, new BigDecimal("60"));

        evidence = new Evidence();
        evidence.setUuid(EVIDENCE_UUID);
        evidence.setBet(bet);
        evidence.setOption(winner);
        evidence.setAuthor(author);
        evidence.setComment("Prueba de que la opción ganadora es correcta");
        evidence.setSubmittedDate(Instant.now().minusSeconds(3600));
        evidence.setState(EvidenceState.PENDING);

        when(userRepository.findById(REVIEWER_UUID)).thenReturn(Optional.of(reviewer));
        when(evidenceRepository.findById(EVIDENCE_UUID)).thenReturn(Optional.of(evidence));
        when(evidenceRepository.save(any(Evidence.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(betRepository.findById(BET_UUID)).thenReturn(Optional.of(bet));
        when(betOptionRepository.findByBetUuid(BET_UUID)).thenReturn(List.of(winner, loser));
    }

    @Test
    void reviewPaysWinnersUsingParimutuelRate() {
        // Ticket ganador: 3 posiciones. Cuota decimal = 100 / 40 = 2.50 -> pago = 3 * 2.50 = 7.50
        BetTicket winnerTicket = ticket(winner, better, 3);
        BetTicket loserTicket = ticket(loser, better, 5);
        when(betTicketRepository.findByOption_Uuid(WINNER_UUID)).thenReturn(List.of(winnerTicket));
        when(betTicketRepository.findByOption_Uuid(LOSER_UUID)).thenReturn(List.of(loserTicket));

        List<Map<String, Object>> changes = List.of(
                Map.of("op", "replace", "path", "/state", "value", "VALIDATED")
        );

        EvidenceDto result = service.review(EVIDENCE_UUID, REVIEWER_UUID, changes);

        // El estado se actualiza y se guarda el revisor
        assertThat(result.state()).isEqualTo(EvidenceState.VALIDATED);
        assertThat(result.reviewerUuid()).isEqualTo(REVIEWER_UUID);
        verify(evidenceRepository).save(evidence);

        // La apuesta se cierra y la cuota ganadora es bote total / pool ganador
        assertThat(bet.getState()).isEqualTo(BetState.CLOSED);
        assertThat(bet.getEndDate()).isNotNull();
        assertThat(winner.getStatus()).isEqualTo(BetOptionStatus.WINNER);
        assertThat(winner.getCurrentRate()).isEqualByComparingTo(new BigDecimal("2.5000"));
        assertThat(loser.getStatus()).isEqualTo(BetOptionStatus.LOSER);

        // El ticket ganador se redime y cobra quantity * cuota decimal (3 * 2.50 = 7.50)
        assertThat(winnerTicket.getState()).isEqualTo(TicketState.REDEEMED);
        assertThat(winnerTicket.getResolvedDate()).isNotNull();
        assertThat(loserTicket.getState()).isEqualTo(TicketState.LOST);
        assertThat(loserTicket.getResolvedDate()).isNotNull();

        assertThat(better.getCoins()).isEqualByComparingTo(new BigDecimal("107.50"));
    }

    private BetOption option(UUID uuid, BigDecimal totalPool) {
        BetOption option = new BetOption();
        option.setUuid(uuid);
        option.setBet(bet);
        option.setDescription(uuid.toString());
        option.setTotalPool(totalPool);
        option.setCurrentRate(BigDecimal.ONE);
        option.setStatus(BetOptionStatus.PENDING);
        return option;
    }

    private BetTicket ticket(BetOption option, User user, int quantity) {
        BetTicket ticket = new BetTicket();
        ticket.setUuid(UUID.randomUUID());
        ticket.setBet(bet);
        ticket.setOption(option);
        ticket.setUser(user);
        ticket.setQuantity(quantity);
        ticket.setRate(1f);
        ticket.setState(TicketState.PENDING);
        ticket.setCreatedDate(Instant.now().minusSeconds(600));
        return ticket;
    }
}
