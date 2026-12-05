package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.utils.enums.TicketState;
import com.fasterxml.jackson.annotation.JsonView;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

public record BetTicketDto (
        @JsonView(BetTicketSummaryView.class)
        @Schema(description = "Identificador único del ticket de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID uuid,
        @JsonView(BetTicketCompleteView.class)
        @Schema(description = "Identificador único del usuario que compró el ticket", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID userUuid,
        @JsonView(BetTicketSummaryView.class)
        @Schema(description = "Identificador único de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID betUuid,
        @JsonView(BetTicketSummaryView.class)
        @Schema(description = "Identificador único de la opción dentro de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID optionUuid,
        @JsonView(BetTicketSummaryView.class)
        @Schema(description = "Tasa a la cual se compró esta opción", example = "0.4")
        Float rate,
        @JsonView(BetTicketSummaryView.class)
        @Schema(description = "Número de posiciones que se compraron a la vez", example = "2")
        Integer quantity,
        @JsonView(BetTicketCompleteView.class)
        @Schema(description = "Estado del ticket", example = "PENDING")
        TicketState state,
        @JsonView(BetTicketSummaryView.class)
        @Schema(description = "Fecha de creación del ticket", accessMode = Schema.AccessMode.READ_ONLY)
        Instant createdDate,
        @JsonView(BetTicketCompleteView.class)
        @Schema(description = "Fecha de resolución del ticket", example = "2026-12-03T10:00:00Z", accessMode = Schema.AccessMode.READ_ONLY)
        Instant resolvedDate

) {
        public interface BetTicketSummaryView {}
        public interface BetTicketCompleteView extends BetTicketSummaryView {}
}
