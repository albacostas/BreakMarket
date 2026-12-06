package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.CONFLICT, description = "La prueba ya ha sido revisada")
public class EvidenceAlreadyReviewedException extends ErrorResponseException {
    // Constructor
    public EvidenceAlreadyReviewedException(UUID evidenceUUID) {
        super(
                HttpStatus.CONFLICT,
                asProblemDetail(evidenceUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID evidenceUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Ya se ha revisado la prueba " + evidenceUUID + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Prueba ya revisada");

        // Devolver el objeto
        return problem;
    }
}
