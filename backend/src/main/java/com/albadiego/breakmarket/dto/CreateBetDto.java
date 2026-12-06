package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.utils.enums.BetType;
import com.albadiego.breakmarket.utils.enums.ValueOfEnum;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;


/*
    Recoger los datos para publicar una nueva apuesta.
*/
public record CreateBetDto(
        // El usuario que la crea se puede leer directamente de los claims
        @NotNull(message = "El UUID de la pareja sobre la que se realiza la apuesta no puede ser nulo")
        @Schema(description = "Identificador único de la pareja sobre la que se realiza la apuesta", example = "123e4567-e89b-12d3-a456-426614174000")
        UUID coupleUuid,
        @NotNull(message = "El tipo de la apuesta no puede ser nulo")
        @Schema(description = "Tipo de la apuesta", example = "YES_NO")
        BetType type,
        @NotBlank(message = "El título de una apuesta no puede ser nulo ni estar vacío")
        @Schema(description = "Título de la apuesta", example = "¿Durarán juntos más de un año?")
        String description,
        @NotNull(message = "La fecha de cierre de la apuesta no puede ser nula")
        @Future(message = "La fecha de cierre de la apuesta debe ser futura")
        @Schema(description = "Fecha de cierre de la apuesta", format = "date", example = "2027-01-01")
        LocalDate endDate,
        @ArraySchema(schema = @Schema(description = "Descripción de la opción de la apuesta", example = "YES"))
        List<String> options
) {}