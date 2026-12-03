package com.proyecto.servicios.service;

import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/**
 * Implementación estándar RFC 6238 (TOTP) compatible con Google Authenticator.
 * 6 dígitos, HMAC-SHA1, ventana de 30 segundos, tolerancia de ±1 paso.
 */
@Service
public class TotpService {

    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int SECRET_BYTES = 20;
    private static final int TIME_STEP_SECONDS = 30;
    private static final int CODE_DIGITS = 6;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public String generarSecretoBase32() {
        byte[] buffer = new byte[SECRET_BYTES];
        SECURE_RANDOM.nextBytes(buffer);
        return encodeBase32(buffer);
    }

    public String construirOtpAuthUri(String issuer, String accountEmail, String secretBase32) {
        String encodedIssuer = URLEncoder.encode(issuer, StandardCharsets.UTF_8).replace("+", "%20");
        String encodedAccount = URLEncoder.encode(accountEmail, StandardCharsets.UTF_8).replace("+", "%20");
        return "otpauth://totp/" + encodedIssuer + ":" + encodedAccount
                + "?secret=" + secretBase32
                + "&issuer=" + encodedIssuer
                + "&algorithm=SHA1&digits=" + CODE_DIGITS
                + "&period=" + TIME_STEP_SECONDS;
    }

    public boolean verificarCodigo(String secretBase32, String codigoIngresado) {
        if (secretBase32 == null || secretBase32.isBlank() || codigoIngresado == null) {
            return false;
        }
        String limpio = codigoIngresado.trim();
        if (!limpio.matches("^[0-9]{6}$")) {
            return false;
        }
        long currentBucket = System.currentTimeMillis() / 1000L / TIME_STEP_SECONDS;
        for (long offset = -1; offset <= 1; offset++) {
            String esperado = generarCodigoParaBucket(secretBase32, currentBucket + offset);
            if (esperado.equals(limpio)) {
                return true;
            }
        }
        return false;
    }

    public String generarCodigoActual(String secretBase32) {
        long currentBucket = System.currentTimeMillis() / 1000L / TIME_STEP_SECONDS;
        return generarCodigoParaBucket(secretBase32, currentBucket);
    }

    private String generarCodigoParaBucket(String secretBase32, long bucket) {
        try {
            byte[] key = decodeBase32(secretBase32);
            byte[] data = ByteBuffer.allocate(8).putLong(bucket).array();
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(data);

            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);
            int otp = binary % 1_000_000;
            return String.format("%06d", otp);
        } catch (Exception e) {
            throw new IllegalStateException("Error generando código TOTP", e);
        }
    }

    private String encodeBase32(byte[] data) {
        StringBuilder sb = new StringBuilder();
        int buffer = 0;
        int bitsLeft = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                int index = (buffer >> (bitsLeft - 5)) & 0x1F;
                sb.append(BASE32_ALPHABET.charAt(index));
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            int index = (buffer << (5 - bitsLeft)) & 0x1F;
            sb.append(BASE32_ALPHABET.charAt(index));
        }
        return sb.toString();
    }

    private byte[] decodeBase32(String base32) {
        String normalized = base32.trim().toUpperCase().replaceAll("[^A-Z2-7]", "");
        byte[] result = new byte[normalized.length() * 5 / 8];
        int buffer = 0;
        int bitsLeft = 0;
        int count = 0;
        for (char c : normalized.toCharArray()) {
            int val = BASE32_ALPHABET.indexOf(c);
            if (val < 0) continue;
            buffer = (buffer << 5) | val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                result[count++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return result;
    }
}
