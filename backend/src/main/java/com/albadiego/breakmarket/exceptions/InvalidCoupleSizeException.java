package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.List;
import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.UNPROCESSABLE_CONTENT, description = "Número de miembros de la pareja inválido")
public class InvalidCoupleSizeException extends ErrorResponseException {
    // Constructor
    public InvalidCoupleSizeException(List<UUID> members) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                asProblemDetail(members),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(List<UUID> members) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "Se esperaban 2 pero se han especificado " + members.size() + " miembros diferentes de la pareja."
        );

        // Establecer sus parámetros
        problem.setTitle("Tamaño de pareja inválido");

        // Devolver el objeto
        return problem;
    }
}
