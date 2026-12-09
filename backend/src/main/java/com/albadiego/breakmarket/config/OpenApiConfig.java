package com.albadiego.breakmarket.config;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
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
                        .description("""
                                API REST para la gestión de mercados de apuestas (parejas, personas, opciones, tickets, \
                                pedidos programados, pruebas y usuarios).

                                ## Autenticación
                                La API utiliza OAuth2/JWT (Auth0) como resource server. Los endpoints protegidos \
                                requieren un access token válido en la cabecera `Authorization: Bearer <token>`. \
                                En el perfil `development` se inyecta un usuario ADMIN falso para pruebas locales.

                                ## Rate limiting
                                Se aplica un límite de peticiones por minuto por usuario (o por IP si no está autenticado). \
                                Las peticiones de lectura (GET/HEAD) y escritura (POST/PUT/PATCH/DELETE) tienen cubos \
                                independientes. Al superar el límite se responde `429 Too Many Requests` con un \
                                Problem Details (RFC 9457) y la cabecera `Retry-After`.

                                ## Liquidación de mercados
                                No existe un endpoint de liquidación directa. La liquidación se realiza mediante la \
                                validación de pruebas (`PATCH /api/evidence/{uuid}` con estado `VALIDATED`), que \
                                desencadena el reparto de ganancias a los acertantes.
                                """)
                        .contact(new Contact()
                                .name("BreakMarket")
                                .url("https://github.com/albadiego/BreakMarket"))
                        .license(new License()
                                .name("MIT")
                                .url("https://opensource.org/licenses/MIT"))
                )
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8080")
                                .description("Servidor de Desarrollo Local")
                ))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Access token JWT obtenido de Auth0")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    // Configurar que se añadan automáticamente las excepciones a partir de los throws
    @Bean
    OpenApiCustomizer problemDetailSchema() {
        return openApi -> ModelConverters.getInstance()
                .read(ProblemDetail.class)
                .forEach(openApi.getComponents()::addSchemas);
    }

    // Añadir respuestas de error comunes (401, 403, 429) a todas las operaciones
    @Bean
    OpenApiCustomizer commonErrorResponses() {
        return openApi -> openApi.getPaths().values().forEach(pathItem ->
                pathItem.readOperations().forEach(operation -> {
                    if (operation.getResponses() == null) {
                        operation.setResponses(new io.swagger.v3.oas.models.responses.ApiResponses());
                    }
                    Schema<?> schema = new Schema<>().$ref("#/components/schemas/ProblemDetail");
                    Content content = new Content().addMediaType(
                            "application/problem+json", new MediaType().schema(schema));

                    if (!operation.getResponses().containsKey("401")) {
                        operation.getResponses().addApiResponse("401", new ApiResponse()
                                .description("No autenticado: token JWT ausente o inválido")
                                .content(content));
                    }
                    if (!operation.getResponses().containsKey("403")) {
                        operation.getResponses().addApiResponse("403", new ApiResponse()
                                .description("Acceso denegado: el usuario no tiene permisos suficientes")
                                .content(content));
                    }
                    if (!operation.getResponses().containsKey("429")) {
                        operation.getResponses().addApiResponse("429", new ApiResponse()
                                .description("Demasiadas peticiones: se ha superado el límite de rate limiting. " +
                                        "Consultar la cabecera Retry-After")
                                .content(content));
                    }
                }));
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
