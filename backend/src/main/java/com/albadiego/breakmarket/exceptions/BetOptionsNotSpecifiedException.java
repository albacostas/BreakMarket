package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.net.URI;

@ApiErrorStatus(value = HttpStatus.BAD_REQUEST, description = "No se han especificado opciones para crear la apuesta")
public class BetOptionsNotSpecifiedException extends ErrorResponseException {
    // Constructor
    public BetOptionsNotSpecifiedException() {
        super(
                HttpStatus.BAD_REQUEST,
                asProblemDetail(),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail() {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "No se han especificado opciones para crear esta apuesta."
        );

        // Establecer sus parámetros
        problem.setTitle("Apuesta sin opciones");

        // Devolver el objeto
        return problem;
    }
}
