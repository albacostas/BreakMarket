package com.albadiego.breakmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record ImageUploadResponseDto(
        @Schema(description = "Identificador único asignado a la imagen", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID imageId,
        @Schema(description = "Clave del objeto que debe enviarse al confirmar la subida", example = "resources/123e4567-e89b-12d3-a456-426614174000/123e4567-e89b-12d3-a456-426614174001.jpg", accessMode = Schema.AccessMode.READ_ONLY)
        String key,
        @Schema(description = "URL de S3 para subir la imagen, válida durante 5 minutos", example = "https://bucket.s3.amazonaws.com/resources/...", accessMode = Schema.AccessMode.READ_ONLY)
        String uploadUrl
) {
}
