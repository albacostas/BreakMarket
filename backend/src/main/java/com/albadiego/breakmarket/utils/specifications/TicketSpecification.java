package com.albadiego.breakmarket.utils.specifications;

import com.albadiego.breakmarket.model.BetTicket;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

public class TicketSpecification {

    public static Specification<BetTicket> ticketBetUuidEquals(UUID betUuid) {
        return (root, query, builder) -> betUuid == null
                ? builder.conjunction()
                : builder.equal(root.get("bet").get("uuid"), betUuid);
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

    public static Specification<BetTicket> ticketDateRangeStarts(LocalDate date) {
        return (root, query, builder) -> date == null
                ? builder.conjunction()
                : builder.greaterThanOrEqualTo(root.get("createdDate"), date.atStartOfDay(ZoneId.of("Europe/Madrid")).toInstant());
    }

    public static Specification<BetTicket> ticketDateRangeEnds(LocalDate date) {
        return (root, query, builder) -> date == null
                ? builder.conjunction()
                : builder.lessThan(root.get("createdDate"), date.plusDays(1).atStartOfDay(ZoneId.of("Europe/Madrid")).toInstant());
    }
}
