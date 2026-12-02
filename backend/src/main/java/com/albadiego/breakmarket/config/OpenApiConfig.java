package com.albadiego.breakmarket.config;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.ProblemDetail;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                    .title("API de Gestión del Sistema de Apuestas BreakMarket")
                    .version("1.0.0")
                    .description("API REST para la gestión de apuestas abiertas, apuestas realizadas, pruebas para la resolución de apuestas y usuarios")
                        // Añadir licencia
                )
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8080")
                                .description("Servidor de Desarrollo Local")
                ));
    }

    // Configurar que se añadan automáticamente las excepciones a partir de los throws
    @Bean
    OpenApiCustomizer problemDetailSchema() {
        return openApi -> ModelConverters.getInstance()
                .read(ProblemDetail.class)
                .forEach(openApi.getComponents()::addSchemas);
    }

    @Bean
    OperationCustomizer errorResponsesFromThrows() {
        return (operation, handlerMethod) -> {
            for (Class<?> ex : handlerMethod.getMethod().getExceptionTypes()) {
                ApiErrorStatus meta = AnnotatedElementUtils.findMergedAnnotation(ex, ApiErrorStatus.class);
                if (meta == null) continue;

                String code = String.valueOf(meta.value().value());
                if (operation.getResponses().containsKey(code)) continue;

                Schema<?> schema = new Schema<>().$ref("#/components/schemas/ProblemDetail");
                operation.getResponses().addApiResponse(code, new ApiResponse()
                        .description(meta.description().isBlank()
                                ? meta.value().getReasonPhrase() : meta.description())
                        .content(new Content().addMediaType(
                                "application/problem+json", new MediaType().schema(schema))));
            }
            return operation;
        };
    }
}
