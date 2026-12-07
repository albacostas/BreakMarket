package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.dto.EvidenceDto;
import com.albadiego.breakmarket.dto.BetOrderDto;
import com.albadiego.breakmarket.dto.BetTicketDto;
import com.albadiego.breakmarket.dto.PublicUserDto;
import com.albadiego.breakmarket.dto.UserDto;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.service.BetOrderService;
import com.albadiego.breakmarket.service.BetTicketService;
import com.albadiego.breakmarket.service.UserService;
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
import lombok.AllArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Usuarios", description = "Operaciones para consultar y gestionar los usuarios del sistema")
@AllArgsConstructor
public class UserController {
    private final UserService userService;
    private final BetTicketService betTicketService;
    private final BetOrderService betOrderService;

    @Operation(
            summary = "Obtener una lista de todos los usuarios",
            description = "Buscar todos los usuarios que cumplan con los filtros establecidos y mostrar su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Lista de usuarios obtenida con éxito",
                    content = @Content(mediaType = "application/hal+json", array = @ArraySchema(
                            schema = @Schema(implementation = UserDto.class)
                    ))
            )
    })
    @GetMapping(produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(UserDto.UserSummaryView.class)
    public ResponseEntity<PagedModel<UserDto>> getAllUsers(
            @Parameter(description = "Nombre de usuario", example = "alba_costas", required = false)
            @RequestParam(required = false) String username,

            // Parámetros para paginación
            @ParameterObject
            @PageableDefault(page = 0, size = 10) Pageable pageable
    ) {
        // Buscar la lista de usuarios aplicando los filtros establecidos
        Page<UserDto> users = userService.findAllUsers(
                username,
                pageable
        );

        // Crear el objeto PagedModel a partir de los resultados
        PagedModel<UserDto> response = PagedModel.of(
                users.getContent(),
                new PagedModel.PageMetadata(users.getSize(), users.getNumber(), users.getTotalElements(), users.getTotalPages())

        );

        // Añadir información de HATEOAS
        if(users.hasNext()) {
            response.add(linkTo(methodOn(UserController.class).getAllUsers(
                    username,
                    PageRequest.of(
                        pageable.getPageNumber() + 1,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.NEXT));
        }
        if(users.hasPrevious()) {
            response.add(linkTo(methodOn(UserController.class).getAllUsers(
                    username,
                    PageRequest.of(
                        pageable.getPageNumber() - 1,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.PREVIOUS));

        }
        if(users.getTotalPages() > 0) {
            response.add(linkTo(methodOn(UserController.class).getAllUsers(
                    username,
                    PageRequest.of(
                        0,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.FIRST));
            response.add(linkTo(methodOn(UserController.class).getAllUsers(
                    username,
                    PageRequest.of(
                        users.getTotalPages() - 1,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.LAST));

        }

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Obtener un usuario por su ID",
            description = "Buscar un usuario a partir de su identificador único y obtener su información pública"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Usuario encontrado con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = UserDto.class))
            )
    })
    @GetMapping(path = "/{uuid}", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(UserDto.UserDetailedView.class)
    public ResponseEntity<EntityModel<UserDto>> getUserDetails(
            @Parameter(description = "UUID del usuario", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) throws UserNotFoundException {
        // Buscar el usuario solicitado
        UserDto user = userService.findUserByUuid(uuid);

        // Obtener el objeto EntityModel a partir del resultado anterior
        EntityModel<UserDto> response = EntityModel.of(user);

        // Añadir información de HATEOAS

        return ResponseEntity.ok(response);
    }


    @Operation(
            summary = "Obtener los tickets de un usuario",
            description = "Listar todos los tickets comprados por un usuario. Solo el propio usuario o un administrador pueden consultarlos"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Tickets obtenidos con éxito",
                    content = @Content(mediaType = "application/json", array = @ArraySchema(
                            schema = @Schema(implementation = BetTicketDto.class)
                    ))
            ),
            @ApiResponse(responseCode = "403", description = "El usuario autenticado no puede consultar los tickets de otro usuario")
    })
    @GetMapping("/{uuid}/tickets")
    public ResponseEntity<List<BetTicketDto>> getUserTickets(
            @AuthenticationPrincipal Jwt principal,
            @Parameter(description = "UUID del usuario", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) {
        UserDto currentUser = userService.currentUser(principal);
        if (!currentUser.uuid().equals(uuid) && currentUser.role() != UserRole.ADMIN) {
            throw new AccessDeniedException("Solo puedes consultar tus propios tickets");
        }
        return ResponseEntity.ok(betTicketService.findTicketsByUser(uuid));
    }

    @Operation(
            summary = "Obtener los pedidos de un usuario",
            description = "Buscar todos los pedidos (pendientes, ejecutados o fallidos) realizados por un usuario concreto"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Pedidos obtenidos con éxito",
                    content = @Content(mediaType = "application/json", array = @ArraySchema(
                            schema = @Schema(implementation = BetOrderDto.class)
                    ))
            ),
            @ApiResponse(responseCode = "403", description = "El usuario autenticado no puede consultar los pedidos de otro usuario")
    })
    @GetMapping("/{uuid}/orders")
    public ResponseEntity<List<BetOrderDto>> getUserOrders(
            @AuthenticationPrincipal Jwt principal,
            @Parameter(description = "UUID del usuario", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) {
        UserDto currentUser = userService.currentUser(principal);
        if (!currentUser.uuid().equals(uuid) && currentUser.role() != UserRole.ADMIN) {
            throw new AccessDeniedException("Solo puedes consultar tus propios pedidos");
        }
        return ResponseEntity.ok(betOrderService.findByUser(uuid));
    }
}
