package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.NOT_FOUND, description = "No existe ninguna imagen con el UUID especificado")
public class ImageNotFoundException extends ErrorResponseException {
    // Constructor
    public ImageNotFoundException(UUID imageId, UUID evidenceUuid) {
        super(
                HttpStatus.NOT_FOUND,
                asProblemDetail(imageId, evidenceUuid),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID imageId, UUID evidenceUuid) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "No se ha encontrado la imagen " + imageId + " en la prueba " + evidenceUuid + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Imagen no encontrada");

        // Devolver el objeto
        return problem;
    }
}
