package com.proyecto.servicios.controller;

import com.proyecto.servicios.exception.UnauthorizedException;
import com.proyecto.servicios.model.ErrorResponse;
import com.proyecto.servicios.model.transaccion.ConciliarTransaccionRequest;
import com.proyecto.servicios.model.transaccion.PagarServicioRequest;
import com.proyecto.servicios.model.transaccion.TransaccionResponse;
import com.proyecto.servicios.model.transaccion.ValidarReferenciaRequest;
import com.proyecto.servicios.model.transaccion.ValidarReferenciaResponse;
import com.proyecto.servicios.service.AuthService;
import com.proyecto.servicios.service.TransaccionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/transacciones")
@Tag(name = "Transacciones Financieras", description = "Validación de referencias, pago de servicios, historial autenticado y conciliación con GestoPago")
@Slf4j
public class TransaccionController {

    private final TransaccionService transaccionService;
    private final AuthService authService;

    public TransaccionController(TransaccionService transaccionService) {
        this(transaccionService, null);
    }

    @Autowired
    public TransaccionController(TransaccionService transaccionService, AuthService authService) {
        this.transaccionService = transaccionService;
        this.authService = authService;
    }

    @PostMapping(
            value = "/validar-referencia",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Operation(
            summary = "Validar referencia de servicio",
            description = "Verifica el formato y la vigencia del servicio seleccionado antes de permitir continuar al pago."
    )
    public ResponseEntity<ValidarReferenciaResponse> validarReferencia(
            @Valid @RequestBody ValidarReferenciaRequest request) {
        log.info("REST [POST /transacciones/validar-referencia]: servicio={}, producto={}",
                request.getIdServicio(), request.getIdProducto());
        return ResponseEntity.ok(transaccionService.validarReferencia(request));
    }

    @PostMapping(
            value = "/pagar",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Operation(
            summary = "Procesar pago de servicio o recarga",
            description = "Aplica débito preventivo con bloqueo pesimista e idempotencia y consume GestoPago sendTx.do mediante Bearer Token."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Transacción procesada (COMPLETADA, RECHAZADA o PENDIENTE_CONCILIACION)",
                    content = @Content(schema = @Schema(implementation = TransaccionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Parámetros inválidos o violación de regla de negocio",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Error de autenticación",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Recurso no encontrado",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Clave de idempotencia duplicada en proceso",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Saldo insuficiente en cuenta",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Error interno del servidor",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<TransaccionResponse> pagarServicio(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Confirmation-Token", required = false) String confirmationToken,
            @Valid @RequestBody PagarServicioRequest request) {
        if (authService != null && authorization != null && !authorization.isBlank()) {
            Long clienteAutenticado = authService.resolverClienteIdAutenticado(authorization);
            Long usuarioAutenticado = authService.resolverUsuarioIdAutenticado(authorization);
            if (!clienteAutenticado.equals(request.getClienteId())) {
                throw new UnauthorizedException("No puedes realizar pagos utilizando la cuenta de otro usuario.");
            }
            authService.validarYConsumirConfirmationToken(usuarioAutenticado, confirmationToken);
        }
        log.info("REST [POST /transacciones/pagar]: producto={}, monto={}", request.getIdProducto(), request.getMonto());
        return ResponseEntity.ok(transaccionService.procesarPagoServicio(request));
    }

    @GetMapping(value = "/mis-transacciones", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Consultar historial del usuario autenticado",
            description = "Devuelve únicamente las transacciones del usuario autenticado, con filtros opcionales 'desde' y 'hasta' (AAAA-MM-DD)."
    )
    public ResponseEntity<List<TransaccionResponse>> consultarMisTransacciones(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @org.springframework.web.bind.annotation.RequestParam(required = false) String desde,
            @org.springframework.web.bind.annotation.RequestParam(required = false) String hasta) {
        if (authService == null) {
            throw new UnauthorizedException("Servicio de autenticación no disponible.");
        }
        Long clienteId = authService.resolverClienteIdAutenticado(authorization);
        return ResponseEntity.ok(transaccionService.consultarPorClienteConFechas(clienteId, desde, hasta));
    }

    @GetMapping(value = "/mis-transacciones/{folio}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Consultar detalle de transacción propia por folio",
            description = "Devuelve el detalle de una transacción validando que pertenezca al usuario autenticado."
    )
    public ResponseEntity<TransaccionResponse> consultarMiTransaccionPorFolio(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String folio) {
        if (authService == null) {
            throw new UnauthorizedException("Servicio de autenticación no disponible.");
        }
        Long clienteId = authService.resolverClienteIdAutenticado(authorization);
        return ResponseEntity.ok(transaccionService.consultarPorFolioYCliente(folio, clienteId));
    }

    @GetMapping(value = "/{folio}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Consultar transacción por folio")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Transacción encontrada",
                    content = @Content(schema = @Schema(implementation = TransaccionResponse.class))),
            @ApiResponse(responseCode = "404", description = "Transacción no encontrada",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<TransaccionResponse> consultarPorFolio(
            @Parameter(description = "Folio UUID de la transacción", example = "550e8400-e29b-41d4-a716-446655440000")
            @PathVariable String folio) {
        return ResponseEntity.ok(transaccionService.consultarPorFolio(folio));
    }

    @GetMapping(value = "/cuenta/{numeroCuenta}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Consultar historial de transacciones por cuenta")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Historial obtenido",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = TransaccionResponse.class))))
    })
    public ResponseEntity<List<TransaccionResponse>> consultarPorCuenta(
            @Parameter(description = "Número de cuenta bancaria", example = "CTA-7281928374")
            @PathVariable String numeroCuenta) {
        return ResponseEntity.ok(transaccionService.consultarPorCuenta(numeroCuenta));
    }

    @GetMapping(value = "/cliente/{clienteId}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Consultar historial de transacciones por cliente")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Historial obtenido",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = TransaccionResponse.class))))
    })
    public ResponseEntity<List<TransaccionResponse>> consultarPorCliente(
            @Parameter(description = "ID del cliente", example = "1")
            @PathVariable Long clienteId) {
        return ResponseEntity.ok(transaccionService.consultarPorCliente(clienteId));
    }

    @PostMapping(
            value = "/{folio}/conciliar",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Operation(
            summary = "Conciliar transacción pendiente",
            description = "Permite CONFIRMAR o REVERSAR una transacción retenida en PENDIENTE_CONCILIACION tras validar con el proveedor."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Conciliación aplicada exitosamente",
                    content = @Content(schema = @Schema(implementation = TransaccionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Acción inválida o transacción no elegible para conciliación",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Transacción no encontrada",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<TransaccionResponse> conciliar(
            @Parameter(description = "Folio UUID de la transacción", example = "550e8400-e29b-41d4-a716-446655440000")
            @PathVariable String folio,
            @Valid @RequestBody ConciliarTransaccionRequest request) {
        log.info("REST [POST /transacciones/{}/conciliar]: accion={}", folio, request.getAccion());
        return ResponseEntity.ok(transaccionService.conciliarTransaccion(folio, request));
    }
}
