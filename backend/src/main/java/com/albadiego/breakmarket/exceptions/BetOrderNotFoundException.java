package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.NOT_FOUND, description = "No existe ningún pedido con el UUID especificado")
public class BetOrderNotFoundException extends ErrorResponseException {
    // Constructor
    public BetOrderNotFoundException(UUID orderUUID) {
        super(
                HttpStatus.NOT_FOUND,
                asProblemDetail(orderUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID orderUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "No se ha encontrado el pedido " + orderUUID + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Pedido no encontrado");

        // Devolver el objeto
        return problem;
    }
}
