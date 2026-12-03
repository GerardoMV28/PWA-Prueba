package com.proyecto.servicios.model.transaccion;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Resultado de la validación de referencia de un servicio")
public class ValidarReferenciaResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean valida;
    private String mensaje;
    private String idServicio;
    private String idProducto;
    private String nombreProducto;
    private String categoria;
    private String logoProveedor;
    private String referenciaFormateada;
    private BigDecimal montoSugerido;
    private boolean montoFijo;
    private String formatoEsperado;
    private String validationToken;
}
