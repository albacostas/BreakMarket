package com.albadiego.breakmarket.repository;

import com.albadiego.breakmarket.model.Evidence;
import com.albadiego.breakmarket.model.EvidenceImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EvidenceImageRepository extends JpaRepository<EvidenceImage, UUID> {
    Optional<EvidenceImage> findByIdAndEvidence_Uuid(UUID id, UUID evidenceUuid);

    Optional<EvidenceImage> findByIdAndEvidence(UUID id, Evidence evidence);

    List<EvidenceImage> findAllByEvidence_Uuid(UUID evidenceUuid);
}
