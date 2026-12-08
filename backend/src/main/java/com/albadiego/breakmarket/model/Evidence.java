package com.albadiego.breakmarket.model;

import com.albadiego.breakmarket.utils.enums.EvidenceState;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "evidences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Evidence {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID uuid;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bet_uuid", nullable = false)
    private Bet bet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "option_uuid", nullable = false)
    private BetOption option;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id", nullable = true)
    private User reviewer;

    @Column(nullable = false)
    private String comment;

    @Column(nullable = false)
    private Instant submittedDate;

    @Column(nullable = true)
    private Instant reviewedDate;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private EvidenceState state;

    @OneToMany(
            mappedBy = "evidence",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<EvidenceImage> images;
}
