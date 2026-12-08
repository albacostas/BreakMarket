package com.albadiego.breakmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

public record UploadImageRequestDto(
        @NotBlank(message = "El nombre del archivo no puede estar vacío")
        @Size(max = 255)
        @Schema(description = "Nombre original del archivo de imagen", example = "prueba.jpg", maxLength = 255)
        String filename,
        @NotBlank(message = "El tipo de contenido no puede estar vacío")
        @Size(max = 100)
        @Schema(
                description = "Tipo MIME de la imagen",
                example = "image/jpeg",
                allowableValues = {"image/jpeg", "image/png", "image/webp"},
                maxLength = 100
        )
        String contentType
) {}
