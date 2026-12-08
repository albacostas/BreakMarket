package com.albadiego.breakmarket.utils.specifications;

import com.albadiego.breakmarket.model.Couple;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.UUID;

public class CoupleSpecification {

    public static Specification<Couple> coupleMemberEquals(List<UUID> memberUUIDs) {
        return (root, query, builder) -> {
            if(memberUUIDs == null || memberUUIDs.isEmpty()) {
                return builder.conjunction();
            }
            else{
                return builder.or(
                        root.get("personA").get("uuid").in(memberUUIDs),
                        root.get("personB").get("uuid").in(memberUUIDs)
                );
            }
        };
    }

    public static Specification<Couple> coupleNameEquals(List<String> memberNames) {
        return (root, query, builder) -> {
            if(memberNames == null || memberNames.isEmpty()) {
                return builder.conjunction();
            }

            List<Predicate> predicates = memberNames.stream()
                    .map(name -> {
                        String pattern = "%" + name.toLowerCase() + "%";

                        return builder.or(
                                builder.like(builder.lower(root.get("personA").get("fullName")), pattern),
                                builder.like(builder.lower(root.get("personB").get("fullName")), pattern)
                        );
                    }).toList();

            return builder.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<Couple> coupleStatusEquals(String status) {
        return (root, query, builder) -> status == null
                ? builder.conjunction()
                : builder.equal(root.get("status"), status);
    }
}
