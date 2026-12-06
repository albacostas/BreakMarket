package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.FORBIDDEN, description = "El usuario no puede modificar el recurso")
public class UserIsNotResourceCreator extends ErrorResponseException {
    // Constructor
    public UserIsNotResourceCreator(UUID userUUID, UUID resourceUUID) {
        super(
                HttpStatus.FORBIDDEN,
                asProblemDetail(userUUID, resourceUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID userUUID, UUID resourceUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN,
                "El usuario " + userUUID + " no es el creador y no puede acceder al recurso " + resourceUUID + "."
        );

        // Establecer sus parámetros
        problem.setTitle("El usuario no es el creador del recurso");

        // Devolver el objeto
        return problem;
    }
}
