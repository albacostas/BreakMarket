package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.model.EvidenceImage;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record ImageDto(
        @Schema(description = "Identificador único de la imagen", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID id,
        @Schema(description = "Nombre original del archivo de imagen", example = "prueba.jpg", accessMode = Schema.AccessMode.READ_ONLY)
        String filename,
        @Schema(description = "URL temporal para descargar la imagen", example = "https://bucket.s3.amazonaws.com/resources/...", accessMode = Schema.AccessMode.READ_ONLY)
        String url,
        @Schema(description = "Tipo MIME de la imagen", example = "image/jpeg", accessMode = Schema.AccessMode.READ_ONLY)
        String contentType
) {
    public static ImageDto from(EvidenceImage image, String url) {
        return new ImageDto(
                image.getId(),
                image.getFilename(),
                url,
                image.getContentType()
        );
    }
}
