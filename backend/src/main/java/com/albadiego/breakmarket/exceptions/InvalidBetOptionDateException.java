package com.albadiego.breakmarket.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.List;
import java.util.UUID;

public class InvalidBetOptionDateException extends ErrorResponseException {
    // Constructor
    public InvalidBetOptionDateException(List<String> invalidDates) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                asProblemDetail(invalidDates),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(List<String> invalidDates) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "Algunas de las fechas especificadas no son válidas: " + invalidDates + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Fechas para crear la apuesta inválidas");

        // Devolver el objeto
        return problem;
    }
}
