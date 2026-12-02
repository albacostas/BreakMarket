package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.net.URI;
import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.NOT_FOUND, description = "Opción de la apuesta no encontrada")
public class BetOptionNotFoundException extends ErrorResponseException {
    // Constructor
    public BetOptionNotFoundException(UUID optionUUID) {
        super(
                HttpStatus.NOT_FOUND,
                asProblemDetail(optionUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID optionUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "No se ha encontrado la opción " + optionUUID + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Opción de la apuesta no encontrada");

        // Devolver el objeto
        return problem;
    }
}
