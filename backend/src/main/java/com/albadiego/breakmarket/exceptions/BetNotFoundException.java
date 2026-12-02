package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.NOT_FOUND, description = "No existe ninguna apuesta con el UUID especificado")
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
