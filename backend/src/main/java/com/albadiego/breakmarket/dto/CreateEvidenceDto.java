package com.albadiego.breakmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public record CreateEvidenceDto(
     @Schema(description = "Identificador único del usuario que envía la prueba. Se ignora: la identidad se toma del JWT", example = "123e4567-e89b-12d3-a456-426614174000")
     UUID authorUUID,

     @NotBlank(message = "La descripción de la prueba no puede estar vacía")
     @Schema(description = "Explicación de la prueba aportada", example = "Me encontré con el en un bar con otra chica")
     String comment
) { }
