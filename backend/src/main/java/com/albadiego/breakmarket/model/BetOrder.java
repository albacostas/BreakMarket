package com.albadiego.breakmarket.model;

import com.albadiego.breakmarket.dto.BetOrderDto;
import com.albadiego.breakmarket.utils.enums.BetOrderStatus;
import com.albadiego.breakmarket.utils.enums.BetOrderType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "bet_order")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BetOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID uuid;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "user_uuid",
            nullable = false
    )
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "bet_uuid",
            nullable = false
    )
    private Bet bet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "option_uuid",
            nullable = false
    )
    private BetOption option;

    @Column(nullable = false)
    private BigDecimal targetRate;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private BetOrderType orderType;

    @Column(nullable = false)
    private Instant createdDate;

    @Column(nullable = true)
    private Instant resolvedDate;

    @Column(nullable = false)
    private BetOrderStatus status;

    @Column(nullable = true)
    private String errorMessage;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "betTicket_uuid",
            nullable = true
    )
    private BetTicket betTicket;
}
