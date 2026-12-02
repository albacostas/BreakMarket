package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.List;

@ApiErrorStatus(value = HttpStatus.UNPROCESSABLE_CONTENT, description = "Valor de path no válido")
public class UnsupportedPatchPathException extends ErrorResponseException {
    // Constructor
    public UnsupportedPatchPathException(List<String> paths, List<String> validPaths) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                asProblemDetail(paths, validPaths),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(List<String> paths, List<String> validPaths) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "No está permitido modificar los atributos: " + paths + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Valor de path no válido");
        problem.setProperty("validPaths", validPaths);

        // Devolver el objeto
        return problem;
    }
}
