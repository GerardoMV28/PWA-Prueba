package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.auth.AuthChallenge;
import com.proyecto.servicios.entity.auth.ConfirmationToken;
import com.proyecto.servicios.entity.auth.RefreshToken;
import com.proyecto.servicios.entity.auth.Usuario;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.onboarding.Domicilio;
import com.proyecto.servicios.exception.AccountLockedException;
import com.proyecto.servicios.exception.ConflictException;
import com.proyecto.servicios.exception.UnauthorizedException;
import com.proyecto.servicios.model.auth.AuthResponse;
import com.proyecto.servicios.model.auth.Confirm2FaRequest;
import com.proyecto.servicios.model.auth.ConfirmationTokenResponse;
import com.proyecto.servicios.model.auth.LoginRequest;
import com.proyecto.servicios.model.auth.RefreshTokenRequest;
import com.proyecto.servicios.model.auth.RegisterRequest;
import com.proyecto.servicios.model.auth.UserProfileResponse;
import com.proyecto.servicios.model.auth.Verify2FaRequest;
import com.proyecto.servicios.model.onboarding.DomicilioDTO;
import com.proyecto.servicios.repositorys.auth.AuthChallengeRepository;
import com.proyecto.servicios.repositorys.auth.ConfirmationTokenRepository;
import com.proyecto.servicios.repositorys.auth.RefreshTokenRepository;
import com.proyecto.servicios.repositorys.auth.UsuarioRepository;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.service.AuthService;
import com.proyecto.servicios.service.ClienteService;
import com.proyecto.servicios.service.JwtService;
import com.proyecto.servicios.service.TotpService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCK_MINUTES = 15L;
    private static final long CHALLENGE_TTL_MINUTES = 5L;
    private static final long CONFIRMATION_TTL_SECONDS = 120L;
    private static final String ISSUER_NAME = "GestoPago";

    private final UsuarioRepository usuarioRepository;
    private final ClienteService clienteService;
    private final CuentaRepository cuentaRepository;
    private final JwtService jwtService;
    private final TotpService totpService;
    private final AuthChallengeRepository authChallengeRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final ConfirmationTokenRepository confirmationTokenRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    @Transactional
    public AuthResponse registrar(RegisterRequest request) {
        String username = request.getUsername().trim().toLowerCase();
        String correo = request.getCliente().getCorreoElectronico().trim().toLowerCase();

        if (usuarioRepository.existsByUsernameIgnoreCase(username)) {
            throw new ConflictException("USUARIO_DUPLICADO", "El nombre de usuario '" + username + "' ya está en uso.");
        }
        if (usuarioRepository.existsByCorreoElectronicoIgnoreCase(correo)) {
            throw new ConflictException("CORREO_DUPLICADO", "El correo electrónico ya tiene una cuenta de acceso registrada.");
        }

        request.getCliente().setCorreoElectronico(correo);
        Cliente cliente = clienteService.registrarCliente(request.getCliente());

        String totpSecret = totpService.generarSecretoBase32();
        Usuario usuario = Usuario.builder()
                .cliente(cliente)
                .username(username)
                .correoElectronico(correo)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .totpSecret(totpSecret)
                .totpEnabled(Boolean.FALSE)
                .failedAttempts(0)
                .activo(Boolean.TRUE)
                .build();

        Usuario guardado = usuarioRepository.save(usuario);
        String challengeRaw = crearReto2Fa(guardado);
        String totpUri = totpService.construirOtpAuthUri(ISSUER_NAME, correo, totpSecret);

        log.info("Usuario '{}' registrado correctamente con secreto TOTP Google Authenticator (clienteId={})",
                username, cliente.getId());

        return AuthResponse.builder()
                .requiresTwoFactor(Boolean.TRUE)
                .challengeToken(challengeRaw)
                .totpSecret(totpSecret)
                .totpUri(totpUri)
                .totpEnabled(Boolean.FALSE)
                .mensaje("Cuenta creada con saldo inicial de $1,000.00. Escanea el código QR en Google Authenticator e ingresa el código de 6 dígitos para activar 2FA.")
                .usuario(construirPerfil(guardado))
                .build();
    }

    @Override
    @Transactional(noRollbackFor = {UnauthorizedException.class, AccountLockedException.class})
    public AuthResponse iniciarSesion(LoginRequest request) {
        String identificador = request.getIdentificador().trim();

        Optional<Usuario> usuarioOpt = identificador.contains("@")
                ? usuarioRepository.findByCorreoElectronicoIgnoreCase(identificador)
                : usuarioRepository.findByUsernameIgnoreCase(identificador);

        Usuario usuario = usuarioOpt
                .orElseThrow(() -> new UnauthorizedException("Correo/usuario o contraseña incorrectos."));

        verificarCuentaActivaYNoBloqueada(usuario);

        if (!passwordEncoder.matches(request.getPassword(), usuario.getPasswordHash())) {
            registrarIntentoFallido(usuario);
            throw new UnauthorizedException("Correo/usuario o contraseña incorrectos.");
        }

        // Asegurar secreto TOTP para cuentas creadas antes de V6
        if (usuario.getTotpSecret() == null || usuario.getTotpSecret().isBlank()) {
            usuario.setTotpSecret(totpService.generarSecretoBase32());
            usuario.setTotpEnabled(Boolean.FALSE);
            usuarioRepository.save(usuario);
        }

        String challengeRaw = crearReto2Fa(usuario);
        boolean yaConfigurado = Boolean.TRUE.equals(usuario.getTotpEnabled());
        String totpUri = yaConfigurado
                ? null
                : totpService.construirOtpAuthUri(ISSUER_NAME, usuario.getCorreoElectronico(), usuario.getTotpSecret());

        log.info("Credenciales válidas para '{}'. Esperando código 2FA de Google Authenticator.", usuario.getUsername());

        return AuthResponse.builder()
                .requiresTwoFactor(Boolean.TRUE)
                .challengeToken(challengeRaw)
                .totpEnabled(yaConfigurado)
                .totpSecret(yaConfigurado ? null : usuario.getTotpSecret())
                .totpUri(totpUri)
                .mensaje(yaConfigurado
                        ? "Ingresa el código de 6 dígitos de Google Authenticator para iniciar sesión."
                        : "Escanea el código QR en Google Authenticator e ingresa el código de 6 dígitos para activar 2FA.")
                .build();
    }

    @Override
    @Transactional(noRollbackFor = {UnauthorizedException.class, AccountLockedException.class})
    public AuthResponse verificarSegundoFactor(Verify2FaRequest request) {
        String hash = jwtService.sha256(request.getChallengeToken().trim());
        AuthChallenge challenge = authChallengeRepository.findByChallengeHash(hash)
                .orElseThrow(() -> new UnauthorizedException("El reto de verificación 2FA es inválido o expiró."));

        LocalDateTime ahora = LocalDateTime.now(ZONA_MEXICO);
        if (Boolean.TRUE.equals(challenge.getUsado()) || challenge.getFechaExpiracion().isBefore(ahora)) {
            throw new UnauthorizedException("El reto de verificación 2FA ya fue utilizado o expiró. Inicia sesión nuevamente.");
        }

        Usuario usuario = challenge.getUsuario();
        verificarCuentaActivaYNoBloqueada(usuario);

        if (challenge.getIntentos() >= MAX_FAILED_ATTEMPTS) {
            challenge.setUsado(Boolean.TRUE);
            authChallengeRepository.save(challenge);
            throw new AccountLockedException("Se superó el máximo de 5 intentos para este reto 2FA.");
        }

        if (!totpService.verificarCodigo(usuario.getTotpSecret(), request.getTotpCode())) {
            challenge.setIntentos(challenge.getIntentos() + 1);
            if (challenge.getIntentos() >= MAX_FAILED_ATTEMPTS) {
                challenge.setUsado(Boolean.TRUE);
            }
            authChallengeRepository.save(challenge);
            registrarIntentoFallido(usuario);
            throw new UnauthorizedException("Código de Google Authenticator incorrecto.");
        }

        challenge.setUsado(Boolean.TRUE);
        authChallengeRepository.save(challenge);

        usuario.setFailedAttempts(0);
        usuario.setLockedUntil(null);
        usuario.setTotpEnabled(Boolean.TRUE);
        usuarioRepository.save(usuario);

        return emitirParDeTokens(usuario, "Inicio de sesión verificado con Google Authenticator.");
    }

    @Override
    @Transactional
    public AuthResponse refrescarToken(RefreshTokenRequest request) {
        String hash = jwtService.sha256(request.getRefreshToken().trim());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException("Refresh token inválido."));

        LocalDateTime ahora = LocalDateTime.now(ZONA_MEXICO);
        if (Boolean.TRUE.equals(stored.getRevoked()) || stored.getFechaExpiracion().isBefore(ahora)) {
            throw new UnauthorizedException("El refresh token expiró o fue revocado. Inicia sesión nuevamente.");
        }

        // Rotación: revoca el refresh token anterior y emite un nuevo par
        stored.setRevoked(Boolean.TRUE);
        refreshTokenRepository.save(stored);

        Usuario usuario = stored.getUsuario();
        verificarCuentaActivaYNoBloqueada(usuario);
        return emitirParDeTokens(usuario, "Sesión renovada correctamente.");
    }

    @Override
    @Transactional(noRollbackFor = {UnauthorizedException.class, AccountLockedException.class})
    public ConfirmationTokenResponse confirmarPagoCon2Fa(String authorizationHeader, Confirm2FaRequest request) {
        Long usuarioId = resolverUsuarioIdAutenticado(authorizationHeader);
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new UnauthorizedException("Usuario no encontrado."));

        verificarCuentaActivaYNoBloqueada(usuario);

        if (!totpService.verificarCodigo(usuario.getTotpSecret(), request.getTotpCode())) {
            registrarIntentoFallido(usuario);
            throw new UnauthorizedException("Código de Google Authenticator inválido para autorizar el pago.");
        }

        usuario.setFailedAttempts(0);
        usuarioRepository.save(usuario);

        String rawToken = UUID.randomUUID() + "-" + UUID.randomUUID();
        LocalDateTime expiracion = LocalDateTime.now(ZONA_MEXICO).plusSeconds(CONFIRMATION_TTL_SECONDS);
        confirmationTokenRepository.save(ConfirmationToken.builder()
                .usuario(usuario)
                .tokenHash(jwtService.sha256(rawToken))
                .usado(Boolean.FALSE)
                .fechaExpiracion(expiracion)
                .build());

        return ConfirmationTokenResponse.builder()
                .confirmationToken(rawToken)
                .expiresInSeconds(CONFIRMATION_TTL_SECONDS)
                .mensaje("Confirmación 2FA aprobada. Token válido por 120 segundos para un solo pago.")
                .build();
    }

    @Override
    @Transactional
    public void validarYConsumirConfirmationToken(Long usuarioId, String confirmationToken) {
        if (confirmationToken == null || confirmationToken.isBlank()) {
            throw new UnauthorizedException("Se requiere confirmación fuerte de Google Authenticator (X-Confirmation-Token) antes de pagar.");
        }
        String hash = jwtService.sha256(confirmationToken.trim());
        ConfirmationToken stored = confirmationTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException("Token de confirmación de pago inválido."));

        LocalDateTime ahora = LocalDateTime.now(ZONA_MEXICO);
        if (!stored.getUsuario().getId().equals(usuarioId)) {
            throw new UnauthorizedException("El token de confirmación no pertenece al usuario autenticado.");
        }
        if (Boolean.TRUE.equals(stored.getUsado()) || stored.getFechaExpiracion().isBefore(ahora)) {
            throw new UnauthorizedException("El token de confirmación de pago expiró o ya fue utilizado. Ingresa un nuevo código de Google Authenticator.");
        }

        stored.setUsado(Boolean.TRUE);
        confirmationTokenRepository.save(stored);
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileResponse obtenerPerfilActual(String authorizationHeader) {
        Long usuarioId = resolverUsuarioIdAutenticado(authorizationHeader);
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new UnauthorizedException("Usuario no encontrado para la sesión actual."));
        return construirPerfil(usuario);
    }

    @Override
    @Transactional
    public void cerrarSesion(String authorizationHeader) {
        Long usuarioId = resolverUsuarioIdAutenticado(authorizationHeader);
        jwtService.revocarToken(authorizationHeader);

        List<RefreshToken> activos = refreshTokenRepository.findByUsuarioIdAndRevokedFalse(usuarioId);
        for (RefreshToken rt : activos) {
            rt.setRevoked(Boolean.TRUE);
        }
        refreshTokenRepository.saveAll(activos);
        log.info("Sesión cerrada y tokens revocados para usuarioId={}", usuarioId);
    }

    @Override
    public Long resolverClienteIdAutenticado(String authorizationHeader) {
        Claims claims = jwtService.validarYExtraerClaims(authorizationHeader);
        Number clienteId = claims.get("clienteId", Number.class);
        if (clienteId == null) {
            throw new UnauthorizedException("Token de sesión inválido.");
        }
        return clienteId.longValue();
    }

    @Override
    public Long resolverUsuarioIdAutenticado(String authorizationHeader) {
        Claims claims = jwtService.validarYExtraerClaims(authorizationHeader);
        Number usuarioId = claims.get("usuarioId", Number.class);
        if (usuarioId == null) {
            throw new UnauthorizedException("Token de sesión inválido.");
        }
        return usuarioId.longValue();
    }

    private void verificarCuentaActivaYNoBloqueada(Usuario usuario) {
        if (!Boolean.TRUE.equals(usuario.getActivo())
                || usuario.getCliente() == null
                || !Boolean.TRUE.equals(usuario.getCliente().getActivo())) {
            throw new UnauthorizedException("La cuenta de usuario se encuentra inactiva.");
        }
        LocalDateTime ahora = LocalDateTime.now(ZONA_MEXICO);
        if (usuario.getLockedUntil() != null && usuario.getLockedUntil().isAfter(ahora)) {
            throw new AccountLockedException("Cuenta bloqueada temporalmente por exceder 5 intentos fallidos. Intenta nuevamente más tarde.");
        }
        if (usuario.getLockedUntil() != null && !usuario.getLockedUntil().isAfter(ahora)) {
            usuario.setLockedUntil(null);
            usuario.setFailedAttempts(0);
            usuarioRepository.save(usuario);
        }
    }

    private void registrarIntentoFallido(Usuario usuario) {
        int intentos = (usuario.getFailedAttempts() == null ? 0 : usuario.getFailedAttempts()) + 1;
        usuario.setFailedAttempts(intentos);
        if (intentos >= MAX_FAILED_ATTEMPTS) {
            usuario.setLockedUntil(LocalDateTime.now(ZONA_MEXICO).plusMinutes(LOCK_MINUTES));
            usuarioRepository.save(usuario);
            log.warn("Cuenta '{}' bloqueada por {} minutos tras {} intentos fallidos",
                    usuario.getUsername(), LOCK_MINUTES, intentos);
            throw new AccountLockedException("Cuenta bloqueada por 5 intentos fallidos consecutivos (ACCOUNT_LOCKED). Intenta en 15 minutos.");
        }
        usuarioRepository.save(usuario);
    }

    private String crearReto2Fa(Usuario usuario) {
        String rawChallenge = UUID.randomUUID() + "-" + UUID.randomUUID();
        LocalDateTime exp = LocalDateTime.now(ZONA_MEXICO).plusMinutes(CHALLENGE_TTL_MINUTES);
        authChallengeRepository.save(AuthChallenge.builder()
                .usuario(usuario)
                .challengeHash(jwtService.sha256(rawChallenge))
                .intentos(0)
                .usado(Boolean.FALSE)
                .fechaExpiracion(exp)
                .build());
        return rawChallenge;
    }

    private AuthResponse emitirParDeTokens(Usuario usuario, String mensaje) {
        String accessToken = jwtService.generarToken(usuario);
        String rawRefresh = UUID.randomUUID() + "-" + UUID.randomUUID();
        LocalDateTime expRefresh = LocalDateTime.now(ZONA_MEXICO).plusSeconds(jwtService.getRefreshExpirationSeconds());

        refreshTokenRepository.save(RefreshToken.builder()
                .usuario(usuario)
                .tokenHash(jwtService.sha256(rawRefresh))
                .revoked(Boolean.FALSE)
                .fechaExpiracion(expRefresh)
                .build());

        return AuthResponse.builder()
                .requiresTwoFactor(Boolean.FALSE)
                .totpEnabled(Boolean.TRUE)
                .accessToken(accessToken)
                .refreshToken(rawRefresh)
                .tokenType("Bearer")
                .expiresInSeconds(jwtService.getExpirationSeconds())
                .mensaje(mensaje)
                .usuario(construirPerfil(usuario))
                .build();
    }

    private UserProfileResponse construirPerfil(Usuario usuario) {
        Cliente c = usuario.getCliente();
        Optional<Cuenta> cuentaOpt = cuentaRepository.findByClienteId(c.getId());

        StringBuilder nombreCompleto = new StringBuilder(c.getNombre());
        if (c.getSegundoNombre() != null && !c.getSegundoNombre().isBlank()) {
            nombreCompleto.append(' ').append(c.getSegundoNombre());
        }
        nombreCompleto.append(' ').append(c.getApellidoPaterno());
        if (c.getApellidoMaterno() != null && !c.getApellidoMaterno().isBlank()) {
            nombreCompleto.append(' ').append(c.getApellidoMaterno());
        }

        Domicilio d = c.getDomicilio();
        DomicilioDTO domDto = d == null ? null : DomicilioDTO.builder()
                .calle(d.getCalle())
                .numeroExterior(d.getNumeroExterior())
                .numeroInterior(d.getNumeroInterior())
                .colonia(d.getColonia())
                .municipio(d.getMunicipio())
                .estado(d.getEstado())
                .codigoPostal(d.getCodigoPostal())
                .pais(d.getPais())
                .build();

        return UserProfileResponse.builder()
                .usuarioId(usuario.getId())
                .clienteId(c.getId())
                .username(usuario.getUsername())
                .correoElectronico(usuario.getCorreoElectronico())
                .nombre(c.getNombre())
                .segundoNombre(c.getSegundoNombre())
                .apellidoPaterno(c.getApellidoPaterno())
                .apellidoMaterno(c.getApellidoMaterno())
                .nombreCompleto(nombreCompleto.toString().trim())
                .fechaNacimiento(c.getFechaNacimiento())
                .curp(c.getCurp())
                .rfc(c.getRfc())
                .sexo(c.getSexo())
                .nacionalidad(c.getNacionalidad())
                .estadoCivil(c.getEstadoCivil())
                .entidadNacimiento(c.getEntidadNacimiento())
                .claveEntidad(c.getClaveEntidad())
                .idGenero(c.getIdGenero())
                .idNacionalidad(c.getIdNacionalidad())
                .idEstadoCivil(c.getIdEstadoCivil())
                .idProfesion(c.getIdProfesion())
                .idMontoOperacion(c.getIdMontoOperacion())
                .montoOperacionMax(c.getMontoOperacionMax())
                .telefonoMovil(c.getTelefonoMovil())
                .telefonoAlternativo(c.getTelefonoAlternativo())
                .ocupacion(c.getOcupacion())
                .empresa(c.getEmpresa())
                .ingresoMensual(c.getIngresoMensual())
                .domicilio(domDto)
                .numeroCuenta(cuentaOpt.map(Cuenta::getNumeroCuenta).orElse(null))
                .saldoDisponible(cuentaOpt.map(Cuenta::getSaldo).orElse(null))
                .estatusCuenta(cuentaOpt.map(Cuenta::getEstatus).orElse(null))
                .totpEnabled(usuario.getTotpEnabled())
                .build();
    }
}
