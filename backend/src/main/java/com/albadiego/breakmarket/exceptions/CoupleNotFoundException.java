package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.NOT_FOUND, description = "Pareja no encontrada")
public class CoupleNotFoundException extends ErrorResponseException {
    // Constructor
    public CoupleNotFoundException(UUID coupleUUID) {
        super(
                HttpStatus.NOT_FOUND,
                asProblemDetail(coupleUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID coupleUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "No se ha encontrado la pareja " + coupleUUID + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Pareja no encontrada");

        // Devolver el objeto
        return problem;
    }
}
