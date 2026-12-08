package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.model.Bet;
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
        @JsonView(BetDto.BetDtoSummaryView.class)
        @Schema(description = "Identificador único de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID uuid,
        @JsonView(BetDto.BetDtoCompleteView.class)
        @Schema(description = "Identificador único del usuario que creó la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID creatorUuid,
        @JsonView(BetDto.BetDtoCompleteView.class)
        @Schema(description = "Identificador único de la pareja sobre la que se realiza la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID coupleUuid,
        @JsonView(BetDto.BetDtoSummaryView.class)
        @Schema(description = "Tipo de la apuesta", example = "YES_NO")
        BetType type,
        @JsonView(BetDto.BetDtoSummaryView.class)
        @Schema(description = "Título de la apuesta", example = "¿Durarán juntos más de un año?")
        String description,
        @JsonView(BetDto.BetDtoSummaryView.class)
        @Schema(description = "Estado de la apuesta", example = "ACTIVE")
        BetState state,
        // TODO - Comprobar documentación de fechas
        @JsonView(BetDto.BetDtoCompleteView.class)
        Instant startDate,
        @JsonView(BetDto.BetDtoCompleteView.class)
        Instant endDate
) {
        // Crear vistas diferentes dependiendo del estado
        public interface BetDtoSummaryView {}
        public interface BetDtoCompleteView extends BetDtoSummaryView{}

        // Método para convertir de objeto del modelo a DTO
        public static BetDto from(Bet bet) {
                return new BetDto(
                        bet.getUuid(),
                        bet.getCreator().getUuid(),
                        bet.getCouple().getUuid(),
                        bet.getType(),
                        bet.getDescription(),
                        bet.getState(),
                        bet.getStartDate(),
                        bet.getEndDate()
                );
        }
}