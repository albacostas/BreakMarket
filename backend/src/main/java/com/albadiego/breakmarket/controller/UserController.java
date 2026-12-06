package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.dto.BetOrderDto;
import com.albadiego.breakmarket.dto.BetTicketDto;
import com.albadiego.breakmarket.dto.PublicUserDto;
import com.albadiego.breakmarket.dto.UserDto;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.service.BetOrderService;
import com.albadiego.breakmarket.service.BetTicketService;
import com.albadiego.breakmarket.service.UserService;
import com.albadiego.breakmarket.utils.enums.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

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
                    description = "Página de usuarios obtenida con éxito",
                    content = @Content(mediaType = "application/json", schema = @Schema(
                            type = "object",
                            description = "Objeto Page de Spring: los elementos van en `content`",
                            example = """
                                    {
                                      "content": [
                                        {
                                          "uuid": "123e4567-e89b-12d3-a456-426614174000",
                                          "username": "alba05",
                                          "fullName": "Alba Costas",
                                          "coins": 1000,
                                          "role": "USER"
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
    public ResponseEntity<Page<PublicUserDto>> getAllUsers(
            @Parameter(description = "Nombre completo del usuario", example = "Alba Costas", required = false)
            @RequestParam(required = false) String fullName,
            @Parameter(description = "Nombre de usuario", example = "alba_costas", required = false)
            @RequestParam(required = false) String username,
            @PageableDefault(size = 20, sort = "username") Pageable pageable
    ) {
        return ResponseEntity.ok(userService.findAllUsers(fullName, username, pageable));
    }

    @Operation(
            summary = "Obtener un usuario por su ID",
            description = "Buscar un usuario a partir de su identificador único y obtener su información pública"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Usuario encontrado con éxito",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = PublicUserDto.class))
            )
    })
    @GetMapping("/{uuid}")
    public ResponseEntity<PublicUserDto> getUserDetails(
            @Parameter(description = "UUID del usuario", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) throws UserNotFoundException {
        return ResponseEntity.ok(userService.findUserByUuid(uuid));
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
