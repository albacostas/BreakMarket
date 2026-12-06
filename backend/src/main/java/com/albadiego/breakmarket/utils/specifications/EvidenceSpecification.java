package com.albadiego.breakmarket.utils.specifications;

import com.albadiego.breakmarket.model.Evidence;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.Date;

public class EvidenceSpecification {

    public static Specification<Evidence> evidenceStateEquals(String state) {
        return (root, query, builder) -> {
            if(state == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("state"), state);
            }
        };
    }

    public static Specification<Evidence> evidenceBetUuidEquals(UUID evidenceUuid) {
        return (root, query, builder) -> {
            if(evidenceUuid == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("bet").get("uuid"), evidenceUuid);
            }
        };
    }

    public static Specification<Evidence> optionUuidEquals(UUID optionUuid) {
        return (root, query, builder) -> {
            if(optionUuid == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("option").get("uuid"), optionUuid);
            }
        };
    }

    public static Specification<Evidence> dateRangeStarts(LocalDate dateStart) {
        return (root, query, builder) -> dateStart == null
                ? builder.conjunction()
                : builder.greaterThanOrEqualTo(root.get("submittedDate"), dateStart.atStartOfDay(ZoneId.of("Europe/Madrid")));
    }

    public static Specification<Evidence> dateRangeEnds(LocalDate dateEnds) {
        return (root, query, builder) -> dateEnds == null
                ? builder.conjunction()
                : builder.lessThanOrEqualTo(root.get("submittedDate"), dateEnds.atStartOfDay(ZoneId.of("Europe/Madrid")));
    }
}
