package com.albadiego.breakmarket.utils.specifications;

import com.albadiego.breakmarket.model.BetOrder;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

public class BetOrderSpecification {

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

    public static Specification<BetOrder> orderUserUuidEquals(UUID authorUUID) {
        return (root, query, builder) -> {
            if(authorUUID == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("user").get("uuid"), authorUUID);
            }
        };
    }

    public static Specification<BetOrder> orderOptionTypeEquals(UUID option) {
        return (root, query, builder) -> {
            if(option == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("option").get("uuid"), option);
            }
        };
    }
}
