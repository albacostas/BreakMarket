package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.NOT_FOUND, description = "Prueba de la apuesta no encontrada")
public class EvidenceNotFoundException extends ErrorResponseException {
    // Constructor
    public EvidenceNotFoundException(UUID evidenceUUID) {
        super(
                HttpStatus.NOT_FOUND,
                asProblemDetail(evidenceUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID evidenceUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "No se ha encontrado la prueba " + evidenceUUID + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Prueba de la apuesta no encontrada");

        // Devolver el objeto
        return problem;
    }
}
