package com.albadiego.breakmarket.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "resource_images")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EvidenceImage {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evidence_uuid", nullable = false)
    private Evidence evidence;

    private String s3Key;

    private String filename;

    private String contentType;

    private Instant createdAt;
}
