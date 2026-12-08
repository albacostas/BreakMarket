package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.utils.enums.BetOptionStatus;
import com.fasterxml.jackson.annotation.JsonView;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

public record BetOptionDto (
        @JsonView(BetOptionSummaryView.class)
        @Schema(description = "Identificador único de la opción dentro de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID uuid,
        @JsonView(BetOptionSummaryView.class)
        @Schema(description = "Descripción de la opción de la apuesta", example = "YES")
        String description,
        @JsonView(BetOptionSummaryView.class)
        @Schema(description = "Tasa actual para la opción de la apuesta", example = "0.603")
        BigDecimal currentRate,
        @JsonView(BetOptionCompleteView.class)
        @Schema(description = "Cantidad de dinero invertida en tickets de esta opción", example = "37.87")
        BigDecimal totalPool,

        @JsonView(BetOptionSummaryView.class)
        @Schema(description = "Estado de la opción dentro de la apuesta", example = "PENDING")
        BetOptionStatus status
) {
        public interface BetOptionSummaryView {}
        public interface BetOptionCompleteView extends BetOptionSummaryView {}

        // Método para convertir el objeto del modelo a DTO
        public static BetOptionDto from(BetOption betOption) {
                return new BetOptionDto(
                        betOption.getUuid(),
                        betOption.getDescription(),
                        betOption.getCurrentRate(),
                        betOption.getTotalPool(),
                        betOption.getStatus()
                );
        }
}
