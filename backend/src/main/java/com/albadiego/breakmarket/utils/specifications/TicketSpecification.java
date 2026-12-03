package com.albadiego.breakmarket.utils.specifications;

import com.albadiego.breakmarket.model.BetTicket;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

public class TicketSpecification {

    public static Specification<BetTicket> ticketBetUuidEquals(UUID betUuid) {
        return (root, query, builder) -> betUuid == null
                ? builder.conjunction()
                : builder.equal(root.get("bet").get("uuid"), betUuid);
    }

    public static Specification<BetTicket> ticketCreatedDateAfterOrEqual(LocalDate date) {
        return (root, query, builder) -> date == null
                ? builder.conjunction()
                : builder.greaterThanOrEqualTo(root.get("createdDate"), date.atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    public static Specification<BetTicket> ticketUserUuidEquals(UUID authorUUID) {
        return (root, query, builder) -> {
            if(authorUUID == null) {
                return builder.conjunction();
            }
            else{
                return builder.equal(root.get("user").get("uuid"), authorUUID);
            }
        };
    }

    public static Specification<BetTicket> ticketOptionTypeEquals(UUID option) {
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
