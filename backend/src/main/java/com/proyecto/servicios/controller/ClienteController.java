package com.proyecto.servicios.controller;

import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.model.onboarding.ClienteDTO;
import com.proyecto.servicios.service.AuthService;
import com.proyecto.servicios.service.ClienteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Clientes (Onboarding)", description = "Gestión y onboarding de clientes personas físicas")
public class ClienteController {

    private final ClienteService clienteService;
    private final AuthService authService;

    @PostMapping("/clientes")
    @Operation(summary = "Registrar cliente", description = "Da de alta un cliente persona física y crea automáticamente su cuenta bancaria con saldo inicial de $1,000.00")
    public ResponseEntity<Cliente> registrar(@Valid @RequestBody ClienteDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(clienteService.registrarCliente(dto));
    }

    @PatchMapping("/v1/clientes")
    @Operation(summary = "Editar perfil del cliente autenticado (anti-IDOR)", description = "Valida titularidad de CURP/RFC contra el JWT y actualiza campos permitidos")
    public ResponseEntity<Cliente> editarPerfilAutenticado(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody ClienteDTO dto) {
        Long clienteId = authService.resolverClienteIdAutenticado(authorization);
        return ResponseEntity.ok(clienteService.actualizarPerfilPropio(clienteId, dto));
    }

    @GetMapping("/clientes")
    @Operation(summary = "Listar clientes", description = "Obtiene el catálogo completo de clientes registrados")
    public ResponseEntity<List<Cliente>> obtenerTodos() {
        return ResponseEntity.ok(clienteService.obtenerTodos());
    }

    @GetMapping("/clientes/{id}")
    @Operation(summary = "Buscar cliente por ID")
    public ResponseEntity<Cliente> buscarPorId(@PathVariable Long id) {
        return ResponseEntity.ok(clienteService.buscarPorId(id));
    }

    @PutMapping("/clientes/{id}")
    @Operation(summary = "Actualizar cliente", description = "Actualiza datos modificables manteniendo CURP y RFC inmutables")
    public ResponseEntity<Cliente> actualizar(@PathVariable Long id, @Valid @RequestBody ClienteDTO dto) {
        return ResponseEntity.ok(clienteService.actualizarCliente(id, dto));
    }

    @DeleteMapping("/clientes/{id}")
    @Operation(summary = "Baja lógica de cliente", description = "Desactiva el cliente y cambia el estatus de su cuenta bancaria a INACTIVA")
    public ResponseEntity<Void> bajaLogica(@PathVariable Long id) {
        clienteService.bajaLogica(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/clientes/curp/{curp}")
    @Operation(summary = "Buscar cliente por CURP")
    public ResponseEntity<Cliente> buscarPorCurp(@PathVariable String curp) {
        return ResponseEntity.ok(clienteService.buscarPorCurp(curp));
    }

    @GetMapping("/clientes/rfc/{rfc}")
    @Operation(summary = "Buscar cliente por RFC")
    public ResponseEntity<Cliente> buscarPorRfc(@PathVariable String rfc) {
        return ResponseEntity.ok(clienteService.buscarPorRfc(rfc));
    }

    @GetMapping("/clientes/correo/{correo}")
    @Operation(summary = "Buscar cliente por correo electrónico")
    public ResponseEntity<Cliente> buscarPorCorreo(@PathVariable String correo) {
        return ResponseEntity.ok(clienteService.buscarPorCorreo(correo));
    }

    @GetMapping("/clientes/activos")
    @Operation(summary = "Listar clientes activos")
    public ResponseEntity<List<Cliente>> obtenerActivos() {
        return ResponseEntity.ok(clienteService.buscarActivos());
    }

    @GetMapping("/clientes/rango-fechas")
    @Operation(summary = "Buscar clientes por rango de fechas de registro")
    public ResponseEntity<List<Cliente>> obtenerPorFechas(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fin) {
        return ResponseEntity.ok(clienteService.buscarPorRangoFechas(inicio, fin));
    }
}
