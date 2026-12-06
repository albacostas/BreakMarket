package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.dto.BetDto;
import com.albadiego.breakmarket.dto.BetOrderDto;
import com.albadiego.breakmarket.dto.EvidenceDto;
import com.albadiego.breakmarket.exceptions.BetOptionNotFoundException;
import com.albadiego.breakmarket.exceptions.BetOrderNotFoundException;
import com.albadiego.breakmarket.exceptions.EvidenceAlreadyReviewedException;
import com.albadiego.breakmarket.exceptions.EvidenceNotFoundException;
import com.albadiego.breakmarket.service.EvidenceService;
import com.albadiego.breakmarket.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.LocalDate;
import java.util.Date;
import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/evidence")
@Tag(name = "Pruebas", description = "Operaciones para consultar y gestionar las pruebas sober las apuestas del sistema")
@RequiredArgsConstructor
public class EvidenceController {

    private final EvidenceService evidenceService;
    private final UserService userService;

    @Operation(
            summary = "Obtener una lista de todas las pruebas",
            description = "Buscar todas las pruebas que cumplan con los filtros establecidos y mostrar su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Página de pruebas obtenida con éxito",
                    content = @Content(mediaType = "application/json", schema = @Schema(
                            type = "object",
                            description = "Objeto Page de Spring: los elementos van en `content`",
                            example = """
                                    {
                                      "content": [
                                        {
                                          "uuid": "123e4567-e89b-12d3-a456-426614174000",
                                          "betUuid": "123e4567-e89b-12d3-a456-426614174000",
                                          "authorUuid": "123e4567-e89b-12d3-a456-426614174000",
                                          "comment": "Me encontré con él en un bar con otra chica",
                                          "submittedDate": "2026-11-11T10:00:00Z",
                                          "state": "PENDING",
                                          "reviewerUuid": null,
                                          "reviewedDate": null
                                        }
                                      ],
                                      "totalElements": 1,
                                      "totalPages": 1,
                                      "size": 20,
                                      "number": 0,
                                      "numberOfElements": 1,
                                      "first": true,
                                      "last": true,
                                      "empty": false
                                    }
                                    """
                    ))
            )
    })
    @GetMapping
    public ResponseEntity<Page<EvidenceDto>> getAllEvidences(
            @Parameter(description = "Estado de la prueba", schema = @Schema(allowableValues = {"PENDING", "VALIDATED", "NOT_ACCEPTED"}), example = "PENDING", required = false)
            @RequestParam(required = false) String state,
            @Parameter(description = "UUID de la apuesta asociada a las pruebas", example = "123e4567-e89b-12d3-a456-426614174000", required = false)
            @RequestParam(required = false) UUID betID,
            @Parameter(description = "Fecha de envío de la prueba", example = "2026-11-11", required = false)
            @RequestParam(required = false) LocalDate submittedDate,
            @PageableDefault(size = 20, sort = "submittedDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok().headers(jsonHeaders())
                .body(evidenceService.findAll(state, betID, submittedDate, pageable));
    }

    @Operation(
            summary = "Obtener una prueba por su ID",
            description = "Buscar una prueba a partir de su identificador único y obtener toda su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Prueba encontrada con éxito",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = EvidenceDto.class))
            )
    })
    @GetMapping("/{uuid}")
    public ResponseEntity<EvidenceDto> getEvidence(
            @Parameter(description = "UUID de la prueba", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) {
        return ResponseEntity.ok().headers(jsonHeaders()).body(evidenceService.findById(uuid));
    }

    @Operation(
            summary = "Actualizar el estado de una prueba",
            description = "Modifica el estado de una prueba aún no revisada"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "202",
                    description = "Prueba actualizada con éxito",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = EvidenceDto.class))
            )
    })
    @PatchMapping("/{uuid}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EvidenceDto> reviewEvidence(
            @AuthenticationPrincipal Jwt principal,
            @PathVariable UUID uuid,
            @RequestParam String state
    ) {
        UUID reviewerUuid = userService.currentUser(principal).uuid();
        return ResponseEntity.ok().headers(jsonHeaders()).body(evidenceService.review(uuid, reviewerUuid, state));
    }

    @Operation(
            summary = "Eliminar una prueba",
            description = "Eliminar una prueba enviada para una apuesta concreta que aún no ha sido revisada"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "204",
                    description = "Prueba eliminada con éxito"
            )
    })
    @DeleteMapping("/{uuid}")
    public ResponseEntity<Void> deleteEvidence(
            @Parameter(description = "UUID de la prueba", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid) throws EvidenceNotFoundException, EvidenceAlreadyReviewedException {
        evidenceService.delete(uuid);
        return ResponseEntity.noContent()
                .headers(jsonHeaders()).build();
    }

    private static HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private static URI location(UUID uuid) {
        return ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{uuid}")
                .buildAndExpand(uuid)
                .toUri();
    }
}
