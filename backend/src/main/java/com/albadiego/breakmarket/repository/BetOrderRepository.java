package com.albadiego.breakmarket.repository;

import com.albadiego.breakmarket.dto.BetOrderDto;
import com.albadiego.breakmarket.model.BetOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BetOrderRepository extends JpaRepository<BetOrder, UUID>, JpaSpecificationExecutor<BetOrder> {
    List<BetOrder> findByUser_Uuid(UUID userUuid);

    List<BetOrder> findByBet_Uuid(UUID betUuid);
}
