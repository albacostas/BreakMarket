package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.utils.enums.BetOrderType;
import com.albadiego.breakmarket.utils.enums.ValueOfEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateBetOrderDto(
        @Schema(description = "Identificador único del usuario que realiza el pedido. Se ignora: la identidad se toma del JWT", example = "123e4567-e89b-12d3-a456-426614174000")
        UUID userUUID,
        @NotNull(message = "El UUID de la opción por la que se quiere apostar no puede ser nulo")
        @Schema(description = "Identificador único de la opción dentro de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000")
        UUID optionUUID,
        @NotNull(message = "La cantidad de posiciones por las que se apuesta no puede ser nula")
        @Min(value = 1, message = "Como mínimo se debe pujar por 1 posición")
        @Schema(description = "Número de posiciones que se piden a la vez", example = "2")
        Integer quantity,

        @NotNull(message = "El tipo de pedido para la opción no puede ser nulo")
        @ValueOfEnum(enumClass = BetOrderType.class, message = "El tipo del pedido para la apuesta debe tomar un valor válido")
        @Schema(description = "Acción que realiza el pedido", example = "BUY_LOWER")
        String order,

        @NotNull(message = "El precio límite para el que se establece la opción no puede ser nulo")
        @DecimalMin(value = "0.01", message = "El precio debe ser mayor que 0")
        @Schema(description = "Precio límite a partir del cual comprar o vender los tickets", example = "1.22")
        BigDecimal targetRate
) {}
