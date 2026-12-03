package com.proyecto.servicios.model.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Credenciales de inicio de sesión compartidas entre Web y App Móvil")
public class LoginRequest {

    @NotBlank(message = "El correo electrónico o usuario es obligatorio")
    @Size(min = 3, max = 100, message = "El correo o usuario debe tener entre 3 y 100 caracteres")
    @Schema(description = "Correo electrónico o usuario", example = "correo@ejemplo.com")
    private String identificador;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 12, max = 100, message = "La contraseña debe tener entre 12 y 100 caracteres")
    @Schema(example = "ClaveSegura2026!")
    private String password;
}
