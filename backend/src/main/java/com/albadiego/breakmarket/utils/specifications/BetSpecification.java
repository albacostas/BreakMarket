package com.albadiego.breakmarket.utils.specifications;

import com.albadiego.breakmarket.model.Bet;
import org.springframework.cglib.core.Local;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.Date;

public class BetSpecification {

    public static Specification<Bet> betCoupleUuidEquals(UUID coupleUUID) {
        return (root, query, builder) -> {
            if(coupleUUID == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("couple").get("uuid"), coupleUUID);
            }
        };
    }

    public static Specification<Bet> betPersonUuidEquals(List<UUID> personUUIDs) {
        return (root, query, builder) -> {
            if(personUUIDs == null || personUUIDs.isEmpty()) {
                return builder.conjunction();
            }
            else{
                return builder.or(
                        root.get("couple").get("personA").get("uuid").in(personUUIDs),
                        root.get("couple").get("personB").get("uuid").in(personUUIDs)
                );
            }
        };
    }

    public static Specification<Bet> betDescriptionContains(String description) {
        return (root, query, builder) -> {
            if(description == null) {
                return builder.conjunction();
            }
            else{
                return builder.like(
                        builder.lower(root.get("description")),
                        "%" + description.toLowerCase() + "%"
                );
            }
        };
    }

    public static Specification<Bet> betCreatorUuidEquals(UUID creatorUUID) {
        return (root, query, builder) -> {
            if(creatorUUID == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("creator").get("uuid"), creatorUUID);
            }
        };
    }

    public static Specification<Bet> betTypeEquals(String type) {
        return (root, query, builder) -> {
            if(type == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("type"), type);
            }
        };
    }

    public static Specification<Bet> betStateEquals(String state) {
        return (root, query, builder) -> state == null
                ? builder.conjunction()
                : builder.equal(root.get("state"), state);
    }

    public static Specification<Bet> betRangeStart(LocalDate startDate) {
        return (root, query, builder) -> startDate == null
                ? builder.conjunction()
                : builder.greaterThanOrEqualTo(root.get("endDate"), startDate.atStartOfDay(ZoneId.of("Europe/Madrid")).toInstant());
    }

    public static Specification<Bet> betRangeEnd(LocalDate endDate) {
        return (root, query, builder) -> endDate == null
                ? builder.conjunction()
                : builder.lessThanOrEqualTo(root.get("startDate"), endDate.atStartOfDay(ZoneId.of("Europe/Madrid")).toInstant());
    }
}
