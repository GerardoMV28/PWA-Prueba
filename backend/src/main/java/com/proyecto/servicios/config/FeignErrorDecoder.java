package com.proyecto.servicios.config;

import com.proyecto.servicios.exception.ServiceAuthenticationException;
import com.proyecto.servicios.exception.ServiceCommunicationException;
import com.proyecto.servicios.exception.ServiceResponseException;
import com.proyecto.servicios.exception.ServiceTimeoutException;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Slf4j
public class FeignErrorDecoder implements ErrorDecoder {

    @Override
    public Exception decode(String methodKey, Response response) {
        int status = response.status();
        String responseBody = leerCuerpo(response);

        log.error("Fallo en invocación externa [{}]. Status HTTP={}, Motivo={}",
                methodKey, status, sanitizar(response.reason()));

        return switch (status) {
            case 401 -> new ServiceAuthenticationException(
                    "Error de autenticación con el servicio externo (401 Unauthorized)", HttpStatus.UNAUTHORIZED);
            case 403 -> new ServiceAuthenticationException(
                    "Acceso denegado por el servicio externo (403 Forbidden)", HttpStatus.FORBIDDEN);
            case 408, 504 -> new ServiceTimeoutException(
                    "Tiempo de espera agotado al comunicarse con el servicio externo (" + status + ")");
            default -> construirExcepcionPorRango(status, responseBody);
        };
    }

    private Exception construirExcepcionPorRango(int status, String responseBody) {
        if (status >= 400 && status < 500) {
            return new ServiceResponseException(
                    "Error del cliente al consumir el servicio externo (" + status + "): " + sanitizar(responseBody),
                    status
            );
        }
        if (status >= 500) {
            return new ServiceResponseException(
                    "Error interno en el servicio externo (" + status + "): " + sanitizar(responseBody),
                    status
            );
        }
        return new ServiceCommunicationException(
                "Error de comunicación inesperado con el servicio externo (" + status + ")"
        );
    }

    private String leerCuerpo(Response response) {
        if (response.body() == null) {
            return "Sin detalle en el cuerpo";
        }
        try (InputStream is = response.body().asInputStream()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.warn("No fue posible leer el cuerpo de error de la respuesta externa: {}", e.getMessage());
            return "Sin detalle en el cuerpo";
        }
    }

    private String sanitizar(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replaceAll("(?i)(bearer\\s+[\\w.-]+)", "Bearer ***")
                .replaceAll("(?i)(password|token|secret|authorization)=[^&\\s]+", "$1=***");
    }
}
