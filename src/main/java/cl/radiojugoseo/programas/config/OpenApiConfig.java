package cl.radiojugoseo.programas.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springdoc.core.customizers.OpenApiCustomizer;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.security.SecurityRequirement;

@Configuration
@OpenAPIDefinition(
    info = @Info(
        title = "RadioJugoseo - Programas y Transmisiones",
        version = "1.0",
        description = "API REST para la gestion de programas, horarios, contenido editorial y emisiones simuladas."
    )
)
@SecurityScheme(
    name = "bearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT"
)
public class OpenApiConfig {

    @Bean
    public OpenApiCustomizer documentarSeguridad() {
        return openApi -> {

            if (openApi.getPaths() == null) return;

            openApi.getPaths().forEach((ruta, item) -> {

                if (!ruta.startsWith("/api/v1/")) return;

                if (item.getPost() != null) {
                    item.getPost().addSecurityItem(
                        new SecurityRequirement().addList("bearerAuth"));
                }

                if (item.getPut() != null) {
                    item.getPut().addSecurityItem(
                        new SecurityRequirement().addList("bearerAuth"));
                }

                if (item.getDelete() != null) {
                    item.getDelete().addSecurityItem(
                        new SecurityRequirement().addList("bearerAuth"));
                }
            });
        };
    }
}