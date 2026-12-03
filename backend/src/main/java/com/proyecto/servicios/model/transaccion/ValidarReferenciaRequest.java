package com.proyecto.servicios.model.transaccion;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Solicitud para consultar y validar la referencia de un servicio antes de procesar el pago")
public class ValidarReferenciaRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "El ID del servicio es obligatorio")
    @Schema(example = "TELEFONIA")
    private String idServicio;

    @NotBlank(message = "El ID del producto es obligatorio")
    @Schema(example = "PROD-01")
    private String idProducto;

    @NotBlank(message = "La referencia es obligatoria")
    @Size(min = 4, max = 60, message = "La referencia debe tener entre 4 y 60 caracteres")
    @jakarta.validation.constraints.Pattern(regexp = "^[A-Za-z0-9\\-_]+$", message = "La referencia solo puede contener letras, números, guion y guion bajo sin espacios")
    @Schema(example = "5512345678")
    private String referencia;
}
