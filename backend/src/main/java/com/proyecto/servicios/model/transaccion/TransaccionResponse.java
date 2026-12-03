package com.proyecto.servicios.model.transaccion;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.proyecto.servicios.entity.transaccion.EstatusTransaccion;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Respuesta detallada de una transacción financiera")
public class TransaccionResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Folio único de la transacción", example = "550e8400-e29b-41d4-a716-446655440000")
    private String folio;

    @Schema(description = "Clave de idempotencia asociada", example = "TX-REQ-20261202-001")
    private String idempotencyKey;

    @Schema(description = "Número de cuenta origen enmascarado", example = "CTA-******8374")
    private String numeroCuenta;

    @Schema(description = "Identificador del cliente titular", example = "1")
    private Long clienteId;

    @Schema(description = "Identificador del servicio", example = "TELEFONIA")
    private String idServicio;

    @Schema(description = "Identificador del producto", example = "PROD-01")
    private String idProducto;

    @Schema(description = "Nombre del producto", example = "Recarga Telefónica")
    private String nombreProducto;

    @Schema(description = "URL del logotipo del proveedor del servicio")
    private String logoProveedor;

    @Schema(description = "Monto de la operación", example = "50.00")
    private BigDecimal monto;

    @Schema(description = "Referencia del servicio enmascarada", example = "******5678")
    private String referencia;

    @Schema(description = "Estatus actual de la transacción", example = "COMPLETADA")
    private EstatusTransaccion estatus;

    @Schema(description = "Saldo previo a la operación", example = "1000.00")
    private BigDecimal saldoAnterior;

    @Schema(description = "Saldo posterior a la operación", example = "950.00")
    private BigDecimal saldoPosterior;

    @Schema(description = "Folio asignado por el proveedor externo", example = "GP-8493021")
    private String folioProveedor;

    @Schema(description = "Código de autorización externo", example = "AUTH-738291")
    private String autorizacionProveedor;

    @Schema(description = "Mensaje descriptivo de respuesta", example = "TRANSACCION EXITOSA")
    private String mensaje;

    @Schema(description = "Detalle del motivo en caso de rechazo o conciliación pendiente")
    private String motivoFalla;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "Fecha y hora de creación de la transacción", example = "2026-12-02 10:30:00")
    private LocalDateTime fechaHora;
}
