package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.auth.AuthChallenge;
import com.proyecto.servicios.entity.auth.ConfirmationToken;
import com.proyecto.servicios.entity.auth.RefreshToken;
import com.proyecto.servicios.entity.auth.Usuario;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.exception.AccountLockedException;
import com.proyecto.servicios.exception.ConflictException;
import com.proyecto.servicios.exception.UnauthorizedException;
import com.proyecto.servicios.model.auth.AuthResponse;
import com.proyecto.servicios.model.auth.Confirm2FaRequest;
import com.proyecto.servicios.model.auth.ConfirmationTokenResponse;
import com.proyecto.servicios.model.auth.LoginRequest;
import com.proyecto.servicios.model.auth.RefreshTokenRequest;
import com.proyecto.servicios.model.auth.RegisterRequest;
import com.proyecto.servicios.model.auth.Verify2FaRequest;
import com.proyecto.servicios.model.onboarding.ClienteDTO;
import com.proyecto.servicios.model.onboarding.DomicilioDTO;
import com.proyecto.servicios.repositorys.auth.AuthChallengeRepository;
import com.proyecto.servicios.repositorys.auth.ConfirmationTokenRepository;
import com.proyecto.servicios.repositorys.auth.RefreshTokenRepository;
import com.proyecto.servicios.repositorys.auth.RevokedTokenRepository;
import com.proyecto.servicios.repositorys.auth.UsuarioRepository;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.service.Impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private ClienteService clienteService;
    @Mock
    private CuentaRepository cuentaRepository;
    @Mock
    private RevokedTokenRepository revokedTokenRepository;
    @Mock
    private AuthChallengeRepository authChallengeRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private ConfirmationTokenRepository confirmationTokenRepository;

    private JwtService jwtService;
    private TotpService totpService;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(
                "ClaveSecretaDePruebaUnitariaParaJWTHS256Minimo32Bytes!",
                300000L,
                revokedTokenRepository
        );
        totpService = new TotpService();
        authService = new AuthServiceImpl(
                usuarioRepository,
                clienteService,
                cuentaRepository,
                jwtService,
                totpService,
                authChallengeRepository,
                refreshTokenRepository,
                confirmationTokenRepository
        );
    }

    @Test
    @DisplayName("Registro exitoso devuelve secreto TOTP, otpauth URI y reto 2FA de Google Authenticator")
    void registrar_Exitoso_RetornaSetup2Fa() {
        ClienteDTO clienteDTO = ClienteDTO.builder()
                .nombre("Juan")
                .apellidoPaterno("Perez")
                .apellidoMaterno("Lopez")
                .fechaNacimiento(LocalDate.of(2000, 5, 15))
                .curp("PELJ000515HDFRNR01")
                .rfc("PELJ000515AB1")
                .sexo("MASCULINO")
                .nacionalidad("Mexicana")
                .estadoCivil("Soltero(a)")
                .correoElectronico("correo@ejemplo.com")
                .telefonoMovil("5512345678")
                .ocupacion("Ingeniero")
                .empresa("Empresa MX")
                .ingresoMensual(new BigDecimal("20000.00"))
                .domicilio(DomicilioDTO.builder()
                        .calle("Av Reforma")
                        .numeroExterior("10")
                        .colonia("Centro")
                        .municipio("Cuauhtémoc")
                        .estado("CDMX")
                        .codigoPostal("06000")
                        .pais("México")
                        .build())
                .build();

        RegisterRequest req = RegisterRequest.builder()
                .username("usuario.ejemplo")
                .password("ClaveSegura2026!")
                .cliente(clienteDTO)
                .build();

        Cliente clienteGuardado = Cliente.builder()
                .id(1L)
                .nombre("Juan")
                .apellidoPaterno("Perez")
                .apellidoMaterno("Lopez")
                .curp("PELJ000515HDFRNR01")
                .rfc("PELJ000515AB1")
                .telefonoMovil("5512345678")
                .activo(true)
                .build();

        when(usuarioRepository.existsByUsernameIgnoreCase("usuario.ejemplo")).thenReturn(false);
        when(usuarioRepository.existsByCorreoElectronicoIgnoreCase("correo@ejemplo.com")).thenReturn(false);
        when(clienteService.registrarCliente(any())).thenReturn(clienteGuardado);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });
        when(cuentaRepository.findByClienteId(1L)).thenReturn(Optional.of(
                Cuenta.builder().numeroCuenta("CTA-1234567890").saldo(new BigDecimal("1000.00")).estatus("ACTIVA").build()
        ));

        AuthResponse resp = authService.registrar(req);

        assertTrue(Boolean.TRUE.equals(resp.getRequiresTwoFactor()));
        assertNotNull(resp.getChallengeToken());
        assertNotNull(resp.getTotpSecret());
        assertTrue(resp.getTotpUri().startsWith("otpauth://totp/GestoPago:"));
        assertEquals("CTA-1234567890", resp.getUsuario().getNumeroCuenta());
    }

    @Test
    @DisplayName("Login paso 1 + verificar 2FA con código TOTP real emite Access Token (300 s) y Refresh Token")
    void loginYVerificar2Fa_Exitoso() {
        String secret = totpService.generarSecretoBase32();
        String hash = new BCryptPasswordEncoder().encode("ClaveSegura2026!");
        Cliente cliente = Cliente.builder().id(1L).nombre("Juan").apellidoPaterno("Perez").activo(true).build();
        Usuario usuario = Usuario.builder()
                .id(10L)
                .cliente(cliente)
                .username("usuario.ejemplo")
                .correoElectronico("correo@ejemplo.com")
                .passwordHash(hash)
                .totpSecret(secret)
                .totpEnabled(true)
                .failedAttempts(0)
                .activo(true)
                .build();

        when(usuarioRepository.findByCorreoElectronicoIgnoreCase("correo@ejemplo.com")).thenReturn(Optional.of(usuario));
        AuthResponse paso1 = authService.iniciarSesion(new LoginRequest("correo@ejemplo.com", "ClaveSegura2026!"));
        assertTrue(Boolean.TRUE.equals(paso1.getRequiresTwoFactor()));
        assertNotNull(paso1.getChallengeToken());

        AuthChallenge storedChallenge = AuthChallenge.builder()
                .usuario(usuario)
                .challengeHash(jwtService.sha256(paso1.getChallengeToken()))
                .intentos(0)
                .usado(false)
                .fechaExpiracion(LocalDateTime.now(ZoneId.of("America/Mexico_City")).plusMinutes(5))
                .build();

        when(authChallengeRepository.findByChallengeHash(anyString())).thenReturn(Optional.of(storedChallenge));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(Optional.empty());

        String validCode = totpService.generarCodigoActual(secret);
        AuthResponse paso2 = authService.verificarSegundoFactor(new Verify2FaRequest(paso1.getChallengeToken(), validCode));

        assertNotNull(paso2.getAccessToken());
        assertNotNull(paso2.getRefreshToken());
        assertEquals(300L, paso2.getExpiresInSeconds());
    }

    @Test
    @DisplayName("5 intentos fallidos de contraseña bloquean la cuenta con AccountLockedException (423)")
    void iniciarSesion_QuintoFallo_BloqueaCuenta423() {
        String hash = new BCryptPasswordEncoder().encode("ClaveSegura2026!");
        Usuario usuario = Usuario.builder()
                .id(10L)
                .cliente(Cliente.builder().id(1L).activo(true).build())
                .username("usuario.ejemplo")
                .passwordHash(hash)
                .failedAttempts(4)
                .activo(true)
                .build();

        when(usuarioRepository.findByUsernameIgnoreCase("usuario.ejemplo")).thenReturn(Optional.of(usuario));

        assertThrows(AccountLockedException.class,
                () -> authService.iniciarSesion(new LoginRequest("usuario.ejemplo", "Incorrecta123!")));
        assertNotNull(usuario.getLockedUntil());
    }

    @Test
    @DisplayName("Confirmación 2FA para pagos emite token de un solo uso (120 s) y lo consume correctamente")
    void confirmarPagoCon2Fa_EmiteYConsumeToken() {
        String secret = totpService.generarSecretoBase32();
        Cliente cliente = Cliente.builder().id(1L).activo(true).build();
        Usuario usuario = Usuario.builder()
                .id(10L)
                .cliente(cliente)
                .username("usuario.ejemplo")
                .correoElectronico("correo@ejemplo.com")
                .totpSecret(secret)
                .totpEnabled(true)
                .activo(true)
                .build();

        String jwt = jwtService.generarToken(usuario);
        when(revokedTokenRepository.existsByTokenHash(anyString())).thenReturn(false);
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(usuario));

        String validCode = totpService.generarCodigoActual(secret);
        ConfirmationTokenResponse resp = authService.confirmarPagoCon2Fa("Bearer " + jwt, new Confirm2FaRequest(validCode));

        assertNotNull(resp.getConfirmationToken());
        assertEquals(120L, resp.getExpiresInSeconds());

        ConfirmationToken stored = ConfirmationToken.builder()
                .usuario(usuario)
                .tokenHash(jwtService.sha256(resp.getConfirmationToken()))
                .usado(false)
                .fechaExpiracion(LocalDateTime.now(ZoneId.of("America/Mexico_City")).plusSeconds(120))
                .build();
        when(confirmationTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(stored));

        authService.validarYConsumirConfirmationToken(10L, resp.getConfirmationToken());
        assertTrue(stored.getUsado());
    }

    @Test
    @DisplayName("Refresh token rotatorio revoca el anterior y emite nuevo Access y Refresh Token")
    void refrescarToken_RotaTokens() {
        Cliente cliente = Cliente.builder().id(1L).nombre("Juan").apellidoPaterno("Perez").activo(true).build();
        Usuario usuario = Usuario.builder()
                .id(10L)
                .cliente(cliente)
                .username("usuario.ejemplo")
                .correoElectronico("correo@ejemplo.com")
                .activo(true)
                .build();

        RefreshToken stored = RefreshToken.builder()
                .usuario(usuario)
                .tokenHash(jwtService.sha256("raw-refresh-token"))
                .revoked(false)
                .fechaExpiracion(LocalDateTime.now(ZoneId.of("America/Mexico_City")).plusHours(1))
                .build();

        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(stored));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(Optional.empty());

        AuthResponse resp = authService.refrescarToken(new RefreshTokenRequest("raw-refresh-token"));

        assertTrue(stored.getRevoked());
        assertNotNull(resp.getAccessToken());
        assertNotNull(resp.getRefreshToken());
    }

    @Test
    @DisplayName("Registro con usuario duplicado lanza ConflictException (409)")
    void registrar_UsuarioDuplicado_LanzaConflict() {
        when(usuarioRepository.existsByUsernameIgnoreCase("usuario.ejemplo")).thenReturn(true);

        RegisterRequest req = RegisterRequest.builder()
                .username("usuario.ejemplo")
                .password("ClaveSegura2026!")
                .cliente(ClienteDTO.builder().correoElectronico("correo@ejemplo.com").build())
                .build();

        assertThrows(ConflictException.class, () -> authService.registrar(req));
    }

    @Test
    @DisplayName("Logout revoca Access Token y Refresh Tokens activos")
    void cerrarSesion_RevocaTokens() {
        Cliente cliente = Cliente.builder().id(1L).activo(true).build();
        Usuario usuario = Usuario.builder().id(10L).cliente(cliente).username("usuario").correoElectronico("correo@ejemplo.com").build();
        String token = jwtService.generarToken(usuario);

        when(revokedTokenRepository.existsByTokenHash(anyString())).thenReturn(false);
        when(refreshTokenRepository.findByUsuarioIdAndRevokedFalse(10L)).thenReturn(Collections.emptyList());

        authService.cerrarSesion("Bearer " + token);

        verify(revokedTokenRepository).save(any());
    }
}
