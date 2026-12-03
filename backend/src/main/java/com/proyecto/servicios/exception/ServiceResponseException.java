package com.proyecto.servicios.exception;

import org.springframework.http.HttpStatus;

public class ServiceResponseException extends ExternalServiceException {

    private final int rawStatusCode;

    public ServiceResponseException(String message, int rawStatusCode) {
        super(message, resolverStatus(rawStatusCode));
        this.rawStatusCode = rawStatusCode;
    }

    public ServiceResponseException(String message, Throwable cause, int rawStatusCode) {
        super(message, cause, resolverStatus(rawStatusCode));
        this.rawStatusCode = rawStatusCode;
    }

    public int getRawStatusCode() {
        return rawStatusCode;
    }

    private static HttpStatus resolverStatus(int code) {
        HttpStatus resolved = HttpStatus.resolve(code);
        return resolved != null ? resolved : HttpStatus.BAD_GATEWAY;
    }
}
