package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.net.URI;
import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.NOT_FOUND, description = "Ticker de la apuesta no encontrado")
public class BetTicketNotFoundException extends ErrorResponseException {
    // Constructor
    public BetTicketNotFoundException(UUID ticketUUID) {
        super(
                HttpStatus.NOT_FOUND,
                asProblemDetail(ticketUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID ticketUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "No se ha encontrado el ticket " + ticketUUID + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Ticket de la apuesta no encontrado");

        // Devolver el objeto
        return problem;
    }
}
