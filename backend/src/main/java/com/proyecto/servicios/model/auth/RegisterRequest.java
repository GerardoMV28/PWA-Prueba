package com.proyecto.servicios.model.auth;

import com.proyecto.servicios.model.onboarding.ClienteDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Solicitud de registro de usuario + onboarding de cliente persona física con 2FA Google Authenticator")
public class RegisterRequest {

    @NotBlank(message = "El nombre de usuario es obligatorio")
    @Size(min = 4, max = 50, message = "El usuario debe tener entre 4 y 50 caracteres")
    @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "El usuario solo puede contener letras, números, punto, guion y guion bajo")
    @Schema(example = "usuario.ejemplo")
    private String username;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 12, max = 100, message = "La contraseña debe tener entre 12 y 100 caracteres")
    @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&.#_-]).{12,100}$",
            message = "La contraseña debe tener 12 a 100 caracteres e incluir mayúscula, minúscula, número y carácter especial (@$!%*?&.#_-)"
    )
    @Schema(example = "ClaveSegura2026!")
    private String password;

    @NotNull(message = "Los datos del cliente son obligatorios")
    @Valid
    private ClienteDTO cliente;
}
