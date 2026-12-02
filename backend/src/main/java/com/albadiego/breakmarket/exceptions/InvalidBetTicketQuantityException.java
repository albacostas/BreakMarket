package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

@ApiErrorStatus(value = HttpStatus.UNPROCESSABLE_CONTENT, description = "Cantidad para la apuesta inválida")
public class InvalidBetTicketQuantityException extends ErrorResponseException {
    // Constructor
    public InvalidBetTicketQuantityException(int quantity) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                asProblemDetail(quantity),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(int quantity) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "No se puede realizar una apuesta con la cantidad " + quantity + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Cantidad de la apuesta inválida");

        // Devolver el objeto
        return problem;
    }
}
