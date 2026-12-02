package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.math.BigDecimal;

@ApiErrorStatus(value = HttpStatus.UNPROCESSABLE_CONTENT, description = "El usuario tiene monedas insuficientes")
public class NotEnoughCoinsException extends ErrorResponseException {
    // Constructor
    public NotEnoughCoinsException(BigDecimal availableCoins, BigDecimal purchaseCoins) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                asProblemDetail(availableCoins, purchaseCoins),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(BigDecimal availableCoins, BigDecimal purchaseCoins) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "No tienes monedas suficientes para hacer una compra de " + purchaseCoins + " monedas."
        );

        // Establecer sus parámetros
        problem.setTitle("Monedas insuficientes");
        problem.setProperty("availableCoins", availableCoins);

        // Devolver el objeto
        return problem;
    }
}
