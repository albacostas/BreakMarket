package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.model.Evidence;
import com.albadiego.breakmarket.utils.enums.EvidenceState;
import com.fasterxml.jackson.annotation.JsonView;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

public record EvidenceDto (
        @JsonView(EvidenceSummaryView.class)
        @Schema(description = "Identificador único de la prueba", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID uuid,
        @JsonView(EvidenceSummaryView.class)
        @Schema(description = "Identificador único de la apuesta a la que se aporta la prueba", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID betUuid,
        @JsonView(EvidenceSummaryView.class)
        @Schema(description = "Opción a la que hace referencia la prueba", accessMode = Schema.AccessMode.READ_ONLY)
        UUID betOption,
        @JsonView(EvidenceCompleteView.class)
        @Schema(description = "Identificador único del usuario que envia la prueba", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID authorUuid,
        @JsonView(EvidenceSummaryView.class)
        @Schema(description = "Explicación de la prueba aportada", example = "Me encontré con el en un bar con otra chica")
        String comment,
        @JsonView(EvidenceSummaryView.class)
        Instant submittedDate,
        @JsonView(EvidenceSummaryView.class)
        @Schema(description = "Estado de revisión en el que se encuentra la prueba", example = "PENDING")
        EvidenceState state,
        @JsonView(EvidenceCompleteView.class)
        @Schema(description = "Identificador único del usuario que revisó la prueba", accessMode = Schema.AccessMode.READ_ONLY)
        UUID reviewerUuid,
        @JsonView(EvidenceCompleteView.class)
        @Schema(description = "Fecha de revisión de la prueba", accessMode = Schema.AccessMode.READ_ONLY)
        Instant reviewedDate
) {
        public interface EvidenceSummaryView {}
        public interface EvidenceCompleteView extends EvidenceSummaryView {}

        // Método para obtener el DTO a partir del objeto del modelo
        public static EvidenceDto from(Evidence evidence) {
                return new EvidenceDto(
                        evidence.getUuid(),
                        evidence.getBet().getUuid(),
                        evidence.getOption().getUuid(),
                        evidence.getAuthor().getUuid(),
                        evidence.getComment(),
                        evidence.getSubmittedDate(),
                        evidence.getState(),
                        evidence.getReviewer() == null ? null : evidence.getReviewer().getUuid(),
                        evidence.getReviewedDate()
                );
        }
}