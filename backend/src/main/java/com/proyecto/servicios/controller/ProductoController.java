package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.ErrorResponse;
import com.proyecto.servicios.model.producto.ProductoListResponse;
import com.proyecto.servicios.service.ProductoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/productos")
@RequiredArgsConstructor
@Tag(name = "Productos", description = "Consulta del catálogo externo de productos en GestoPago")
@Slf4j
public class ProductoController {

    private final ProductoService productoService;

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Obtener catálogo de productos",
            description = "Consulta el catálogo de productos disponibles mediante el servicio externo con autenticación Bearer Token"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Catálogo obtenido exitosamente",
                    content = @Content(schema = @Schema(implementation = ProductoListResponse.class))),
            @ApiResponse(responseCode = "401", description = "Error de autenticación / Bearer Token inválido",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "502", description = "Respuesta no exitosa del servicio externo",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Servicio externo no disponible",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "504", description = "Tiempo de espera agotado",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<ProductoListResponse> obtenerProductos() {
        log.info("Petición recibida en [GET /productos]");
        return ResponseEntity.ok(productoService.obtenerListaProductos());
    }
}
