package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.dto.*;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.service.EvidenceService;
import com.albadiego.breakmarket.service.ImageService;
import com.albadiego.breakmarket.service.UserService;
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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.LocalDate;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/evidence")
@Tag(name = "Pruebas", description = "Operaciones para consultar y gestionar las pruebas sober las apuestas del sistema")
@RequiredArgsConstructor
public class EvidenceController {

    private final EvidenceService evidenceService;
    private final UserService userService;
    private final ImageService imageService;

    @Operation(
            summary = "Obtener una lista de todas las pruebas",
            description = "Buscar todas las pruebas que cumplan con los filtros establecidos y mostrar su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Lista de pruebas obtenida con éxito",
                    content = @Content(mediaType = "application/hal+json", array = @ArraySchema(
                            schema = @Schema(implementation = EvidenceDto.class)
                    ))
            )
    })
    @GetMapping(produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(EvidenceDto.EvidenceSummaryView.class)
    public ResponseEntity<PagedModel<EntityModel<EvidenceDto>>> getAllEvidences(
            @Parameter(description = "Estado de la prueba", schema = @Schema(allowableValues = {"PENDING", "VALIDATED", "NOT_ACCEPTED"}), example = "PENDING", required = false)
            @RequestParam(required = false) String state,
            @Parameter(description = "UUID de la apuesta asociada a las pruebas", example = "123e4567-e89b-12d3-a456-426614174000", required = false)
            @RequestParam(required = false) UUID betID,
            @Parameter(description = "UUID del autor de la prueba", example = "123e4567-e89b-12d3-a456-426614174000", required = false)
            @RequestParam(required = false) UUID authorID,
            @Parameter(description = "Descripción de la prueba", example = "Los vi juntos", required = false)
            @RequestParam(required = false) String description,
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
        // Obtener los resultados de la consulta aplicando los filtros
        Page<EvidenceDto> evidence = evidenceService.findAll(
                state,
                betID,
                authorID,
                description,
                startRange,
                endRange,
                pageable
        );

        // Obtener el objeto PagedModel a partir de los resultados anteriores
        PagedModel<EntityModel<EvidenceDto>> response = PagedModel.of(
                evidence.getContent().stream().map(item -> EntityModel.of(item,
                        linkTo(methodOn(EvidenceController.class).getEvidence(item.uuid())).withSelfRel()))
                        .toList(),
                new PagedModel.PageMetadata(evidence.getSize(), evidence.getNumber(), evidence.getTotalElements(), evidence.getTotalPages())
        );

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(EvidenceController.class).getAllEvidences(state, betID, authorID, description, startRange, endRange, pageable)).withSelfRel());
        response.add(linkTo(methodOn(EvidenceController.class).getAllEvidences(null, null, null, null, null, null, PageRequest.of(0, 10))).withRel(IanaLinkRelations.COLLECTION));
        if(evidence.hasNext()) {
            response.add(linkTo(methodOn(EvidenceController.class).getAllEvidences(state, betID, authorID, description, startRange, endRange,
                    PageRequest.of(
                        pageable.getPageNumber() + 1,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.NEXT));
        }
        if(evidence.hasPrevious()) {
            response.add(linkTo(methodOn(EvidenceController.class).getAllEvidences(state, betID, authorID, description, startRange, endRange,
                    PageRequest.of(
                        pageable.getPageNumber() - 1,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.PREVIOUS));

        }
        if(evidence.getTotalPages() > 0) {
            response.add(linkTo(methodOn(EvidenceController.class).getAllEvidences(state, betID, authorID, description, startRange, endRange,
                    PageRequest.of(
                        0,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.FIRST));
            response.add(linkTo(methodOn(EvidenceController.class).getAllEvidences(state, betID, authorID, description, startRange, endRange,
                    PageRequest.of(
                        evidence.getTotalPages() - 1,
                        pageable.getPageSize(),
                        pageable.getSort()
                    ))).withRel(IanaLinkRelations.LAST));
        }

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Obtener una prueba por su ID",
            description = "Buscar una prueba a partir de su identificador único y obtener toda su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Prueba encontrada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = EvidenceDto.class))
            )
    })
    @GetMapping(path = "/{uuid}", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(EvidenceDto.EvidenceCompleteView.class)
    public ResponseEntity<EntityModel<EvidenceDto>> getEvidence(
            @Parameter(description = "UUID de la prueba", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) throws EvidenceNotFoundException {
        // Obtener los detalles de la prueba solicitada
        EvidenceDto evidence = evidenceService.findById(uuid);

        // Obtener el objeto EntityModel a partir de la prueba obtenida
        EntityModel<EvidenceDto> response = EntityModel.of(evidence);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(EvidenceController.class).getEvidence(uuid)).withSelfRel());
        response.add(linkTo(methodOn(EvidenceController.class).getAllEvidences(null, null, null, null, null, null, PageRequest.of(0, 10))).withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(BetController.class).getBetById(evidence.betUuid())).withRel("bet"));
        response.add(linkTo(methodOn(EvidenceController.class).getImages(uuid)).withRel("images"));
        response.add(linkTo(methodOn(EvidenceController.class).createUpload(uuid, null)).withRel("upload-url"));
        if (evidence.state() == com.albadiego.breakmarket.utils.enums.EvidenceState.PENDING) {
            response.add(linkTo(methodOn(EvidenceController.class).reviewEvidence(null, uuid, List.of())).withRel("review"));
            response.add(linkTo(methodOn(EvidenceController.class).deleteEvidence(uuid)).withRel("delete"));
        }

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Actualizar el estado de una prueba",
            description = "Modifica el estado de una prueba aún no revisada"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Prueba actualizada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = EvidenceDto.class))
            )
    })
    @PatchMapping(path = "/{uuid}", consumes = "application/json-patch+json", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(EvidenceDto.EvidenceCompleteView.class)
    public ResponseEntity<EntityModel<EvidenceDto>> reviewEvidence(
            @AuthenticationPrincipal Jwt principal,
            @Parameter(description = "UUID de la prueba", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Lista de instrucciones JSON Patch", required = true, content = @Content(
                    mediaType = "application/json-patch+json",
                    array = @ArraySchema(
                            schema = @Schema(
                                    type = "object",
                                    example = """
                                        {
                                            "op": "replace",
                                            "path": "/status",
                                            "value": "RELATIONSHIP"
                                        }
                                        """
                            )
                    )))
            @RequestBody List<Map<String, Object>> changes
    ) {
        // Aplicar los cambios recibidos para esta prueba
        UUID reviewerUuid = userService.currentUser(principal).uuid();
        EvidenceDto evidence = evidenceService.review(uuid, reviewerUuid, changes);

        // Obtener el objeto EntityModel a partir del objeto modificado
        EntityModel<EvidenceDto> response = EntityModel.of(evidence);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(EvidenceController.class).getEvidence(uuid)).withSelfRel());
        response.add(linkTo(methodOn(BetController.class).getBetById(evidence.betUuid())).withRel("bet"));
        response.add(linkTo(methodOn(EvidenceController.class).getImages(uuid)).withRel("images"));
        return ResponseEntity.ok(response);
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
    @DeleteMapping(path = "/{uuid}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<Void> deleteEvidence(
            @Parameter(description = "UUID de la prueba", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid) throws EvidenceNotFoundException, EvidenceAlreadyReviewedException {
        evidenceService.delete(uuid);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Solicitar una URL de subida para una imagen",
            description = "Genera una URL de S3 válida durante 5 minutos."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "URL de subida generada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = ImageUploadResponseDto.class))
            )
    })
    @PostMapping(path = "/{uuid}/upload-urls", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<ImageUploadResponseDto>> createUpload(
            @Parameter(description = "UUID de la prueba a la que se adjuntará la imagen", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid,
            @Valid @RequestBody UploadImageRequestDto request
    ) throws EvidenceNotFoundException{
        // Crear la petición de subida de imágenes
        ImageUploadResponseDto upload = imageService.createUpload(uuid, request.filename(), request.contentType());

        // Obtener el objeto EntityModel
        EntityModel<ImageUploadResponseDto> response = EntityModel.of(upload);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(EvidenceController.class).createUpload(uuid, null)).withSelfRel());
        response.add(linkTo(methodOn(EvidenceController.class).confirmUpload(uuid, null)).withRel("confirm"));
        response.add(linkTo(methodOn(EvidenceController.class).getImages(uuid)).withRel("images"));
        response.add(linkTo(methodOn(EvidenceController.class).getEvidence(uuid)).withRel("evidence"));

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Confirmar la subida de una imagen",
            description = "Verifica que el objeto exista en S3, mida como máximo 5 MB y lo asocia a la prueba."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Imagen registrada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = ImageDto.class))
            )
    })
    @PostMapping(path = "/{uuid}/images", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<ImageDto>> confirmUpload(
            @Parameter(description = "UUID de la prueba", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid,
            @Valid @RequestBody ConfirmRequestDto request
    ) throws EvidenceNotFoundException, InvalidImageConfirmationException {
        // Crear la confirmación de subida de imágenes
        ImageDto imagen = imageService.confirmUpload(
                uuid,
                request.imageId(),
                request.key(),
                request.filename(),
                request.contentType()

        );

        // Crear el objeto EntityModel
        EntityModel<ImageDto> response = EntityModel.of(imagen);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(EvidenceController.class).getImage(uuid, imagen.id())).withSelfRel());
        response.add(linkTo(methodOn(EvidenceController.class).getImages(uuid)).withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(EvidenceController.class).getEvidence(uuid)).withRel("evidence"));
        response.add(linkTo(methodOn(EvidenceController.class).deleteImage(uuid, imagen.id())).withRel("delete"));

        return ResponseEntity.created(location(imagen.id())).body(response);
    }

    @Operation(
            summary = "Obtener las imágenes de una prueba",
            description = "Obtener URLs temporales de descarga para las imágenes asociadas"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Imágenes obtenidas con éxito",
                    content = @Content(mediaType = "application/hal+json", array = @ArraySchema(
                            schema = @Schema(implementation = ImageDto.class)
                    ))
            ),
    })
    @GetMapping(path = "/{uuid}/images", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<CollectionModel<EntityModel<ImageDto>>> getImages(
            @Parameter(description = "UUID de la prueba", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) throws EvidenceNotFoundException {
        // Obtener las imágenes del servicio
        List<EntityModel<ImageDto>> images = imageService.getImages(uuid).stream()
                .map(image -> EntityModel.of(image,
                        linkTo(methodOn(EvidenceController.class).getImage(uuid, image.id())).withSelfRel(),
                        linkTo(methodOn(EvidenceController.class).deleteImage(uuid, image.id())).withRel("delete")))
                .toList();

        // Crear el objeto CollectionModel
        CollectionModel<EntityModel<ImageDto>> response = CollectionModel.of(images);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(EvidenceController.class).getImages(uuid)).withSelfRel());
        response.add(linkTo(methodOn(EvidenceController.class).getEvidence(uuid)).withRel("evidence"));
        response.add(linkTo(methodOn(EvidenceController.class).createUpload(uuid, null)).withRel("upload-url"));

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Obtener una imagen de una prueba",
            description = "Devuelve los metadatos de la imagen y una URL temporal de descarga."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Imagen obtenida con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = ImageDto.class))
            ),
    })
    @GetMapping(path = "/{uuid}/images/{imageUUID}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<ImageDto>> getImage(
            @Parameter(description = "UUID de la prueba", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid,
            @Parameter(description = "UUID de la imagen", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID imageUUID
    ) throws EvidenceNotFoundException, ImageNotFoundException {
        // Obtener la imagen solicitada
        ImageDto image = imageService.getImage(uuid, imageUUID);

        // Crear el objeto EntityModel
        EntityModel<ImageDto> response = EntityModel.of(image);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(EvidenceController.class).getImage(uuid, imageUUID)).withSelfRel());
        response.add(linkTo(methodOn(EvidenceController.class).getImages(uuid)).withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(EvidenceController.class).getEvidence(uuid)).withRel("evidence"));
        response.add(linkTo(methodOn(EvidenceController.class).deleteImage(uuid, imageUUID)).withRel("delete"));

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Eliminar una imagen",
            description = "Eliminar una imagen asociada a una prueba mediante su UUID único"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "204",
                    description = "Imagen eliminada con éxito"
            )
    })
    @DeleteMapping("/{uuid}/images/{imageUUID}")
    public ResponseEntity<Void> deleteImage(
            @Parameter(description = "UUID de la prueba", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid,
            @Parameter(description = "UUID de la imagen", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID imageUUID
    ) throws EvidenceNotFoundException, ImageNotFoundException {
        // Eliminar la imagen
        imageService.deleteImage(uuid, imageUUID);

        return ResponseEntity.noContent().build();
    }

    private static URI location(UUID uuid) {
        return ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{uuid}")
                .buildAndExpand(uuid)
                .toUri();
    }
}
