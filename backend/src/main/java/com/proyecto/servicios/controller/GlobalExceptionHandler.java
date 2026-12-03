package com.proyecto.servicios.controller;

import com.proyecto.servicios.exception.AccessDeniedException;
import com.proyecto.servicios.exception.AccountLockedException;
import com.proyecto.servicios.exception.BusinessException;
import com.proyecto.servicios.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.exception.ConflictException;
import com.proyecto.servicios.exception.ExternalServiceException;
import com.proyecto.servicios.exception.OperationLimitExceededException;
import com.proyecto.servicios.exception.SaldoInsuficienteException;
import com.proyecto.servicios.exception.ServiceAuthenticationException;
import com.proyecto.servicios.exception.ServiceCommunicationException;
import com.proyecto.servicios.exception.ServiceResponseException;
import com.proyecto.servicios.exception.ServiceTimeoutException;
import com.proyecto.servicios.exception.TransaccionDuplicadaException;
import com.proyecto.servicios.exception.TransaccionNoEncontradaException;
import com.proyecto.servicios.exception.UnauthorizedException;
import com.proyecto.servicios.model.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");

    // =========================================================================
    // EXCEPCIONES DE SEGURIDAD, DOMINIO Y REGLAS DE NEGOCIO
    // =========================================================================

    @ExceptionHandler(AccountLockedException.class)
    public ResponseEntity<Map<String, Object>> handleAccountLocked(AccountLockedException ex) {
        log.warn("Cuenta bloqueada (423): {}", ex.getMessage());
        return construirRespuestaNegocio(HttpStatus.LOCKED, "ACCOUNT_LOCKED", ex.getMessage());
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<Map<String, Object>> handleUnauthorized(UnauthorizedException ex) {
        log.warn("Acceso no autorizado: {}", ex.getMessage());
        return construirRespuestaNegocio(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", ex.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDenied(AccessDeniedException ex) {
        log.warn("Acceso denegado (anti-IDOR 403): {}", ex.getMessage());
        return construirRespuestaNegocio(HttpStatus.FORBIDDEN, "ACCESS_DENIED", ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(ConflictException ex) {
        log.warn("Conflicto de unicidad (409): {}", ex.getMessage());
        return construirRespuestaNegocio(HttpStatus.CONFLICT, ex.getCodigo(), ex.getMessage());
    }

    @ExceptionHandler(ClienteNoEncontradoException.class)
    public ResponseEntity<Map<String, Object>> handleClienteNoEncontrado(ClienteNoEncontradoException ex) {
        log.warn("Recurso de cliente/cuenta no encontrado: {}", ex.getMessage());
        return construirRespuestaNegocio(HttpStatus.NOT_FOUND, "RECURSO_NO_ENCONTRADO", ex.getMessage());
    }

    @ExceptionHandler(TransaccionNoEncontradaException.class)
    public ResponseEntity<Map<String, Object>> handleTransaccionNoEncontrada(TransaccionNoEncontradaException ex) {
        log.warn("Transacción no encontrada: {}", ex.getMessage());
        return construirRespuestaNegocio(HttpStatus.NOT_FOUND, "TRANSACCION_NO_ENCONTRADA", ex.getMessage());
    }

    @ExceptionHandler(TransaccionDuplicadaException.class)
    public ResponseEntity<Map<String, Object>> handleTransaccionDuplicada(TransaccionDuplicadaException ex) {
        log.warn("Conflicto de idempotencia: {}", ex.getMessage());
        return construirRespuestaNegocio(HttpStatus.CONFLICT, "TRANSACCION_DUPLICADA", ex.getMessage());
    }

    @ExceptionHandler(SaldoInsuficienteException.class)
    public ResponseEntity<Map<String, Object>> handleSaldoInsuficiente(SaldoInsuficienteException ex) {
        log.warn("Saldo insuficiente: {}", ex.getMessage());
        return construirRespuestaNegocio(HttpStatus.UNPROCESSABLE_ENTITY, "SALDO_INSUFICIENTE", ex.getMessage());
    }

    @ExceptionHandler(OperationLimitExceededException.class)
    public ResponseEntity<Map<String, Object>> handleOperationLimit(OperationLimitExceededException ex) {
        log.warn("Límite de monto de operación excedido: {}", ex.getMessage());
        return construirRespuestaNegocio(HttpStatus.UNPROCESSABLE_ENTITY, "OPERATION_LIMIT_EXCEEDED", ex.getMessage());
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Map<String, Object>> handleBusiness(BusinessException ex) {
        log.warn("Violación de regla de negocio: {}", ex.getMessage());
        return construirRespuestaNegocio(HttpStatus.BAD_REQUEST, "REGLA_NEGOCIO", ex.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleStrictJson(HttpMessageNotReadableException ex) {
        log.warn("JSON estricto rechazado: {}", ex.getMessage());
        return construirRespuestaNegocio(
                HttpStatus.BAD_REQUEST,
                "JSON_INVALIDO",
                "Formato JSON inválido, tipo de dato incorrecto o campo no permitido en la solicitud."
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationErrors(MethodArgumentNotValidException ex) {
        log.warn("Error de validación en campos de entrada");
        Map<String, String> errores = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> errores.put(error.getField(), error.getDefaultMessage()));

        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now(ZONA_MEXICO));
        body.put("status", HttpStatus.BAD_REQUEST.value());
        body.put("codigo", "DATOS_INVALIDOS");
        body.put("error", "Error de Validación");
        body.put("detalles", errores);

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    // =========================================================================
    // EXCEPCIONES DE INTEGRACIÓN CON SERVICIOS EXTERNOS (GESTOPAGO)
    // =========================================================================

    @ExceptionHandler(ServiceAuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException(ServiceAuthenticationException ex) {
        log.error("Error de autenticación externa: {}", ex.getMessage());
        return construirErrorExterno(HttpStatus.UNAUTHORIZED,
                "Fallo de autenticación con el servicio externo", ex.getMessage());
    }

    @ExceptionHandler(ServiceTimeoutException.class)
    public ResponseEntity<ErrorResponse> handleTimeoutException(ServiceTimeoutException ex) {
        log.error("Timeout en servicio externo: {}", ex.getMessage());
        return construirErrorExterno(HttpStatus.GATEWAY_TIMEOUT,
                "Tiempo de espera agotado al consultar el servicio externo", ex.getMessage());
    }

    @ExceptionHandler(ServiceCommunicationException.class)
    public ResponseEntity<ErrorResponse> handleCommunicationException(ServiceCommunicationException ex) {
        log.error("Error de comunicación externa: {}", ex.getMessage());
        return construirErrorExterno(HttpStatus.SERVICE_UNAVAILABLE,
                "Servicio externo no disponible temporalmente", ex.getMessage());
    }

    @ExceptionHandler(ServiceResponseException.class)
    public ResponseEntity<ErrorResponse> handleResponseException(ServiceResponseException ex) {
        log.error("Respuesta no exitosa del servicio externo: rawStatus={}, detalle={}",
                ex.getRawStatusCode(), ex.getMessage());
        return construirErrorExterno(HttpStatus.BAD_GATEWAY,
                "Respuesta no exitosa del servicio externo", ex.getMessage());
    }

    @ExceptionHandler(ExternalServiceException.class)
    public ResponseEntity<ErrorResponse> handleExternalServiceException(ExternalServiceException ex) {
        log.error("Error general de integración externa: {}", ex.getMessage());
        HttpStatus status = ex.getHttpStatus() != null ? ex.getHttpStatus() : HttpStatus.INTERNAL_SERVER_ERROR;
        return construirErrorExterno(status,
                "Error al procesar la integración con el servicio externo", ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnhandledException(Exception ex) {
        log.error("Error interno no controlado: {}", ex.getMessage(), ex);
        return construirErrorExterno(HttpStatus.INTERNAL_SERVER_ERROR,
                "Error interno del servidor", "Ocurrió un error inesperado al procesar la solicitud");
    }

    private ResponseEntity<Map<String, Object>> construirRespuestaNegocio(HttpStatus status, String codigo, String message) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now(ZONA_MEXICO));
        body.put("status", status.value());
        body.put("codigo", codigo);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }

    private ResponseEntity<ErrorResponse> construirErrorExterno(HttpStatus status, String mensaje, String detalle) {
        ErrorResponse error = ErrorResponse.builder()
                .codigo(status.value())
                .mensaje(mensaje)
                .detalle(detalle)
                .timestamp(LocalDateTime.now(ZONA_MEXICO))
                .build();
        return ResponseEntity.status(status).body(error);
    }
}
