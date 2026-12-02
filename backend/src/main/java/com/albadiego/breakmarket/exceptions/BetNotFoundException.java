package com.albadiego.breakmarket.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

public class BetNotFoundException extends ErrorResponseException {
    // Constructor
    public BetNotFoundException(UUID betUUID) {
        super(
                HttpStatus.NOT_FOUND,
                asProblemDetail(betUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID betUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "No se ha encontrado la apuesta " + betUUID + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Apuesta no encontrada");

        // Devolver el objeto
        return problem;
    }
}
