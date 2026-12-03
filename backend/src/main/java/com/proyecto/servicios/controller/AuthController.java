package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.auth.AuthResponse;
import com.proyecto.servicios.model.auth.Confirm2FaRequest;
import com.proyecto.servicios.model.auth.ConfirmationTokenResponse;
import com.proyecto.servicios.model.auth.LoginRequest;
import com.proyecto.servicios.model.auth.RefreshTokenRequest;
import com.proyecto.servicios.model.auth.RegisterRequest;
import com.proyecto.servicios.model.auth.UserProfileResponse;
import com.proyecto.servicios.model.auth.Verify2FaRequest;
import com.proyecto.servicios.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticación y 2FA (Google Authenticator)", description = "Registro, login con 2FA TOTP, bloqueo por fallos (423), sesión JWT 5 min con refresh rotatorio y confirmación de pagos")
public class AuthController {

    private final AuthService authService;

    @PostMapping(value = "/register", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Registrar usuario, cliente y secreto 2FA", description = "Crea usuario, cliente, cuenta bancaria ($1,000.00) y devuelve QR/secreto de Google Authenticator para activar 2FA")
    public ResponseEntity<AuthResponse> registrar(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registrar(request));
    }

    @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Iniciar sesión (Paso 1: credenciales)", description = "Valida correo/usuario y contraseña, aplica bloqueo tras 5 fallos (423) y genera reto 2FA de Google Authenticator")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.iniciarSesion(request));
    }

    @PostMapping(value = "/verify-2fa", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Verificar código Google Authenticator (Paso 2)", description = "Valida código TOTP de 6 dígitos y emite Access Token (300 s) + Refresh Token rotatorio")
    public ResponseEntity<AuthResponse> verificar2Fa(@Valid @RequestBody Verify2FaRequest request) {
        return ResponseEntity.ok(authService.verificarSegundoFactor(request));
    }

    @PostMapping(value = "/refresh", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Renovar sesión con Refresh Token rotatorio")
    public ResponseEntity<AuthResponse> refrescar(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refrescarToken(request));
    }

    @PostMapping(value = "/confirm-2fa", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Confirmar pago con Google Authenticator", description = "Valida un código TOTP de 6 dígitos y emite X-Confirmation-Token (TTL 120 s, un solo uso) para autorizar pagos")
    public ResponseEntity<ConfirmationTokenResponse> confirmarPago2Fa(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody Confirm2FaRequest request) {
        return ResponseEntity.ok(authService.confirmarPagoCon2Fa(authorization, request));
    }

    @GetMapping(value = "/me", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Obtener perfil completo y saldo actual")
    public ResponseEntity<UserProfileResponse> perfilActual(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ResponseEntity.ok(authService.obtenerPerfilActual(authorization));
    }

    @PostMapping(value = "/logout", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Cerrar sesión", description = "Revoca Access Token y todos los Refresh Tokens activos del usuario")
    public ResponseEntity<GenericResponse> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.cerrarSesion(authorization);
        GenericResponse response = new GenericResponse();
        response.setCodigo(200);
        response.setMensaje("Sesión cerrada correctamente.");
        return ResponseEntity.ok(response);
    }
}
