package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.utils.enums.BetOrderStatus;
import com.albadiego.breakmarket.utils.enums.BetOrderType;
import com.fasterxml.jackson.annotation.JsonView;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record BetOrderDto(
        @JsonView(BetOrderView.class)
        @Schema(description = "Identificador único del pedido", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID orderUUID,
        @JsonView(BetOrderView.class)
        @Schema(description = "Identificador único del usuario que realizó el pedido", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID userUUID,
        @JsonView(BetOrderView.class)
        @Schema(description = "Identificador único de la apuesta sobre la que se hace el pedido", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID betUUID,
        @JsonView(BetOrderView.class)
        @Schema(description = "Identificador único de la opción dentro de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID optionUUID,
        // TODO - Comprobar documentación de las fechas
        @JsonView(BetOrderView.class)
        Instant createdDate,
        @JsonView(BetOrderView.class)
        @Schema(description = "Tipo del pedido", example = "BUY", accessMode = Schema.AccessMode.READ_ONLY)
        BetOrderType orderType,
        @JsonView(BetOrderView.class)
        @Schema(description = "Tasa límite para la ejecución del pedido", example = "1.13", accessMode = Schema.AccessMode.READ_ONLY)
        BigDecimal targetRate,
        @JsonView(BetOrderView.class)
        @Schema(description = "Cantidad de posiciones sobre las que se desea comprar/vender", example = "5", accessMode = Schema.AccessMode.READ_ONLY)
        Integer quantity,
        @JsonView(BetOrderView.class)
        @Schema(description = "Estado del pedido", example = "PENDING", accessMode = Schema.AccessMode.READ_ONLY)
        BetOrderStatus status,
        @JsonView(BetOrderCompletedView.class)
        @Schema(description = "Ticket resultado de la ejecución del pedido", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID ticket,
        @JsonView(BetOrderFailedView.class)
        @Schema(description = "Causa del error del pedido", example = "El usuario no tiene monedas suficientes para ejecutar el pedido", accessMode = Schema.AccessMode.READ_ONLY)
        String errorMessage
) {
        // Crear vistas diferentes dependiendo del estado
        public interface BetOrderView{}
        public interface BetOrderCompletedView extends BetOrderView{}
        public interface BetOrderFailedView extends BetOrderView{}
}
