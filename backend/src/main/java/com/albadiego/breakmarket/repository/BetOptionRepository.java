package com.albadiego.breakmarket.repository;

import com.albadiego.breakmarket.model.BetOption;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BetOptionRepository extends JpaRepository<BetOption, UUID> {
    List<BetOption> findByBetUuid(UUID betUuid);

    BetOption findByBet_UuidAndUuid(UUID betUuid, UUID uuid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from BetOption o where o.uuid = :uuid")
    Optional<BetOption> findByIdForUpdate(@Param("uuid") UUID uuid);
}
