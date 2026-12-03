package com.proyecto.servicios.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApi {

    private static final String BEARER_AUTH_SCHEME = "BearerAuth";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("API Financiera: Onboarding de Clientes y Pasarela GestoPago")
                        .description("API REST desarrollada para el onboarding de clientes personas físicas, gestión de cuentas bancarias, consulta de catálogo de productos y procesamiento seguro de transacciones con GestoPago (sendTx.do).")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Gerardo Manzano")
                                .email("gerardo8.manzano@gmail.com")))
                .servers(List.of(
                        new Server().url("/").description("Servidor Actual (Render / Local)"),
                        new Server().url("http://localhost:8081").description("Servidor Local de Desarrollo")
                ))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH_SCHEME))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH_SCHEME, new SecurityScheme()
                                .name(BEARER_AUTH_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Bearer Token para autenticación contra la pasarela GestoPago")));
    }
}
