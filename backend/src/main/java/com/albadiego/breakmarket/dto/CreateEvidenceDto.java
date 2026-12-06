package com.albadiego.breakmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateEvidenceDto(
     // El creador de la prueba se puede extraer de los claims
     @NotNull(message = "El UUID de la opción para la que se aporta la prueba no puede ser nulo")
     @Schema(description = "Identificador único de la opción para la que envía la prueba", example = "123e4567-e89b-12d3-a456-426614174000")
     UUID optionUUID,
     @NotBlank(message = "La descripción de la prueba no puede estar vacía")
     @Schema(description = "Explicación de la prueba aportada", example = "Me encontré con el en un bar con otra chica")
     String comment
) { }
