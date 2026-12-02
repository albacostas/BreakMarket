package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

@ApiErrorStatus(value = HttpStatus.CONFLICT, description = "Nombre de usuario ya en uso")
public class UsernameAlreadyUsedException extends ErrorResponseException {
    // Constructor
    public UsernameAlreadyUsedException(String username) {
        super(
                HttpStatus.CONFLICT,
                asProblemDetail(username),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(String username) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Ya existe un usuario con el nombre de usuario " + username + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Nombre de usuario ya en uso");

        // Devolver el objeto
        return problem;
    }
}
