package com.proyecto.servicios.model.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuthResponse {

    private Boolean requiresTwoFactor;
    private String challengeToken;
    private String totpSecret;
    private String totpUri;
    private Boolean totpEnabled;

    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private Long expiresInSeconds;
    private String mensaje;
    private UserProfileResponse usuario;
}
