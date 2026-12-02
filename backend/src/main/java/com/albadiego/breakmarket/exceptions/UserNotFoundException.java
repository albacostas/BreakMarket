package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.NOT_FOUND, description = "Usuario no encontrado")
public class UserNotFoundException extends ErrorResponseException {
    // Constructor
    public UserNotFoundException(UUID userUUID) {
        super(
                HttpStatus.NOT_FOUND,
                asProblemDetail(userUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID userUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "No se ha encontrado el usuario " + userUUID + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Usuario no encontrado");

        // Devolver el objeto
        return problem;
    }
}
