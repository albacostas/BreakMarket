package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.dto.*;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.service.BetOptionService;
import com.albadiego.breakmarket.service.BetService;
import com.albadiego.breakmarket.service.BetTicketService;
import com.albadiego.breakmarket.service.EvidenceService;
import com.albadiego.breakmarket.service.*;
import com.albadiego.breakmarket.utils.enums.BetOrderStatus;
import com.albadiego.breakmarket.utils.enums.BetOrderType;
import com.albadiego.breakmarket.utils.enums.UserRole;
import com.fasterxml.jackson.annotation.JsonView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.hateoas.*;
import org.springframework.hateoas.server.EntityLinks;
import org.springframework.hateoas.server.ExposesResourceFor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/bets")
@Tag(name = "Apuestas", description = "Operaciones para consultar y gestionar las apuestas del sistema")
@RequiredArgsConstructor
@ExposesResourceFor(BetDto.class)
public class BetController {

    private final BetService betService;
    private final BetOptionService betOptionService;
    private final BetTicketService betTicketService;
    private final EvidenceService evidenceService;
    private final UserService userService;
    private final BetOrderService betOrderService;
    private final EntityLinks entityLinks;

    @Operation(
            summary = "Obtener una lista de todas las apuestas",
            description = "Buscar todas las apuestas que cumplan con los filtros establecidos y mostrar su información resumida"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Lista de apuestas obtenida con éxito",
                    content = @Content(mediaType = "application/hal+json", array = @ArraySchema(
                            schema = @Schema(implementation = BetDto.class)
                    ))
            )
    })
    @GetMapping(produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetDto.BetDtoSummaryView.class)
    public ResponseEntity<PagedModel<EntityModel<BetDto>>> getBets(
            @Parameter(description = "UUID de la pareja involucrada en la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = false)
            @RequestParam(required = false) UUID coupleId,
            @Parameter(description = "UUID de una de las personas involucradas en la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = false)
            @RequestParam(required = false) List<UUID> personId,
            @Parameter(description = "UUID del usuario creador de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = false)
            @RequestParam(required = false) UUID authorId,
            @Parameter(description = "Título de la apuesta", example = "¿Romperán este año?", required = false)
            @RequestParam(required = false) String description,
            @Parameter(description = "Tipo de la apuesta", schema = @Schema(allowableValues = {"DATE", "PERSON", "YES_NO"}), example = "YES_NO", required = false)
            @RequestParam(required = false) String type,
            @Parameter(description = "Estado de la apuesta", schema = @Schema(allowableValues = {"ACTIVE", "CLOSED"}), example = "ACTIVE", required = false)
            @RequestParam(required = false) String state,
            @Parameter(description = "Inicio del rango de búsqueda por fecha", example = "2026-11-11", required = false)
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startRange,
            @Parameter(description = "Final del rango de búsqueda por fecha", example = "2026-11-11", required = false)
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endRange,

            // Parámetros para paginación
            @ParameterObject
            @PageableDefault(page = 0, size = 10) Pageable pageable
    ) {
        // Obtener la lista de apuestas
        Page<BetDto> bets = betService.filterBets(
                coupleId,
                personId,
                authorId,
                description,
                type,
                state,
                startRange,
                endRange,
                pageable
        );

        // Crear el PagedModel para devolver información con HAL Forms
        PagedModel<EntityModel<BetDto>> response = PagedModel.of(
                bets.getContent().stream().map(bet -> EntityModel.of(bet,
                        linkTo(methodOn(BetController.class).getBetById(bet.uuid())).withSelfRel()))
                        .toList(),
                new PagedModel.PageMetadata(bets.getSize(), bets.getNumber(), bets.getTotalElements(), bets.getTotalPages())
        );

        // Añadir la información HATEOAS
        response.add(linkTo(methodOn(BetController.class).getBets(coupleId, personId, authorId, description,
                type, state, startRange, endRange, pageable)).withSelfRel());
        response.add(linkTo(methodOn(BetController.class).createBet(null, null)).withRel("create"));
        if(bets.hasNext()) {
            response.add(linkTo(methodOn(BetController.class).getBets(coupleId, personId, authorId, description, type, state, startRange, endRange,
                    PageRequest.of(
                        pageable.getPageNumber() + 1,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.NEXT));
        }
        if(bets.hasPrevious()) {
            response.add(linkTo(methodOn(BetController.class).getBets(coupleId, personId, authorId, description, type, state, startRange, endRange,
                    PageRequest.of(
                        pageable.getPageNumber() - 1,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.PREVIOUS));

        }
        if(bets.getTotalPages() > 0) {
            response.add(linkTo(methodOn(BetController.class).getBets(coupleId, personId, authorId, description, type, state, startRange, endRange,
                    PageRequest.of(
                        0,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.FIRST));
            response.add(linkTo(methodOn(BetController.class).getBets(coupleId, personId, authorId, description, type, state, startRange, endRange,
                    PageRequest.of(
                        bets.getTotalPages() - 1,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.LAST));

        }

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Obtener una apuesta por su ID",
            description = "Buscar una apuesta a partir de su identificador único y obtener toda su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Apuesta encontrada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = BetDto.class))
            )
    })
    @GetMapping(path = "/{uuid}", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetDto.BetDtoCompleteView.class)
    public ResponseEntity<EntityModel<BetDto>> getBetById(
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) throws BetNotFoundException {
        // Obtener la respuesta del service
        BetDto resultado = betService.findById(uuid);

        // Crear el EntityModel
        EntityModel<BetDto> response = EntityModel.of(resultado);

        // Añadir información de HATEOAS
        response.add(entityLinks.linkToItemResource(BetDto.class, uuid).withSelfRel());
        response.add(entityLinks.linkToCollectionResource(BetDto.class).withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(BetController.class).getBetOptions(uuid)).withRel("options"));
        response.add(linkTo(methodOn(BetController.class).getBetEvidence(uuid, null, null, null, null, 0, 10,
                List.of())).withRel("evidence"));
        response.add(linkTo(methodOn(BetController.class).getBetTickets(uuid, null, null, null, 0, 10,
                List.of())).withRel("tickets"));
        response.add(linkTo(methodOn(BetController.class).getBetOrders(uuid, null, null, null, null, null,
                0, 10, List.of())).withRel("orders"));

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Crear una nueva apuesta",
            description = "Definir las características de una nueva apuesta y publicarla en el sistema"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Apuesta creada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = BetDto.class))
            )
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetDto.BetDtoCompleteView.class)
    public ResponseEntity<EntityModel<BetDto>> createBet(
            @AuthenticationPrincipal Jwt principal,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos para la creación de la apuesta", required = true)
            @Valid @RequestBody CreateBetDto createBetDto
    ) throws UserNotFoundException, CoupleNotFoundException, BetTypeNotSupportedException, InvalidBetOptionDateException, BetOptionsNotSpecifiedException {
        // Obtener los resultados
        UUID creatorUuid = userService.currentUser(principal).uuid();
        BetDto created = betService.createBet(createBetDto, creatorUuid);

        // Crear el EntityModel
        EntityModel<BetDto> response = EntityModel.of(created);

        // Añadir la información HATEOAS
        response.add(entityLinks.linkToItemResource(BetDto.class, created.uuid()).withSelfRel());
        response.add(entityLinks.linkToCollectionResource(BetDto.class).withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(BetController.class).getBetOptions(created.uuid())).withRel("options"));
        response.add(linkTo(methodOn(BetController.class).createBetTicket(null, created.uuid(), null))
                .withRel("create-ticket"));
        response.add(linkTo(methodOn(BetController.class).submitBetEvidence(null, created.uuid(), null))
                .withRel("submit-evidence"));
        return ResponseEntity.created(location(created.uuid())).body(response);
    }

    @Operation(
            summary = "Modificar una apuesta",
            description = "Cambiar el estado de una apuesta identificada por su UUID"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Apuesta modificada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = BetDto.class))
            )
    })
    @PatchMapping(path = "/{uuid}", consumes = "application/json-patch+json", produces =  MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetDto.BetDtoCompleteView.class)
    public ResponseEntity<EntityModel<BetDto>> updateBet(
            @AuthenticationPrincipal Jwt principal,
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Lista de instrucciones JSON Patch", required = true, content = @Content(
                    mediaType = "application/json-patch+json",
                    array = @ArraySchema(
                            schema = @Schema(
                                    type = "object",
                                    example = """
                                        {
                                            "op": "replace",
                                            "path": "/state",
                                            "value": "CLOSED"
                                        }
                                        """
                            )
            )))
            @RequestBody List<Map<String, Object>> changes
    ) throws BetNotFoundException, UnsupportedPatchPathException, InvalidEnumStateException, BetClosedException, UserIsNotResourceCreator {
        // Aplicar los cambios a la apuesta
        UUID creatorUuid = userService.currentUser(principal).uuid();
        BetDto bet = betService.updateBet(creatorUuid, uuid, changes);

        // Crear el EntityModel
        EntityModel<BetDto> response = EntityModel.of(bet);

        // Añadir información de HATEOAS
        response.add(entityLinks.linkToItemResource(BetDto.class, uuid).withSelfRel());
        response.add(linkTo(methodOn(BetController.class).getBetOptions(uuid)).withRel("options"));
        if (bet.state() == com.albadiego.breakmarket.utils.enums.BetState.ACTIVE && bet.endDate() != null && bet.endDate().isAfter(java.time.Instant.now())) {
            response.add(linkTo(methodOn(BetController.class).createBetTicket(null, uuid, null))
                    .withRel("create-ticket"));
        }
        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Obtener las opciones de una apuesta",
            description = "Buscar todas las opciones establecidas para una apuesta identificada por su UUID"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Opciones encontradas con éxito",
                    content = @Content(mediaType = "application/hal+json", array = @ArraySchema(
                            schema = @Schema(implementation = BetOptionDto.class)
                    ))
            )
    })
    @GetMapping(path = "/{betUuid}/options", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetOptionDto.BetOptionSummaryView.class)
    public ResponseEntity<CollectionModel<EntityModel<BetOptionDto>>> getBetOptions(
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID betUuid
    ) throws BetNotFoundException {
        // Obtener las opciones
        List<BetOptionDto> options = betService.findOptionsByBet(betUuid);

        // Crear el CollectionModel
        CollectionModel<EntityModel<BetOptionDto>> response = CollectionModel.of(options.stream()
                .map(option -> EntityModel.of(option,
                        linkTo(methodOn(BetController.class).getBetOption(betUuid, option.uuid())).withSelfRel()))
                .toList());

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(BetController.class).getBetOptions(betUuid)).withSelfRel());
        response.add(entityLinks.linkToItemResource(BetDto.class, betUuid).withRel("parent"));

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Obtener las pruebas asociadas a una apuesta",
            description = "Buscar todas las pruebas asociadas a una apuesta identificada por su UUID, aplicando los filtros correspondientes"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Pruebas encontradas con éxito",
                    content = @Content(mediaType = "application/hal+json", array = @ArraySchema(
                            schema = @Schema(implementation = EvidenceDto.class)
                    ))
            )
    })
    @GetMapping(path = "/{betUuid}/evidence", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(EvidenceDto.EvidenceSummaryView.class)
    public ResponseEntity<PagedModel<EntityModel<EvidenceDto>>> getBetEvidence(
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID betUuid,
            @Parameter(description = "Estado de la prueba", schema = @Schema(allowableValues = {"PENDING", "VALIDATED", "NOT_ACCEPTED"}), example = "PENDING", required = false)
            @RequestParam(required = false) String state,
            @Parameter(description = "Opción a la que hacen referencia", example = "123e4567-e89b-12d3-a456-426614174000", required = false)
            @RequestParam(required = false) UUID optionUuid,
            @Parameter(description = "Inicio del rango de búsqueda por fecha", example = "2026-11-11", required = false)
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateStart,
            @Parameter(description = "Final del rango de búsqueda por fecha", example = "2026-11-11", required = false)
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateEnd,


            // Parámetros para paginación
            @Parameter(description = "Número de página", example = "1", required = false)
            @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = "Tamaño de cada página", example = "10", required = false)
            @RequestParam(required = false, defaultValue = "10") int size,
            @Parameter(description = "Filtro de ordenación", example = "startDate", required = false)
            @RequestParam(required = false, defaultValue = "") List<String> sort

    ) throws BetNotFoundException {
        // Obtener los resultados de la búsqueda
        Page<EvidenceDto> evidence = evidenceService.filterByBet(
                betUuid,
                state,
                optionUuid,
                dateStart,
                dateEnd,
                PageRequest.of(
                        page,
                        size,
                        Sort.by(sort.stream().map(key -> key.startsWith("-") ? Sort.Order.desc(key.substring(1)) : Sort.Order.asc(key)).toList())
                )
        );

        // Crear el PagedModel a partir de los resultados
        PagedModel<EntityModel<EvidenceDto>> response = PagedModel.of(
                evidence.getContent().stream().map(item -> EntityModel.of(item,
                        linkTo(methodOn(EvidenceController.class).getEvidence(item.uuid())).withSelfRel()))
                        .toList(),
                new PagedModel.PageMetadata(evidence.getSize(), evidence.getNumber(), evidence.getTotalElements(), evidence.getTotalPages())

        );

        // Añadir la información de HATEOAS
        response.add(linkTo(methodOn(BetController.class).getBetEvidence(betUuid, state, optionUuid, dateStart, dateEnd, page, size, sort)).withSelfRel());
        response.add(linkTo(methodOn(BetController.class).getBetById(betUuid)).withRel("parent"));
        response.add(linkTo(methodOn(BetController.class).submitBetEvidence(null, betUuid, null))
                .withRel("create"));
        if(evidence.hasNext()) {
            response.add(linkTo(methodOn(BetController.class).getBetEvidence(betUuid, state, optionUuid, dateStart, dateEnd, page + 1, size, sort)).withRel(IanaLinkRelations.NEXT));
        }
        if(evidence.hasPrevious()) {
            response.add(linkTo(methodOn(BetController.class).getBetEvidence(betUuid, state, optionUuid, dateStart, dateEnd,page - 1, size, sort)).withRel(IanaLinkRelations.PREVIOUS));

        }
        if(evidence.getTotalPages() > 0) {
            response.add(linkTo(methodOn(BetController.class).getBetEvidence(betUuid, state, optionUuid, dateStart, dateEnd,0, size, sort)).withRel(IanaLinkRelations.FIRST));
            response.add(linkTo(methodOn(BetController.class).getBetEvidence(betUuid, state, optionUuid, dateStart, dateEnd,evidence.getTotalPages() - 1, size, sort)).withRel(IanaLinkRelations.LAST));
        }

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Aportar una nueva prueba para resolver una apuesta",
            description = "Añadir una nueva prueba para la apuesta especificada mediante su UUID único"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Pruebas creada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = EvidenceDto.class))
            )
    })
    @PostMapping(path = "/{betUuid}/evidence", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(EvidenceDto.EvidenceCompleteView.class)
    public ResponseEntity<EntityModel<EvidenceDto>> submitBetEvidence(
            @AuthenticationPrincipal Jwt principal,
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID betUuid,
            @Valid @RequestBody CreateEvidenceDto createEvidenceDto
    ) throws BetNotFoundException, BetOptionNotFoundException, BetClosedException {
        // Crear la nueva prueba
        UUID authorUuid = userService.currentUser(principal).uuid();
        EvidenceDto created = evidenceService.submit(betUuid, createEvidenceDto, authorUuid);

        // Crear el EntityModel a partir de la prueba creada
        EntityModel<EvidenceDto> response = EntityModel.of(created);

        // Añadir la información de HATEOAS
        response.add(linkTo(methodOn(EvidenceController.class).getEvidence(created.uuid())).withSelfRel());
        response.add(linkTo(methodOn(BetController.class).getBetById(betUuid)).withRel("parent"));
        response.add(linkTo(methodOn(BetController.class).getBetEvidence(betUuid, null, null, null, null, 0, 10, List.of())).withRel(IanaLinkRelations.COLLECTION));

        return ResponseEntity.created(linkTo(methodOn(EvidenceController.class)
                        .getEvidence(created.uuid())).toUri())
                .body(response);
    }

    @Operation(
            summary = "Ver los detalles de una opción de la apuesta",
            description = "Consultar la información detallada de una opción de la apuesta especificada"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalles de la opción obtenidos",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = BetOptionDto.class))
            )
    })
    @GetMapping(path = "/{betUuid}/options/{optionUuid}", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetOptionDto.BetOptionCompleteView.class)
    public ResponseEntity<EntityModel<BetOptionDto>> getBetOption(
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID betUuid,
            @Parameter(description = "UUID de la opción", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID optionUuid
    ) throws BetNotFoundException, BetOptionNotFoundException {
        // Obtener los detalles de la opción
        BetOptionDto option = betOptionService.findById(betUuid, optionUuid);

        // Crear el objeto EntityModel a partir de los resultados
        EntityModel<BetOptionDto> response = EntityModel.of(option);

        // Añadir la información de HATEOAS
        response.add(linkTo(methodOn(BetController.class).getBetOption(betUuid, optionUuid)).withSelfRel());
        response.add(linkTo(methodOn(BetController.class).getBetOptions(betUuid)).withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(BetController.class).getBetById(betUuid)).withRel("parent"));

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Buscar una lista de todas las apuestas realizadas para una apuesta",
            description = "Obtener una lista conteniendo todas las apuestas sobre alguna opción de una apuesta concreta"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Lista obtenida con éxito",
                    content = @Content(mediaType = "application/hal+json", array = @ArraySchema(
                            schema = @Schema(implementation = BetTicketDto.class)
                    ))
            )
    })
    @GetMapping(path = "/{betUuid}/tickets", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetTicketDto.BetTicketSummaryView.class)
    public ResponseEntity<PagedModel<EntityModel<BetTicketDto>>> getBetTickets(
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID betUuid,
            @Parameter(description = "UUID de la opción que se busca", example = "123e4567-e89b-12d3-a456-426614174000", required = false)
            @RequestParam(required = false) UUID option,
            @Parameter(description = "Fecha de inicio del rango de compra de la posición", example = "2026-11-11", required = false)
            @RequestParam(required = false) LocalDate dateStart,
            @Parameter(description = "Fecha de fin del rango de compra de la posición", example = "2026-11-11", required = false)
            @RequestParam(required = false) LocalDate dateEnd,

            // Parámetros para paginación
            @Parameter(description = "Número de página", example = "1", required = false)
            @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = "Tamaño de cada página", example = "10", required = false)
            @RequestParam(required = false, defaultValue = "10") int size,
            @Parameter(description = "Filtro de ordenación", example = "startDate", required = false)
            @RequestParam(required = false, defaultValue = "") List<String> sort
    ) {
        // Obtener los resultados paginados del service
        Page<BetTicketDto> tickets = betTicketService.findByBet(
                betUuid,
                option,
                dateStart,
                dateEnd,
                PageRequest.of(
                        page,
                        size,
                        Sort.by(sort.stream().map(key -> key.startsWith("-") ? Sort.Order.desc(key.substring(1)) : Sort.Order.asc(key)).toList())
                )
        );

        // Crear el PagedModel a partir de los resultados obtenidos
        PagedModel<EntityModel<BetTicketDto>> response = PagedModel.of(
                tickets.getContent().stream().map(ticket -> EntityModel.of(ticket,
                        linkTo(methodOn(BetController.class).getBetTicket(betUuid, ticket.uuid())).withSelfRel()))
                        .toList(),
                new PagedModel.PageMetadata(tickets.getSize(), tickets.getNumber(), tickets.getTotalElements(), tickets.getTotalPages())
        );

        // Añadir la información de HATEOAS
        response.add(linkTo(methodOn(BetController.class).getBetTickets(betUuid, option, dateStart, dateEnd, page, size, sort)).withSelfRel());
        response.add(linkTo(methodOn(BetController.class).getBetById(betUuid)).withRel("parent"));
        response.add(linkTo(methodOn(BetController.class).createBetTicket(null, betUuid, null))
                .withRel("create"));
        if(tickets.hasNext()) {
            response.add(linkTo(methodOn(BetController.class).getBetTickets(betUuid, option, dateStart, dateEnd, page + 1, size, sort)).withRel(IanaLinkRelations.NEXT));
        }
        if(tickets.hasPrevious()) {
            response.add(linkTo(methodOn(BetController.class).getBetTickets(betUuid, option, dateStart, dateEnd, page - 1, size, sort)).withRel(IanaLinkRelations.PREVIOUS));

        }
        if(tickets.getTotalPages() > 0) {
            response.add(linkTo(methodOn(BetController.class).getBetTickets(betUuid, option, dateStart, dateEnd, 0, size, sort)).withRel(IanaLinkRelations.FIRST));
            response.add(linkTo(methodOn(BetController.class).getBetTickets(betUuid, option, dateStart, dateEnd, tickets.getTotalPages() - 1, size, sort)).withRel(IanaLinkRelations.LAST));
        }

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Ver los detalles de un ticket",
            description = "Consultar la información detallada de un ticket de una apuesta realizada"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalles del ticket obtenidos",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = BetOptionDto.class))
            )
    })
    @GetMapping(path = "/{betUuid}/tickets/{ticketUuid}", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetTicketDto.BetTicketCompleteView.class)
    public ResponseEntity<EntityModel<BetTicketDto>> getBetTicket(
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID betUuid,
            @Parameter(description = "UUID del ticket", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID ticketUuid
    ) throws BetNotFoundException, BetTicketNotFoundException {
        // Obtener los detalles de la opción
        BetTicketDto ticket = betTicketService.findById(betUuid, ticketUuid);

        // Crear el objeto EntityModel a partir de los resultados
        EntityModel<BetTicketDto> response = EntityModel.of(ticket);

        // Añadir la información de HATEOAS
        response.add(linkTo(methodOn(BetController.class).getBetTicket(betUuid, ticketUuid)).withSelfRel());
        response.add(linkTo(methodOn(BetController.class).getBetTickets(betUuid, null, null, null, 0, 10, List.of())).withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(BetController.class).getBetById(betUuid)).withRel("parent"));

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Comprar una nueva posición sobre una opción de una apuesta concreta",
            description = "Crear un nuevo ticket mediante la compra de una opción para una apuesta concreta"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Apuesta realizada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = BetTicketDto.class))
            )
    })
    @PostMapping(path = "/{betUuid}/tickets", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetTicketDto.BetTicketCompleteView.class)
    public ResponseEntity<EntityModel<BetTicketDto>> createBetTicket(
            @AuthenticationPrincipal Jwt principal,
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID betUuid,
            @Valid @RequestBody CreateBetTicketDto createBetTicketDto) throws BetNotFoundException, BetOptionNotFoundException, BetClosedException, NotEnoughCoinsException {
        // Crear el nuevo ticket de apuesta
        UUID userUuid = userService.currentUser(principal).uuid();
        BetTicketDto ticket = betTicketService.create(betUuid, createBetTicketDto, userUuid);

        // Obtener el EntityModel para el ticket creado
        EntityModel<BetTicketDto> response = EntityModel.of(ticket);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(BetController.class).getBetTicket(betUuid, ticket.uuid())).withSelfRel());
        response.add(linkTo(methodOn(BetController.class).getBetById(betUuid)).withRel("parent"));
        response.add(linkTo(methodOn(BetController.class).getBetTickets(betUuid, null, null, null, 0, 10, List.of())).withRel(IanaLinkRelations.COLLECTION));

        return ResponseEntity.created(location(ticket.uuid()))
                .body(response);
    }

    @Operation(
            summary = "Buscar una lista de todos los pedidos realizados para una apuesta",
            description = "Obtener una lista conteniendo todos los pedidos sobre alguna opción de una apuesta concreta"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Lista obtenida con éxito",
                    content = @Content(mediaType = "application/hal+json", array = @ArraySchema(
                            schema = @Schema(implementation = BetOrderDto.BetOrderSummaryView.class)
                    ))
            )
    })
    @GetMapping(path = "/{betUuid}/orders", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetOrderDto.BetOrderSummaryView.class)
    public ResponseEntity<PagedModel<EntityModel<BetOrderDto>>> getBetOrders(
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID betUuid,
            @Parameter(description = "UUID de la opción que se busca", example = "123e4567-e89b-12d3-a456-426614174000", required = false)
            @RequestParam(required = false) UUID option,
            @Parameter(description = "Tipo del pedido de compra", example = "BUY_LOWER", required = false)
            @RequestParam(required = false) BetOrderType orderType,
            @Parameter(description = "Estado del pedido de compra", example = "COMPLETED", required = false)
            @RequestParam(required = false) BetOrderStatus orderStatus,
            @Parameter(description = "Fecha de inicio del rango de creación del pedido", example = "2026-11-11", required = false)
            @RequestParam(required = false) LocalDate dateStart,
            @Parameter(description = "Fecha de fin del rango de creación del pedido", example = "2026-11-11", required = false)
            @RequestParam(required = false) LocalDate dateEnd,

            // Parámetros para paginación
            @Parameter(description = "Número de página", example = "1", required = false)
            @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = "Tamaño de cada página", example = "10", required = false)
            @RequestParam(required = false, defaultValue = "10") int size,
            @Parameter(description = "Filtro de ordenación", example = "startDate", required = false)
            @RequestParam(required = false, defaultValue = "") List<String> sort
    ) {
        // Obtener la lista de resultados del service
        Page<BetOrderDto> orders = betOrderService.findByBet(
                betUuid,
                option,
                orderType,
                orderStatus,
                dateStart,
                dateEnd,
                PageRequest.of(
                        page,
                        size,
                        Sort.by(sort.stream().map(key -> key.startsWith("-") ? Sort.Order.desc(key.substring(1)) : Sort.Order.asc(key)).toList())
                )
        );

        // Crear el PagedModel a partir de los resultados
        PagedModel<EntityModel<BetOrderDto>> response = PagedModel.of(
                orders.getContent().stream().map(order -> EntityModel.of(order,
                        linkTo(methodOn(BetController.class).getBetOrders(betUuid, order.orderUUID()))
                                .withSelfRel()))
                        .toList(),
                new PagedModel.PageMetadata(orders.getSize(), orders.getNumber(), orders.getTotalElements(), orders.getTotalPages())
        );

        // Añadir información de HATEOAS y paginación
        response.add(linkTo(methodOn(BetController.class).getBetOrders(betUuid, option, orderType, orderStatus, dateStart, dateEnd, page, size, sort)).withSelfRel());
        response.add(linkTo(methodOn(BetController.class).getBetById(betUuid)).withRel("parent"));
        response.add(linkTo(methodOn(BetController.class).createBetOrder(null, betUuid, null)).withRel("create"));
        if(orders.hasNext()) {
            response.add(linkTo(methodOn(BetController.class).getBetOrders(betUuid, option, orderType, orderStatus, dateStart, dateEnd,page + 1, size, sort)).withRel(IanaLinkRelations.NEXT));
        }
        if(orders.hasPrevious()) {
            response.add(linkTo(methodOn(BetController.class).getBetOrders(betUuid, option, orderType, orderStatus, dateStart, dateEnd, page - 1, size, sort)).withRel(IanaLinkRelations.PREVIOUS));

        }
        if(orders.getTotalPages() > 0) {
            response.add(linkTo(methodOn(BetController.class).getBetOrders(betUuid, option, orderType, orderStatus, dateStart, dateEnd, 0, size, sort)).withRel(IanaLinkRelations.FIRST));
            response.add(linkTo(methodOn(BetController.class).getBetOrders(betUuid, option, orderType, orderStatus, dateStart, dateEnd, orders.getTotalPages() - 1, size, sort)).withRel(IanaLinkRelations.LAST));

        }

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Ver los detalles de un pedido",
            description = "Obtener los detalles del pedidos especificado"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Pedido obtenido con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(oneOf = { BetOrderDto.BetOrderSummaryView.class, BetOrderDto.BetOrderCompletedView.class, BetOrderDto.BetOrderFailedView.class }))
            )
    })
    @GetMapping(path = "/{betUuid}/orders/{orderUUID}", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetOrderDto.BetOrderCompleteView.class)
    public ResponseEntity<EntityModel<BetOrderDto>> getBetOrders(
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID betUuid,
            @Parameter(description = "UUID del pedido", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID orderUUID
    ) throws BetNotFoundException, BetOrderNotFoundException {
        // Buscar el pedido en la base de datos
        BetOrderDto order = betOrderService.findById(betUuid, orderUUID);

        // Crear el objeto EntityModel a partir del pedido
        EntityModel<BetOrderDto> response = EntityModel.of(order);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(BetController.class).getBetOrders(betUuid, orderUUID)).withSelfRel());
        response.add(linkTo(methodOn(BetController.class).getBetOrders(betUuid, null, null, null, null, null, 0, 10, List.of())).withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(BetController.class).getBetById(betUuid)).withRel("parent"));
        if (order.status() == BetOrderStatus.PENDING) {
            response.add(linkTo(methodOn(BetController.class).deleteBetOrder(betUuid, orderUUID)).withRel("delete"));
        }
        if (order.ticket() != null) {
            response.add(linkTo(methodOn(BetController.class).getBetTicket(betUuid, order.ticket()))
                    .withRel("ticket"));
        }

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Crear un pedido para obtener una posición sobre una opción de una apuesta concreta",
            description = "Crear un nuevo pedido para la compra de una opción para una apuesta concreta, bajo las condiciones especificadas"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Pedido realizado con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = BetOrderDto.class))
            )
    })
    @PostMapping(path = "/{betUuid}/orders", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(BetOrderDto.BetOrderCompleteView.class)
    public ResponseEntity<EntityModel<BetOrderDto>> createBetOrder(
            @AuthenticationPrincipal Jwt principal,
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID betUuid,
            @Valid @RequestBody CreateBetOrderDto createBetOrderDto
    ) throws BetNotFoundException, BetOptionNotFoundException, BetClosedException {
        // Crear el nuevo pedido
        UUID userUuid = userService.currentUser(principal).uuid();
        BetOrderDto order = betOrderService.create(betUuid, userUuid, createBetOrderDto);

        // Crear el objeto EntityModel a partir del pedido creado
        EntityModel<BetOrderDto> response = EntityModel.of(order);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(BetController.class).getBetOrders(betUuid, order.orderUUID()))
                .withSelfRel());
        response.add(linkTo(methodOn(BetController.class).getBetById(betUuid)).withRel("parent"));
        if (order.ticket() != null) {
            response.add(linkTo(methodOn(BetController.class).getBetTicket(betUuid, order.ticket()))
                    .withRel("ticket"));
        }

        return ResponseEntity.created(location(order.orderUUID()))
                .body(response);
    }

    @Operation(
            summary = "Eliminar un pedido que aún no ha sido ejecutado",
            description = "Eliminar un pedido la compra de una opción para una apuesta concreta"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "204",
                    description = "Pedido eliminado con éxito"
            )
    })
    @DeleteMapping("/{betUuid}/orders/{orderUUID}")
    public ResponseEntity<Void> deleteBetOrder(
            @Parameter(description = "UUID de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID betUuid,
            @Parameter(description = "UUID del pedido", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID orderUUID ) throws BetNotFoundException, BetOrderNotFoundException, BetOrderAlreadyExecutedException {
        betOrderService.delete(betUuid, orderUUID);
        return ResponseEntity.noContent().build();
    }

    private static URI location(UUID uuid) {
        return ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{uuid}")
                .buildAndExpand(uuid)
                .toUri();
    }
}