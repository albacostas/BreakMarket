package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.CONFLICT, description = "El pedido ya ha sido procesado")
public class BetOrderAlreadyExecutedException extends ErrorResponseException {
    // Constructor
    public BetOrderAlreadyExecutedException(UUID orderUUID) {
        super(
                HttpStatus.CONFLICT,
                asProblemDetail(orderUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID orderUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Ya se ha procesado el pedido " + orderUUID + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Pedido ya procesado");

        // Devolver el objeto
        return problem;
    }
}
