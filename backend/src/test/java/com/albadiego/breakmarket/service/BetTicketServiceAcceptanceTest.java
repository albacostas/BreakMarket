package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.BetTicketDto;
import com.albadiego.breakmarket.dto.CreateBetTicketDto;
import com.albadiego.breakmarket.exceptions.BetClosedException;
import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.BetTicket;
import com.albadiego.breakmarket.model.Couple;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.BetOptionRepository;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.BetTicketRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import com.albadiego.breakmarket.service.BetTicketService;
import com.albadiego.breakmarket.utils.enums.BetState;
import com.albadiego.breakmarket.utils.enums.BetType;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.springframework.context.ApplicationEventPublisher;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BetTicketServiceAcceptanceTest {

    private static final UUID BET_UUID = UUID.randomUUID();
    private static final UUID JWT_USER_UUID = UUID.randomUUID();
    private static final UUID YES_UUID = UUID.randomUUID();
    private static final UUID NO_UUID = UUID.randomUUID();
    private static final UUID TICKET_UUID = UUID.randomUUID();

    @Mock private BetRepository betRepository;
    @Mock private UserRepository userRepository;
    @Mock private BetOptionRepository optionRepository;
    @Mock private BetTicketRepository ticketRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    private BetTicketService service;
    private User user;
    private Bet bet;
    private BetOption yes;
    private BetOption no;

    @BeforeEach
    void setUp() {
        service = new BetTicketService(betRepository, userRepository, optionRepository, ticketRepository, eventPublisher);
        when(betRepository.save(any(Bet.class))).thenAnswer(invocation -> invocation.getArgument(0));

        user = new User();
        user.setUuid(JWT_USER_UUID);
        user.setCoins(new BigDecimal("100"));

        bet = new Bet();
        bet.setUuid(BET_UUID);
        bet.setCreator(user);
        bet.setCouple(new Couple());
        bet.setType(BetType.YES_NO);
        bet.setState(BetState.ACTIVE);
        bet.setStartDate(Instant.now().minusSeconds(120));
        bet.setEndDate(Instant.now().plusSeconds(3600));
        bet.setBetTickets(new ArrayList<>());

        yes = option(YES_UUID, new BigDecimal("2.0000"), 1);
        no = option(NO_UUID, new BigDecimal("2.0000"), 1);        bet.setBetOptions(List.of(yes, no));

        when(betRepository.findById(BET_UUID)).thenReturn(Optional.of(bet));
        when(betRepository.findByIdForUpdate(BET_UUID)).thenReturn(Optional.of(bet));
        when(userRepository.findById(JWT_USER_UUID)).thenReturn(Optional.of(user));
        when(userRepository.findByIdForUpdate(JWT_USER_UUID)).thenReturn(Optional.of(user));
        when(optionRepository.findByIdForUpdate(any(UUID.class))).thenAnswer(invocation -> {
            UUID uuid = invocation.getArgument(0);
            return bet.getBetOptions().stream()
                    .filter(option -> option.getUuid().equals(uuid))
                    .findFirst();
        });
        when(ticketRepository.save(any(BetTicket.class))).thenAnswer(invocation -> {
            BetTicket ticket = invocation.getArgument(0);
            if (ticket.getUuid() == null) {
                ticket.setUuid(TICKET_UUID);
            }
            return ticket;
        });
    }

    @Test
    void findByBetFiltersTicketsByBetUuid() {
        when(ticketRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<BetTicketDto> result = service.findByBet(BET_UUID, null, null, null, PageRequest.of(0, 10));

        assertThat(result.getContent()).isEmpty();
        @SuppressWarnings({"rawtypes", "unchecked"})
        ArgumentCaptor<Specification<BetTicket>> captor = ArgumentCaptor.forClass(Specification.class);
        verify(ticketRepository).findAll(captor.capture(), any(PageRequest.class));

        @SuppressWarnings("unchecked")
        Root<BetTicket> root = mock(Root.class);
        Path<Object> betPath = mock(Path.class);
        Path<Object> uuidPath = mock(Path.class);
        when(root.get("bet")).thenReturn(betPath);
        when(betPath.get("uuid")).thenReturn(uuidPath);

        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        captor.getValue().toPredicate(root, mock(CriteriaQuery.class), builder);

        verify(builder).equal(uuidPath, BET_UUID);
    }

    @Test
    void createChargesQuantityAndRecalculatesPoolsAndRates() {
        BetTicketDto ticket = service.create(
                BET_UUID,
                new CreateBetTicketDto(YES_UUID, 3),
                JWT_USER_UUID);

        assertThat(ticket.quantity()).isEqualTo(3);
        // El ticket bloquea la cuota vigente ANTES de la apuesta (la que vio el usuario),
        // aunque los pools y las cuotas del mercado se recalculen después.
        assertThat(ticket.rate()).isEqualTo(2.0f);
        assertThat(user.getCoins()).isEqualByComparingTo(new BigDecimal("97"));
        assertThat(yes.getTotalPool()).isEqualByComparingTo(new BigDecimal("4"));
        assertThat(no.getTotalPool()).isEqualByComparingTo(new BigDecimal("1"));
        assertThat(yes.getCurrentRate()).isEqualByComparingTo(new BigDecimal("1.2500"));
        assertThat(no.getCurrentRate()).isEqualByComparingTo(new BigDecimal("5.0000"));
        verify(userRepository).save(user);
        verify(betRepository).save(bet);
    }

    @Test
    void createUsesJwtUserEvenWhenBodySpecifiesAnotherUser() {
        BetTicketDto ticket = service.create(
                BET_UUID,
                new CreateBetTicketDto(NO_UUID, 1),
                JWT_USER_UUID);

        assertThat(ticket.userUuid()).isEqualTo(JWT_USER_UUID);
    }

    @Test
    void createRejectsTicketWhenBetEndDateHasPassed() {
        bet.setEndDate(Instant.now().minusSeconds(60));

        assertThatThrownBy(() -> service.create(
                BET_UUID,
                new CreateBetTicketDto(YES_UUID, 1),
                JWT_USER_UUID))
                .isInstanceOf(BetClosedException.class);

        // No se cobra al usuario ni se persiste ningún ticket
        assertThat(user.getCoins()).isEqualByComparingTo(new BigDecimal("100"));
        verify(userRepository, never()).save(any());
        verify(ticketRepository, never()).save(any());
        verify(betRepository, never()).save(any());
    }

    private BetOption option(UUID uuid, BigDecimal rate, int pool) {
        BetOption option = new BetOption();
        option.setUuid(uuid);
        option.setBet(bet);
        option.setDescription(uuid.toString());
        option.setCurrentRate(rate);
        option.setTotalPool(BigDecimal.valueOf(pool));
        return option;
    }
}
