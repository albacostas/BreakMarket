package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.utils.enums.BetState;
import com.albadiego.breakmarket.utils.enums.BetType;
import com.fasterxml.jackson.annotation.JsonView;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

/*
    Estructura que se enviará en formato JSON
*/
public record BetDto(
        @JsonView(BetDtoSummaryView.class)
        @Schema(description = "Identificador único de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID uuid,
        @JsonView(BetDtoCompleteView.class)
        @Schema(description = "Identificador único del usuario que creó la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID creatorUuid,
        @JsonView(BetDtoCompleteView.class)
        @Schema(description = "Identificador único de la pareja sobre la que se realiza la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID coupleUuid,
        @JsonView(BetDtoSummaryView.class)
        @Schema(description = "Tipo de la apuesta", example = "YES_NO")
        BetType type,
        @JsonView(BetDtoSummaryView.class)
        @Schema(description = "Título de la apuesta", example = "¿Durarán juntos más de un año?")
        String description,
        @JsonView(BetDtoSummaryView.class)
        @Schema(description = "Estado de la apuesta", example = "ACTIVE")
        BetState state,
        // TODO - Comprobar documentación de fechas
        @JsonView(BetDtoCompleteView.class)
        Instant startDate,
        @JsonView(BetDtoCompleteView.class)
        Instant endDate
) {
        // Crear vistas diferentes dependiendo del estado
        public interface BetDtoSummaryView {}
        public interface BetDtoCompleteView extends BetDtoSummaryView{}
}