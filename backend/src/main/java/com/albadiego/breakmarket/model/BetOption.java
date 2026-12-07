package com.albadiego.breakmarket.model;

import com.albadiego.breakmarket.utils.enums.BetOptionStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "bet_options")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BetOption {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID uuid;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bet_uuid", nullable = false)
    private Bet bet;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false, precision = 8, scale = 4)
    private BigDecimal currentRate;

    @Column(nullable = false)
    private BigDecimal totalPool;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private BetOptionStatus status;

    @OneToMany(
            mappedBy = "option",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<Evidence> evidences;
}
