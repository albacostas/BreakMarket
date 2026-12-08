package com.albadiego.breakmarket.utils.specifications;

import com.albadiego.breakmarket.model.BetOrder;
import com.albadiego.breakmarket.utils.enums.BetOrderStatus;
import com.albadiego.breakmarket.utils.enums.BetOrderType;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

public class BetOrderSpecification {

    public static Specification<BetOrder> orderOptionEquals(UUID optionUUID) {
        return (root, query, builder) -> {
            if(optionUUID == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("option").get("uuid"), optionUUID);
            }
        };
    }

    public static Specification<BetOrder> orderBetUuidEquals(UUID betUUID) {
        return (root, query, builder) -> {
            if(betUUID == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("bet").get("uuid"), betUUID);
            }
        };
    }

    public static Specification<BetOrder> orderTypeEquals(BetOrderType orderType) {
        return (root, query, builder) -> {
            if(orderType == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("orderType"), orderType);
            }
        };
    }

    public static Specification<BetOrder> orderStatusEquals(BetOrderStatus orderStatus) {
        return (root, query, builder) -> {
            if(orderStatus == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("status"), orderStatus);
            }
        };
    }

    public static Specification<BetOrder> orderDateStarts(LocalDate date) {
        return (root, query, builder) -> {
            if(date == null) {
                return builder.conjunction();
            }
            else{
                return builder.greaterThanOrEqualTo(root.get("createdDate"), date.atStartOfDay(ZoneId.of("Europe/Madrid")).toInstant());
            }
        };
    }

    public static Specification<BetOrder> orderDateEnds(LocalDate date) {
        return (root, query, builder) -> {
            if(date == null) {
                return builder.conjunction();
            }
            else{
                return builder.lessThan(root.get("createdDate"), date.plusDays(1).atStartOfDay(ZoneId.of("Europe/Madrid")).toInstant());
            }
        };
    }
}
