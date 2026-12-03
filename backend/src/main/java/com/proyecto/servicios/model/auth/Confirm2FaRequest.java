package com.proyecto.servicios.model.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Confirmación fuerte de pago mediante código de 6 dígitos de Google Authenticator")
public class Confirm2FaRequest {

    @NotBlank(message = "El código de Google Authenticator es obligatorio")
    @Pattern(regexp = "^[0-9]{6}$", message = "El código 2FA debe tener exactamente 6 dígitos numéricos")
    @Schema(example = "123456")
    private String totpCode;
}
