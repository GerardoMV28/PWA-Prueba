package com.proyecto.servicios.service;

import com.proyecto.servicios.model.auth.AuthResponse;
import com.proyecto.servicios.model.auth.Confirm2FaRequest;
import com.proyecto.servicios.model.auth.ConfirmationTokenResponse;
import com.proyecto.servicios.model.auth.LoginRequest;
import com.proyecto.servicios.model.auth.RefreshTokenRequest;
import com.proyecto.servicios.model.auth.RegisterRequest;
import com.proyecto.servicios.model.auth.UserProfileResponse;
import com.proyecto.servicios.model.auth.Verify2FaRequest;

public interface AuthService {

    AuthResponse registrar(RegisterRequest request);

    AuthResponse iniciarSesion(LoginRequest request);

    AuthResponse verificarSegundoFactor(Verify2FaRequest request);

    AuthResponse refrescarToken(RefreshTokenRequest request);

    ConfirmationTokenResponse confirmarPagoCon2Fa(String authorizationHeader, Confirm2FaRequest request);

    void validarYConsumirConfirmationToken(Long usuarioId, String confirmationToken);

    UserProfileResponse obtenerPerfilActual(String authorizationHeader);

    void cerrarSesion(String authorizationHeader);

    Long resolverClienteIdAutenticado(String authorizationHeader);

    Long resolverUsuarioIdAutenticado(String authorizationHeader);
}
