package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.net.URI;
import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.CONFLICT, description = "La apuesta ya se ha cerrado")
public class BetClosedException extends ErrorResponseException {
    // Constructor
    public BetClosedException(UUID betUUID) {
        super(
                HttpStatus.CONFLICT,
                asProblemDetail(betUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID betUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "La apuesta " + betUUID + " ya se ha cerrado y no acepta más apuestas."
        );

        // Establecer sus parámetros
        problem.setTitle("Apuesta cerrada");

        // Devolver el objeto
        return problem;
    }
}
