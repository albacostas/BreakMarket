package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.BetOrderDto;
import com.albadiego.breakmarket.dto.CreateBetOrderDto;
import com.albadiego.breakmarket.exceptions.BetClosedException;
import com.albadiego.breakmarket.exceptions.BetOptionNotFoundException;
import com.albadiego.breakmarket.exceptions.BetOrderAlreadyExecutedException;
import com.albadiego.breakmarket.exceptions.BetOrderNotFoundException;
import com.albadiego.breakmarket.exceptions.NotEnoughCoinsException;
import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.BetOrder;
import com.albadiego.breakmarket.model.BetTicket;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.BetOptionRepository;
import com.albadiego.breakmarket.repository.BetOrderRepository;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.BetTicketRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import com.albadiego.breakmarket.utils.enums.BetOrderStatus;
import com.albadiego.breakmarket.utils.enums.BetOrderType;
import com.albadiego.breakmarket.utils.enums.BetState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BetOrderServiceAcceptanceTest {

    private static final UUID BET_UUID = UUID.randomUUID();
    private static final UUID OTHER_BET_UUID = UUID.randomUUID();
    private static final UUID USER_UUID = UUID.randomUUID();
    private static final UUID YES_UUID = UUID.randomUUID();
    private static final UUID NO_UUID = UUID.randomUUID();
    private static final UUID ORDER_UUID = UUID.randomUUID();
    private static final UUID TICKET_UUID = UUID.randomUUID();

    @Mock private BetRepository betRepository;
    @Mock private UserRepository userRepository;
    @Mock private BetOptionRepository betOptionRepository;
    @Mock private BetTicketRepository ticketRepository;
    @Mock private BetOrderRepository betOrderRepository;

    private BetOrderService service;
    private Bet bet;
    private User user;
    private BetOption yes;
    private BetOption no;

    @BeforeEach
    void setUp() {
        service = new BetOrderService(
                betRepository, userRepository, betOptionRepository, ticketRepository, betOrderRepository);

        user = new User();
        user.setUuid(USER_UUID);
        user.setCoins(new BigDecimal("100"));

        yes = new BetOption();
        yes.setUuid(YES_UUID);
        yes.setDescription("Sí");
        yes.setCurrentRate(new BigDecimal("0.60"));
        yes.setTotalPool(BigDecimal.valueOf(60));

        no = new BetOption();
        no.setUuid(NO_UUID);
        no.setDescription("No");
        no.setCurrentRate(new BigDecimal("0.40"));
        no.setTotalPool(BigDecimal.valueOf(40));

        bet = new Bet();
        bet.setUuid(BET_UUID);
        bet.setState(BetState.ACTIVE);
        bet.setStartDate(Instant.now());
        bet.setEndDate(Instant.now().plusSeconds(86_400));
        List<BetOption> options = new ArrayList<>(List.of(yes, no));
        bet.setBetOptions(options);
        yes.setBet(bet);
        no.setBet(bet);

        when(betRepository.findById(BET_UUID)).thenReturn(Optional.of(bet));
        when(betRepository.findByIdForUpdate(BET_UUID)).thenReturn(Optional.of(bet));
        when(betRepository.existsById(BET_UUID)).thenReturn(true);
        when(userRepository.findById(USER_UUID)).thenReturn(Optional.of(user));
        when(userRepository.findByIdForUpdate(USER_UUID)).thenReturn(Optional.of(user));
        when(betOptionRepository.findByIdForUpdate(YES_UUID)).thenReturn(Optional.of(yes));
        when(betOptionRepository.findByIdForUpdate(NO_UUID)).thenReturn(Optional.of(no));
        when(betOrderRepository.save(any(BetOrder.class))).thenAnswer(invocation -> {
            BetOrder order = invocation.getArgument(0);
            if (order.getUuid() == null) {
                order.setUuid(ORDER_UUID);
            }
            return order;
        });
        when(ticketRepository.save(any(BetTicket.class))).thenAnswer(invocation -> {
            BetTicket ticket = invocation.getArgument(0);
            if (ticket.getUuid() == null) {
                ticket.setUuid(TICKET_UUID);
            }
            return ticket;
        });
        when(betRepository.save(any(Bet.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createExecutesOrderWhenBuyHigherConditionIsMet() {
        CreateBetOrderDto dto = new CreateBetOrderDto(
                USER_UUID, YES_UUID, 2, BetOrderType.BUY_HIGHER, new BigDecimal("0.50"));

        BetOrderDto result = service.create(BET_UUID, USER_UUID, dto);

        assertThat(result.status()).isEqualTo(BetOrderStatus.COMPLETED);
        assertThat(result.ticket()).isEqualTo(TICKET_UUID);
        assertThat(user.getCoins()).isEqualByComparingTo("98.80");
        assertThat(result.quantity()).isEqualTo(2);
        verify(ticketRepository).save(any(BetTicket.class));
        verify(betRepository).save(bet);
    }

    @Test
    void createKeepsOrderPendingWhenConditionIsNotMet() {
        CreateBetOrderDto dto = new CreateBetOrderDto(
                USER_UUID, YES_UUID, 2, BetOrderType.BUY_HIGHER, new BigDecimal("0.90"));

        BetOrderDto result = service.create(BET_UUID, USER_UUID, dto);

        assertThat(result.status()).isEqualTo(BetOrderStatus.PENDING);
        assertThat(result.ticket()).isNull();
        assertThat(user.getCoins()).isEqualByComparingTo("100");
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void createExecutesBuyLowerOrderWhenPriceIsBelowTarget() {
        CreateBetOrderDto dto = new CreateBetOrderDto(
                USER_UUID, NO_UUID, 1, BetOrderType.BUY_LOWER, new BigDecimal("0.50"));

        BetOrderDto result = service.create(BET_UUID, USER_UUID, dto);

        assertThat(result.status()).isEqualTo(BetOrderStatus.COMPLETED);
        assertThat(user.getCoins()).isEqualByComparingTo("99.60");
    }

    @Test
    void createRejectsClosedBet() {
        bet.setState(BetState.CLOSED);

        CreateBetOrderDto dto = new CreateBetOrderDto(
                USER_UUID, YES_UUID, 1, BetOrderType.BUY_HIGHER, new BigDecimal("0.50"));

        assertThatThrownBy(() -> service.create(BET_UUID, USER_UUID, dto))
                .isInstanceOf(BetClosedException.class);

        verify(ticketRepository, never()).save(any());
        verify(betOrderRepository, never()).save(any());
    }

    @Test
    void createRejectsOptionThatDoesNotBelongToTheBet() {
        CreateBetOrderDto dto = new CreateBetOrderDto(
                USER_UUID, UUID.randomUUID(), 1, BetOrderType.BUY_HIGHER, new BigDecimal("0.50"));

        assertThatThrownBy(() -> service.create(BET_UUID, USER_UUID, dto))
                .isInstanceOf(BetOptionNotFoundException.class);
    }

    @Test
    void createRejectsOrderWhenUserHasNotEnoughCoins() {
        user.setCoins(new BigDecimal("1.00"));

        CreateBetOrderDto dto = new CreateBetOrderDto(
                USER_UUID, YES_UUID, 2, BetOrderType.BUY_HIGHER, new BigDecimal("0.50"));

        assertThatThrownBy(() -> service.create(BET_UUID, USER_UUID, dto))
                .isInstanceOf(NotEnoughCoinsException.class);

        verify(ticketRepository, never()).save(any());
        verify(betOrderRepository, never()).save(any());
    }

    @Test
    void deleteRemovesPendingOrder() {
        BetOrder order = order(BetOrderStatus.PENDING, bet);
        when(betOrderRepository.findById(ORDER_UUID)).thenReturn(Optional.of(order));

        service.delete(BET_UUID, ORDER_UUID);

        verify(betOrderRepository).delete(order);
    }

    @Test
    void deleteRejectsAlreadyExecutedOrder() {
        BetOrder order = order(BetOrderStatus.COMPLETED, bet);
        when(betOrderRepository.findById(ORDER_UUID)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.delete(BET_UUID, ORDER_UUID))
                .isInstanceOf(BetOrderAlreadyExecutedException.class);

        verify(betOrderRepository, never()).delete(any(BetOrder.class));
    }

    @Test
    void findByIdRejectsOrderFromAnotherBet() {
        Bet otherBet = new Bet();
        otherBet.setUuid(OTHER_BET_UUID);
        BetOrder order = order(BetOrderStatus.PENDING, otherBet);
        when(betOrderRepository.findById(ORDER_UUID)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.findById(BET_UUID, ORDER_UUID))
                .isInstanceOf(BetOrderNotFoundException.class);
    }

    @Test
    void findByIdReturnsOrderFromRequestedBet() {
        BetOrder order = order(BetOrderStatus.PENDING, bet);
        when(betOrderRepository.findById(ORDER_UUID)).thenReturn(Optional.of(order));

        BetOrderDto result = service.findById(BET_UUID, ORDER_UUID);

        assertThat(result.orderUUID()).isEqualTo(ORDER_UUID);
        assertThat(result.betUUID()).isEqualTo(BET_UUID);
    }

    @Test
    void findByBetQueriesWithABetFilterAndReturnsOrders() {
        BetOrder order = order(BetOrderStatus.PENDING, bet);
        when(betOrderRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(order)));

        List<BetOrderDto> result = service.findByBet(
                BET_UUID, null, null, null, null, null, PageRequest.of(0, 10)).getContent();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().orderUUID()).isEqualTo(ORDER_UUID);
    }

    private BetOrder order(BetOrderStatus status, Bet orderBet) {
        BetOrder order = new BetOrder();
        order.setUuid(ORDER_UUID);
        order.setUser(user);
        order.setBet(orderBet);
        order.setOption(yes);
        order.setTargetRate(new BigDecimal("0.50"));
        order.setQuantity(1);
        order.setStatus(status);
        order.setCreatedDate(Instant.now());
        return order;
    }
}
