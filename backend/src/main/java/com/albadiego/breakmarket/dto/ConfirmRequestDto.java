package com.albadiego.breakmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record ConfirmRequestDto(
        @NotNull(message = "El UUID de la imagen no puede ser nulo")
        @Schema(description = "UUID de la imagen devuelto al solicitar la URL de subida", example = "123e4567-e89b-12d3-a456-426614174000")
        UUID imageId,
        @NotBlank(message = "La clave de S3 no puede estar vacía")
        @Size(max = 512)
        @Schema(description = "Clave del objeto en S3 devuelta al solicitar la URL de subida", example = "resources/123e4567-e89b-12d3-a456-426614174000/123e4567-e89b-12d3-a456-426614174001.jpg", maxLength = 512)
        String key,
        @NotBlank(message = "El nombre del archivo no puede estar vacío")
        @Size(max = 255)
        @Schema(description = "Nombre original del archivo de imagen", example = "prueba.jpg", maxLength = 255)
        String filename,
        @NotBlank(message = "El tipo de contenido no puede estar vacío")
        @Size(max = 100)
        @Schema(
                description = "Tipo MIME usado para solicitar la URL de subida",
                example = "image/jpeg",
                allowableValues = {"image/jpeg", "image/png", "image/webp"},
                maxLength = 100
        )
        String contentType
) {}
