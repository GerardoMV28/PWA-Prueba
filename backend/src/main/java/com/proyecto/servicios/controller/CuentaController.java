package com.proyecto.servicios.controller;

import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/cuentas")
@RequiredArgsConstructor
@Tag(name = "Cuentas Bancarias", description = "Consultas de cuentas bancarias y saldos disponibles")
public class CuentaController {

    private final CuentaRepository cuentaRepository;

    @GetMapping("/{numeroCuenta}")
    @Operation(summary = "Consultar cuenta por número", description = "Devuelve la información completa de una cuenta bancaria")
    public ResponseEntity<Cuenta> obtenerPorNumero(@PathVariable String numeroCuenta) {
        Cuenta cuenta = cuentaRepository.findByNumeroCuenta(numeroCuenta)
                .orElseThrow(() -> new ClienteNoEncontradoException("Cuenta no encontrada con número: " + numeroCuenta));
        return ResponseEntity.ok(cuenta);
    }

    @GetMapping("/{numeroCuenta}/saldo")
    @Operation(summary = "Consultar saldo de cuenta", description = "Devuelve el saldo disponible actual de la cuenta especificada")
    public ResponseEntity<BigDecimal> obtenerSaldo(@PathVariable String numeroCuenta) {
        Cuenta cuenta = cuentaRepository.findByNumeroCuenta(numeroCuenta)
                .orElseThrow(() -> new ClienteNoEncontradoException("Cuenta no encontrada con número: " + numeroCuenta));
        return ResponseEntity.ok(cuenta.getSaldo());
    }

    @GetMapping("/activas")
    @Operation(summary = "Listar cuentas activas", description = "Devuelve todas las cuentas con estatus ACTIVA")
    public ResponseEntity<List<Cuenta>> obtenerActivas() {
        return ResponseEntity.ok(cuentaRepository.findByEstatus("ACTIVA"));
    }
}
