package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.auth.RevokedToken;
import com.proyecto.servicios.entity.auth.Usuario;
import com.proyecto.servicios.exception.UnauthorizedException;
import com.proyecto.servicios.repositorys.auth.RevokedTokenRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.HexFormat;

@Service
@Slf4j
public class JwtService {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");
    private static final String BEARER_PREFIX = "Bearer ";

    private final SecretKey secretKey;
    private final long expirationMs;
    private final long refreshExpirationMs;
    private final RevokedTokenRepository revokedTokenRepository;

    public JwtService(String secret, long expirationMs, RevokedTokenRepository revokedTokenRepository) {
        this(secret, expirationMs, 86400000L, revokedTokenRepository);
    }

    @Autowired
    public JwtService(
            @Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.expiration-ms:300000}") long expirationMs,
            @Value("${app.jwt.refresh-expiration-ms:86400000}") long refreshExpirationMs,
            RevokedTokenRepository revokedTokenRepository
    ) {
        if (secret == null || secret.trim().length() < 32) {
            byte[] randomBytes = new byte[48];
            new SecureRandom().nextBytes(randomBytes);
            this.secretKey = Keys.hmacShaKeyFor(randomBytes);
            log.warn("APP_JWT_SECRET no configurado o menor a 32 bytes; usando clave efímera segura para esta instancia.");
        } else {
            this.secretKey = Keys.hmacShaKeyFor(secret.trim().getBytes(StandardCharsets.UTF_8));
        }
        this.expirationMs = expirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
        this.revokedTokenRepository = revokedTokenRepository;
    }

    public String generarToken(Usuario usuario) {
        Date ahora = new Date();
        Date expiracion = new Date(ahora.getTime() + expirationMs);

        return Jwts.builder()
                .setSubject(usuario.getUsername())
                .claim("usuarioId", usuario.getId())
                .claim("clienteId", usuario.getCliente().getId())
                .claim("correo", usuario.getCorreoElectronico())
                .setIssuedAt(ahora)
                .setExpiration(expiracion)
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public Claims validarYExtraerClaims(String authorizationHeader) {
        String token = extraerTokenLimpio(authorizationHeader);
        if (revokedTokenRepository.existsByTokenHash(sha256(token))) {
            throw new UnauthorizedException("La sesión ha sido cerrada. Inicie sesión nuevamente.");
        }

        try {
            return Jwts.parserBuilder()
                    .setSigningKey(secretKey)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (JwtException | IllegalArgumentException ex) {
            log.warn("Token JWT inválido o expirado: {}", ex.getMessage());
            throw new UnauthorizedException("Sesión inválida o expirada. Inicie sesión nuevamente.");
        }
    }

    public void revocarToken(String authorizationHeader) {
        String token = extraerTokenLimpio(authorizationHeader);
        String hash = sha256(token);
        if (revokedTokenRepository.existsByTokenHash(hash)) {
            return;
        }

        LocalDateTime fechaExp;
        try {
            Date exp = Jwts.parserBuilder()
                    .setSigningKey(secretKey)
                    .build()
                    .parseClaimsJws(token)
                    .getBody()
                    .getExpiration();
            fechaExp = LocalDateTime.ofInstant(exp.toInstant(), ZONA_MEXICO);
        } catch (JwtException ex) {
            fechaExp = LocalDateTime.now(ZONA_MEXICO);
        }

        revokedTokenRepository.save(RevokedToken.builder()
                .tokenHash(hash)
                .fechaExpiracion(fechaExp)
                .build());
    }

    public String generarTokenValidacionReferencia(String idServicio, String idProducto, String referencia) {
        Date ahora = new Date();
        // TTL 300 segundos (5 minutos)
        Date expiracion = new Date(ahora.getTime() + 300_000L);
        return Jwts.builder()
                .setSubject("REF_VALIDADA")
                .claim("idServicio", idServicio)
                .claim("idProducto", idProducto)
                .claim("referencia", referencia)
                .setIssuedAt(ahora)
                .setExpiration(expiracion)
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public long getExpirationSeconds() {
        return expirationMs / 1000L;
    }

    public long getRefreshExpirationSeconds() {
        return refreshExpirationMs / 1000L;
    }

    public String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Algoritmo SHA-256 no disponible", e);
        }
    }

    private String extraerTokenLimpio(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw new UnauthorizedException("Se requiere token de autenticación (Authorization: Bearer <token>).");
        }
        String trimmed = authorizationHeader.trim();
        if (trimmed.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            String token = trimmed.substring(BEARER_PREFIX.length()).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }
        throw new UnauthorizedException("Formato de cabecera Authorization inválido. Use 'Bearer <token>'.");
    }
}
