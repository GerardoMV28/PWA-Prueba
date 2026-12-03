package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoTxClient;
import com.proyecto.servicios.entity.gestopago.GestoPagoToken;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.transaccion.EstatusTransaccion;
import com.proyecto.servicios.entity.transaccion.Transaccion;
import com.proyecto.servicios.exception.BusinessException;
import com.proyecto.servicios.exception.OperationLimitExceededException;
import com.proyecto.servicios.exception.SaldoInsuficienteException;
import com.proyecto.servicios.exception.ServiceAuthenticationException;
import com.proyecto.servicios.exception.ServiceCommunicationException;
import com.proyecto.servicios.exception.ServiceResponseException;
import com.proyecto.servicios.exception.ServiceTimeoutException;
import com.proyecto.servicios.exception.TransaccionDuplicadaException;
import com.proyecto.servicios.exception.TransaccionNoEncontradaException;
import com.proyecto.servicios.exception.UnauthorizedException;
import com.proyecto.servicios.model.producto.ProductoDTO;
import com.proyecto.servicios.model.producto.ProductoListResponse;
import com.proyecto.servicios.model.transaccion.ConciliarTransaccionRequest;
import com.proyecto.servicios.model.transaccion.GestoPagoTxRequest;
import com.proyecto.servicios.model.transaccion.GestoPagoTxResponse;
import com.proyecto.servicios.model.transaccion.PagarServicioRequest;
import com.proyecto.servicios.model.transaccion.TransaccionResponse;
import com.proyecto.servicios.model.transaccion.ValidarReferenciaRequest;
import com.proyecto.servicios.model.transaccion.ValidarReferenciaResponse;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.repositorys.transaccion.TransaccionRepository;
import com.proyecto.servicios.service.GestoPagoTokenService;
import com.proyecto.servicios.service.JwtService;
import com.proyecto.servicios.service.ProductoService;
import com.proyecto.servicios.service.TransaccionService;
import feign.RetryableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
public class TransaccionServiceImpl implements TransaccionService {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final BigDecimal MONTO_MAXIMO_CONTINGENCIA = new BigDecimal("50000.00");

    private final TransaccionRepository transaccionRepository;
    private final CuentaRepository cuentaRepository;
    private final ProductoService productoService;
    private final GestoPagoTxClient gestoPagoTxClient;
    private final GestoPagoTokenService gestoPagoTokenService;
    private final JwtService jwtService;

    @Value("${gestopago.tx.token:${gestopago.productos.token:}}")
    private String configuredToken;

    @Value("${gestopago.auth.id-distribuidor:83}")
    private Integer idDistribuidor;

    @Value("${gestopago.auth.codigo-dispositivo:GPS83-TPV-17}")
    private String codigoDispositivo;

    public TransaccionServiceImpl(
            TransaccionRepository transaccionRepository,
            CuentaRepository cuentaRepository,
            ProductoService productoService,
            GestoPagoTxClient gestoPagoTxClient,
            GestoPagoTokenService gestoPagoTokenService
    ) {
        this(transaccionRepository, cuentaRepository, productoService, gestoPagoTxClient, gestoPagoTokenService, null);
    }

    @Autowired
    public TransaccionServiceImpl(
            TransaccionRepository transaccionRepository,
            CuentaRepository cuentaRepository,
            ProductoService productoService,
            GestoPagoTxClient gestoPagoTxClient,
            GestoPagoTokenService gestoPagoTokenService,
            JwtService jwtService
    ) {
        this.transaccionRepository = transaccionRepository;
        this.cuentaRepository = cuentaRepository;
        this.productoService = productoService;
        this.gestoPagoTxClient = gestoPagoTxClient;
        this.gestoPagoTokenService = gestoPagoTokenService;
        this.jwtService = jwtService;
    }

    @Override
    public ValidarReferenciaResponse validarReferencia(ValidarReferenciaRequest request) {
        String idServicio = request.getIdServicio().trim();
        String idProducto = request.getIdProducto().trim();
        String referencia = request.getReferencia().trim();

        ProductoDTO productoCatalogo = buscarProductoEnCatalogoOpcional(idProducto).orElse(null);

        String categoria = productoCatalogo != null && productoCatalogo.getCategoria() != null
                ? productoCatalogo.getCategoria()
                : idServicio;
        String nombreProducto = productoCatalogo != null && productoCatalogo.getNombre() != null
                ? productoCatalogo.getNombre()
                : "Servicio " + idProducto;
        String logo = productoCatalogo != null ? productoCatalogo.getLogoUrl() : null;
        BigDecimal precio = productoCatalogo != null ? productoCatalogo.getPrecio() : null;
        boolean montoFijo = precio != null && precio.compareTo(BigDecimal.ZERO) > 0;

        if (productoCatalogo != null && Boolean.FALSE.equals(productoCatalogo.getActivo())) {
            return ValidarReferenciaResponse.builder()
                    .valida(false)
                    .mensaje("El servicio seleccionado se encuentra temporalmente inactivo en el catálogo.")
                    .idServicio(idServicio)
                    .idProducto(idProducto)
                    .nombreProducto(nombreProducto)
                    .categoria(categoria)
                    .logoProveedor(logo)
                    .build();
        }

        boolean esTelefonia = esServicioTelefonia(idServicio, categoria, nombreProducto);
        String formatoEsperado = esTelefonia
                ? "Número telefónico mexicano de exactamente 10 dígitos numéricos"
                : "Referencia de servicio de 6 a 30 caracteres alfanuméricos sin espacios";

        String errorFormato = validarFormatoReferencia(referencia, esTelefonia);
        if (errorFormato != null) {
            return ValidarReferenciaResponse.builder()
                    .valida(false)
                    .mensaje(errorFormato)
                    .idServicio(idServicio)
                    .idProducto(idProducto)
                    .nombreProducto(nombreProducto)
                    .categoria(categoria)
                    .logoProveedor(logo)
                    .formatoEsperado(formatoEsperado)
                    .build();
        }

        String validationToken = jwtService != null
                ? jwtService.generarTokenValidacionReferencia(idServicio, idProducto, referencia)
                : UUID.randomUUID().toString();

        return ValidarReferenciaResponse.builder()
                .valida(true)
                .mensaje("Referencia verificada correctamente. Puedes continuar con la confirmación del pago.")
                .idServicio(idServicio)
                .idProducto(idProducto)
                .nombreProducto(nombreProducto)
                .categoria(categoria)
                .logoProveedor(logo)
                .referenciaFormateada(referencia)
                .montoSugerido(precio)
                .montoFijo(montoFijo)
                .formatoEsperado(formatoEsperado)
                .validationToken(validationToken)
                .build();
    }

    @Override
    @Transactional
    public TransaccionResponse procesarPagoServicio(PagarServicioRequest request) {
        log.info("Iniciando pago de servicio: cuenta={}, clienteId={}, servicio={}, producto={}, monto={}",
                enmascararCuenta(request.getNumeroCuenta()), request.getClienteId(),
                request.getIdServicio(), request.getIdProducto(), request.getMonto());

        // 1. Verificación de idempotencia
        Optional<TransaccionResponse> existente = verificarIdempotencia(request.getIdempotencyKey());
        if (existente.isPresent()) {
            return existente.get();
        }

        // 2. Validación de producto y monto en catálogo
        ProductoDTO productoValidado = validarProductoEnCatalogo(request.getIdProducto(), request.getMonto());
        String nombreProducto = productoValidado.getNombre();
        String logoProveedor = request.getLogoProveedor() != null && !request.getLogoProveedor().isBlank()
                ? request.getLogoProveedor()
                : productoValidado.getLogoUrl();

        // 3. Bloqueo pesimista sobre la cuenta y validación de titularidad/saldo
        Cuenta cuenta = bloquearYValidarCuenta(request.getNumeroCuenta(), request.getClienteId(), request.getMonto());

        // 4. Débito preventivo y registro en EN_PROCESO
        BigDecimal saldoAnterior = cuenta.getSaldo();
        BigDecimal saldoPosterior = saldoAnterior.subtract(request.getMonto());
        cuenta.setSaldo(saldoPosterior);
        cuentaRepository.save(cuenta);

        String folio = UUID.randomUUID().toString();
        Transaccion transaccion = construirEntidadTransaccion(
                request, cuenta, nombreProducto, logoProveedor, folio, saldoAnterior, saldoPosterior);
        transaccion = transaccionRepository.saveAndFlush(transaccion);

        log.info("Débito preventivo aplicado: cuenta={}, saldoAnterior={}, saldoPosterior={}, folio={}",
                enmascararCuenta(cuenta.getNumeroCuenta()), saldoAnterior, saldoPosterior, folio);

        // 5. Envío de transacción a la pasarela GestoPago
        return invocarPasarelaGestoPago(transaccion, cuenta, request);
    }

    @Override
    @Transactional(readOnly = true)
    public TransaccionResponse consultarPorFolio(String folio) {
        Transaccion transaccion = transaccionRepository.findByFolio(folio)
                .orElseThrow(() -> new TransaccionNoEncontradaException("Transacción con folio '" + folio + "' no encontrada."));
        return mapearAResponse(transaccion);
    }

    @Override
    @Transactional(readOnly = true)
    public TransaccionResponse consultarPorFolioYCliente(String folio, Long clienteId) {
        Transaccion transaccion = transaccionRepository.findByFolio(folio)
                .orElseThrow(() -> new TransaccionNoEncontradaException("Transacción con folio '" + folio + "' no encontrada."));
        if (transaccion.getCliente() == null || !transaccion.getCliente().getId().equals(clienteId)) {
            throw new UnauthorizedException("No tienes permiso para consultar esta transacción.");
        }
        return mapearAResponse(transaccion);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransaccionResponse> consultarPorCuenta(String numeroCuenta) {
        return transaccionRepository.findByNumeroCuentaOrderByFechaCreacionDesc(numeroCuenta)
                .stream()
                .map(this::mapearAResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransaccionResponse> consultarPorCliente(Long clienteId) {
        return transaccionRepository.findByClienteIdOrderByFechaCreacionDesc(clienteId)
                .stream()
                .map(this::mapearAResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransaccionResponse> consultarPorClienteConFechas(Long clienteId, String desde, String hasta) {
        if ((desde == null || desde.isBlank()) && (hasta == null || hasta.isBlank())) {
            return consultarPorCliente(clienteId);
        }
        java.time.format.DateTimeFormatter strictFmt = java.time.format.DateTimeFormatter
                .ofPattern("uuuu-MM-dd")
                .withResolverStyle(java.time.format.ResolverStyle.STRICT);
        java.time.LocalDate fechaDesde = (desde != null && !desde.isBlank())
                ? parsearFechaEstricta(desde.trim(), strictFmt, "desde")
                : java.time.LocalDate.of(2000, 1, 1);
        java.time.LocalDate fechaHasta = (hasta != null && !hasta.isBlank())
                ? parsearFechaEstricta(hasta.trim(), strictFmt, "hasta")
                : java.time.LocalDate.now(java.time.ZoneId.of("America/Mexico_City"));

        if (fechaHasta.isBefore(fechaDesde)) {
            throw new BusinessException("La fecha 'hasta' debe ser mayor o igual a la fecha 'desde'.");
        }
        return transaccionRepository
                .findByClienteIdAndFechaCreacionBetweenOrderByFechaCreacionDesc(
                        clienteId, fechaDesde.atStartOfDay(), fechaHasta.atTime(23, 59, 59))
                .stream()
                .map(this::mapearAResponse)
                .toList();
    }

    private java.time.LocalDate parsearFechaEstricta(
            String raw, java.time.format.DateTimeFormatter fmt, String campo) {
        try {
            return java.time.LocalDate.parse(raw, fmt);
        } catch (Exception ex) {
            throw new BusinessException("El filtro '" + campo + "' debe ser una fecha real de calendario en formato AAAA-MM-DD.");
        }
    }

    @Override
    @Transactional
    public TransaccionResponse conciliarTransaccion(String folio, ConciliarTransaccionRequest request) {
        log.info("Conciliando transacción folio={}, accion={}", folio, request.getAccion());

        Transaccion tx = transaccionRepository.findByFolio(folio)
                .orElseThrow(() -> new TransaccionNoEncontradaException("Transacción con folio '" + folio + "' no encontrada."));

        if (tx.getEstatus() != EstatusTransaccion.PENDIENTE_CONCILIACION
                && tx.getEstatus() != EstatusTransaccion.EN_PROCESO) {
            throw new BusinessException("La transacción " + folio + " se encuentra en estatus '" + tx.getEstatus()
                    + "' y no requiere conciliación.");
        }

        String accion = request.getAccion().toUpperCase();
        switch (accion) {
            case "CONFIRMAR" -> confirmarConciliacion(tx, request);
            case "REVERSAR" -> reversarConciliacion(tx, request);
            case "CONSULTAR" -> log.info("Consulta informativa de conciliación para folio={}", folio);
            default -> throw new BusinessException("Acción de conciliación no reconocida: " + request.getAccion());
        }

        return mapearAResponse(tx);
    }

    private boolean esServicioTelefonia(String idServicio, String categoria, String nombreProducto) {
        String combinado = (idServicio + " " + categoria + " " + nombreProducto).toUpperCase();
        return combinado.contains("TELEF") || combinado.contains("RECARGA")
                || combinado.contains("TIEMPO AIRE") || combinado.contains("TELCEL")
                || combinado.contains("AT&T") || combinado.contains("ATT")
                || combinado.contains("MOVISTAR") || combinado.contains("UNEFON");
    }

    private String validarFormatoReferencia(String referencia, boolean esTelefonia) {
        if (referencia.matches("^0+$") || referencia.matches("^(.)\\1{5,}$") || referencia.endsWith("99999")) {
            return "La referencia ingresada no es válida (secuencia repetida, solo ceros o terminación inválida 99999).";
        }
        if (esTelefonia) {
            if (!referencia.matches("^[0-9]{10}$")) {
                return "Para recargas y telefonía la referencia debe ser un número de exactamente 10 dígitos numéricos.";
            }
            return null;
        }
        if (!referencia.matches("^[A-Za-z0-9\\-_]{4,60}$")) {
            return "La referencia del servicio debe tener entre 4 y 60 caracteres (letras, números, guion o guion bajo, sin espacios).";
        }
        return null;
    }

    private Optional<ProductoDTO> buscarProductoEnCatalogoOpcional(String idProducto) {
        try {
            ProductoListResponse catalogo = productoService.obtenerListaProductos();
            if (catalogo != null && catalogo.getProductos() != null) {
                return catalogo.getProductos().stream()
                        .filter(p -> idProducto.equalsIgnoreCase(p.getId()) || idProducto.equalsIgnoreCase(p.getSku()))
                        .findFirst();
            }
        } catch (Exception ex) {
            log.warn("Catálogo en vivo no disponible durante validación de referencia: {}", sanitizarLog(ex.getMessage()));
        }
        return Optional.empty();
    }

    private Optional<TransaccionResponse> verificarIdempotencia(String idempotencyKey) {
        Optional<Transaccion> txOpt = transaccionRepository.findByIdempotencyKey(idempotencyKey);
        if (txOpt.isEmpty()) {
            return Optional.empty();
        }

        Transaccion tx = txOpt.get();
        if (tx.getEstatus() == EstatusTransaccion.COMPLETADA) {
            log.info("Petición idempotente detectada: retornando transacción completada folio={}", tx.getFolio());
            return Optional.of(mapearAResponse(tx));
        }

        if (tx.getEstatus() == EstatusTransaccion.EN_PROCESO
                || tx.getEstatus() == EstatusTransaccion.PENDIENTE_CONCILIACION) {
            log.warn("Clave de idempotencia {} ya se encuentra en estado {}", idempotencyKey, tx.getEstatus());
            throw new TransaccionDuplicadaException(
                    "La transacción con clave de idempotencia '" + idempotencyKey
                            + "' se encuentra en estado '" + tx.getEstatus() + "'. No reenvíe la solicitud.");
        }

        return Optional.of(mapearAResponse(tx));
    }

    private Cuenta bloquearYValidarCuenta(String numeroCuenta, Long clienteId, BigDecimal monto) {
        Cuenta cuenta = cuentaRepository.findByNumeroCuentaForUpdate(numeroCuenta)
                .orElseThrow(() -> new BusinessException("La cuenta bancaria '" + numeroCuenta + "' no existe en el sistema."));

        if (!"ACTIVA".equalsIgnoreCase(cuenta.getEstatus())) {
            throw new BusinessException("La cuenta " + numeroCuenta + " no se encuentra ACTIVA. Estatus actual: " + cuenta.getEstatus());
        }

        if (cuenta.getCliente() == null || !cuenta.getCliente().getId().equals(clienteId)) {
            throw new BusinessException("El cliente con ID " + clienteId + " no está autorizado para operar la cuenta especificada.");
        }

        if (!Boolean.TRUE.equals(cuenta.getCliente().getActivo())) {
            throw new BusinessException("El cliente titular de la cuenta se encuentra inactivo.");
        }

        if (cuenta.getCliente().getMontoOperacionMax() != null
                && monto.compareTo(cuenta.getCliente().getMontoOperacionMax()) > 0) {
            throw new OperationLimitExceededException(
                    "El monto solicitado ($" + monto + ") supera tu límite de monto de operación configurado ($"
                            + cuenta.getCliente().getMontoOperacionMax() + ").");
        }

        if (cuenta.getSaldo().compareTo(monto) < 0) {
            throw new SaldoInsuficienteException("Saldo insuficiente en la cuenta. Disponible: $"
                    + cuenta.getSaldo() + ", Requerido: $" + monto);
        }

        return cuenta;
    }

    private Transaccion construirEntidadTransaccion(PagarServicioRequest request, Cuenta cuenta,
                                                    String nombreProducto, String logoProveedor,
                                                    String folio, BigDecimal saldoAnterior, BigDecimal saldoPosterior) {
        return Transaccion.builder()
                .folio(folio)
                .idempotencyKey(request.getIdempotencyKey())
                .cuenta(cuenta)
                .numeroCuenta(cuenta.getNumeroCuenta())
                .cliente(cuenta.getCliente())
                .idServicio(request.getIdServicio())
                .idProducto(request.getIdProducto())
                .nombreProducto(nombreProducto)
                .logoProveedor(logoProveedor)
                .monto(request.getMonto())
                .referencia(request.getReferencia())
                .estatus(EstatusTransaccion.EN_PROCESO)
                .saldoAnterior(saldoAnterior)
                .saldoPosterior(saldoPosterior)
                .build();
    }

    private TransaccionResponse invocarPasarelaGestoPago(Transaccion transaccion, Cuenta cuenta,
                                                         PagarServicioRequest request) {
        String bearerToken = resolverBearerToken();
        GestoPagoTxRequest payload = GestoPagoTxRequest.builder()
                .idServicio(request.getIdServicio())
                .idProducto(request.getIdProducto())
                .monto(request.getMonto())
                .referencia(request.getReferencia())
                .build();

        try {
            log.info("Enviando transacción a GestoPago [POST sendTx.do]: folio={}, servicio={}, producto={}, monto={}",
                    transaccion.getFolio(), request.getIdServicio(), request.getIdProducto(), request.getMonto());

            GestoPagoTxResponse response = gestoPagoTxClient.sendTx(bearerToken, payload);
            return procesarRespuestaProveedor(transaccion, cuenta, response);

        } catch (Exception ex) {
            return manejarErrorIntegracion(transaccion, cuenta, ex);
        }
    }

    private TransaccionResponse procesarRespuestaProveedor(Transaccion transaccion, Cuenta cuenta,
                                                           GestoPagoTxResponse response) {
        boolean aprobada = response != null
                && (response.getStatus() == null || response.getStatus() == 0 || response.getStatus() == 200);

        if (aprobada) {
            transaccion.setEstatus(EstatusTransaccion.COMPLETADA);
            transaccion.setFolioProveedor(response.getFolio() != null ? response.getFolio() : "GP-" + System.currentTimeMillis());
            transaccion.setAutorizacionProveedor(response.getAutorizacion() != null ? response.getAutorizacion() : "AUTH-" + System.currentTimeMillis());
            transaccion.setMensajeProveedor(response.getMessage() != null ? response.getMessage() : "TRANSACCION EXITOSA");
            transaccion.setCodigoRespuestaProveedor(response.getStatus() != null ? String.valueOf(response.getStatus()) : "0");
            transaccionRepository.save(transaccion);

            log.info("Transacción aprobada: folio={}, autorizacion={}",
                    transaccion.getFolio(), transaccion.getAutorizacionProveedor());
            return mapearAResponse(transaccion);
        }

        String motivo = (response != null && response.getMessage() != null)
                ? response.getMessage()
                : "TRANSACCION RECHAZADA POR PROVEEDOR";

        log.warn("Rechazo explícito del proveedor para folio={}: {}. Aplicando reverso automático.",
                transaccion.getFolio(), motivo);

        cuenta.setSaldo(cuenta.getSaldo().add(transaccion.getMonto()));
        cuentaRepository.save(cuenta);

        transaccion.setEstatus(EstatusTransaccion.RECHAZADA);
        transaccion.setSaldoPosterior(cuenta.getSaldo());
        transaccion.setMensajeProveedor(motivo);
        transaccion.setCodigoRespuestaProveedor(
                response != null && response.getStatus() != null ? String.valueOf(response.getStatus()) : "1");
        transaccion.setMotivoFalla("Rechazado por proveedor externo: " + motivo);
        transaccionRepository.save(transaccion);

        return mapearAResponse(transaccion);
    }

    private TransaccionResponse manejarErrorIntegracion(Transaccion transaccion, Cuenta cuenta, Exception ex) {
        String folio = transaccion.getFolio();

        if (ex instanceof ServiceTimeoutException || ex instanceof RetryableException) {
            log.error("Timeout comunicando con GestoPago para folio={}: {}. Retenida en PENDIENTE_CONCILIACION.",
                    folio, sanitizarLog(ex.getMessage()));
            return marcarPendienteConciliacion(transaccion,
                    "Tiempo de espera agotado al comunicar con GestoPago. Transacción retenida para conciliación.");
        }

        if (ex instanceof ServiceCommunicationException) {
            log.error("Fallo de comunicación de red para folio={}: {}. Retenida en PENDIENTE_CONCILIACION.",
                    folio, sanitizarLog(ex.getMessage()));
            return marcarPendienteConciliacion(transaccion,
                    "Fallo de comunicación de red al conectar con GestoPago. Retenida para conciliación.");
        }

        if (ex instanceof ServiceResponseException sre) {
            if (sre.getRawStatusCode() >= 400 && sre.getRawStatusCode() < 500) {
                log.warn("Rechazo HTTP 4xx del proveedor para folio={}. Aplicando reverso automático.", folio);
                cuenta.setSaldo(cuenta.getSaldo().add(transaccion.getMonto()));
                cuentaRepository.save(cuenta);

                transaccion.setEstatus(EstatusTransaccion.RECHAZADA);
                transaccion.setSaldoPosterior(cuenta.getSaldo());
                transaccion.setMotivoFalla("Parámetros rechazados por el proveedor: " + sanitizarLog(ex.getMessage()));
                transaccionRepository.save(transaccion);
                return mapearAResponse(transaccion);
            }
            log.error("Error HTTP 5xx del proveedor para folio={}. Retenida en PENDIENTE_CONCILIACION.", folio);
            return marcarPendienteConciliacion(transaccion,
                    "Error interno 5xx en GestoPago. Retenida para conciliación.");
        }

        log.error("Excepción inesperada en integración para folio={}: {}", folio, sanitizarLog(ex.getMessage()));
        return marcarPendienteConciliacion(transaccion,
                "Excepción inesperada durante la integración externa. Retenida para conciliación.");
    }

    private TransaccionResponse marcarPendienteConciliacion(Transaccion transaccion, String motivo) {
        transaccion.setEstatus(EstatusTransaccion.PENDIENTE_CONCILIACION);
        transaccion.setMotivoFalla(motivo);
        transaccionRepository.save(transaccion);
        return mapearAResponse(transaccion);
    }

    private void confirmarConciliacion(Transaccion tx, ConciliarTransaccionRequest request) {
        tx.setEstatus(EstatusTransaccion.COMPLETADA);
        tx.setFolioProveedor(request.getFolioProveedor() != null
                ? request.getFolioProveedor()
                : "GP-CONCIL-" + System.currentTimeMillis());
        tx.setAutorizacionProveedor(request.getAutorizacion() != null
                ? request.getAutorizacion()
                : "AUTH-CONCIL-" + System.currentTimeMillis());
        tx.setMensajeProveedor("CONCILIADA EXITOSA: "
                + (request.getObservaciones() != null ? request.getObservaciones() : "Confirmada por mesa de control"));
        transaccionRepository.save(tx);
        log.info("Transacción {} conciliada como COMPLETADA", tx.getFolio());
    }

    private void reversarConciliacion(Transaccion tx, ConciliarTransaccionRequest request) {
        Cuenta cuenta = cuentaRepository.findByNumeroCuentaForUpdate(tx.getNumeroCuenta())
                .orElseThrow(() -> new BusinessException("Cuenta " + tx.getNumeroCuenta() + " no encontrada para reverso"));
        cuenta.setSaldo(cuenta.getSaldo().add(tx.getMonto()));
        cuentaRepository.save(cuenta);

        tx.setEstatus(EstatusTransaccion.REVERTIDA);
        tx.setSaldoPosterior(cuenta.getSaldo());
        tx.setMotivoFalla("Revertida tras conciliación: "
                + (request.getObservaciones() != null ? request.getObservaciones() : "Sin procesamiento externo"));
        transaccionRepository.save(tx);
        log.info("Transacción {} conciliada como REVERTIDA y saldo restaurado a cuenta {}",
                tx.getFolio(), enmascararCuenta(tx.getNumeroCuenta()));
    }

    private ProductoDTO validarProductoEnCatalogo(String idProducto, BigDecimal monto) {
        try {
            ProductoListResponse catalogo = productoService.obtenerListaProductos();
            if (catalogo != null && catalogo.getProductos() != null && !catalogo.getProductos().isEmpty()) {
                return validarProductoEncontrado(catalogo.getProductos(), idProducto, monto);
            }
        } catch (BusinessException be) {
            throw be;
        } catch (Exception ex) {
            log.warn("Catálogo en vivo no disponible, aplicando validación en modo contingencia: {}",
                    sanitizarLog(ex.getMessage()));
        }

        validarRangoContingencia(monto);
        return ProductoDTO.builder().id(idProducto).nombre("Producto " + idProducto).build();
    }

    private ProductoDTO validarProductoEncontrado(List<ProductoDTO> productos, String idProducto, BigDecimal monto) {
        ProductoDTO producto = productos.stream()
                .filter(p -> idProducto.equalsIgnoreCase(p.getId()) || idProducto.equalsIgnoreCase(p.getSku()))
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        "El producto con ID o SKU '" + idProducto + "' no existe en el catálogo disponible."));

        if (Boolean.FALSE.equals(producto.getActivo())) {
            throw new BusinessException(
                    "El producto '" + producto.getNombre() + "' (" + idProducto + ") se encuentra inactivo en el catálogo.");
        }

        if (producto.getPrecio() != null
                && producto.getPrecio().compareTo(BigDecimal.ZERO) > 0
                && producto.getPrecio().compareTo(monto) != 0) {
            throw new BusinessException("El monto solicitado ($" + monto
                    + ") no coincide con el valor permitido por el catálogo para este producto ($"
                    + producto.getPrecio() + ").");
        }

        if (producto.getNombre() == null) {
            producto.setNombre("Producto " + idProducto);
        }
        return producto;
    }

    private void validarRangoContingencia(BigDecimal monto) {
        if (monto == null
                || monto.compareTo(BigDecimal.ZERO) <= 0
                || monto.compareTo(MONTO_MAXIMO_CONTINGENCIA) > 0) {
            throw new BusinessException("Monto fuera de los límites permitidos ($0.01 - $50,000.00)");
        }
    }

    private String resolverBearerToken() {
        if (gestoPagoTokenService != null) {
            Optional<GestoPagoToken> dbToken = gestoPagoTokenService.obtenerTokenActivo(idDistribuidor, codigoDispositivo);
            if (dbToken.isPresent() && dbToken.get().getToken() != null && !dbToken.get().getToken().isBlank()) {
                String t = dbToken.get().getToken().trim();
                return t.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length()) ? t : BEARER_PREFIX + t;
            }
        }

        if (configuredToken != null && !configuredToken.trim().isEmpty()) {
            String limpio = configuredToken.trim();
            return limpio.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())
                    ? limpio
                    : BEARER_PREFIX + limpio;
        }

        throw new ServiceAuthenticationException(
                "No se encontró Bearer Token configurado ni token activo en base de datos");
    }

    private TransaccionResponse mapearAResponse(Transaccion tx) {
        return TransaccionResponse.builder()
                .folio(tx.getFolio())
                .idempotencyKey(tx.getIdempotencyKey())
                .numeroCuenta(enmascararCuenta(tx.getNumeroCuenta()))
                .clienteId(tx.getCliente() != null ? tx.getCliente().getId() : null)
                .idServicio(tx.getIdServicio())
                .idProducto(tx.getIdProducto())
                .nombreProducto(tx.getNombreProducto())
                .logoProveedor(tx.getLogoProveedor())
                .monto(tx.getMonto())
                .referencia(enmascararReferencia(tx.getReferencia()))
                .estatus(tx.getEstatus())
                .saldoAnterior(tx.getSaldoAnterior())
                .saldoPosterior(tx.getSaldoPosterior())
                .folioProveedor(tx.getFolioProveedor())
                .autorizacionProveedor(tx.getAutorizacionProveedor())
                .mensaje(tx.getMensajeProveedor())
                .motivoFalla(tx.getMotivoFalla())
                .fechaHora(tx.getFechaCreacion())
                .build();
    }

    private String enmascararCuenta(String numeroCuenta) {
        if (numeroCuenta == null || numeroCuenta.length() < 4) {
            return "****";
        }
        int prefixEnd = Math.min(4, numeroCuenta.length() - 4);
        return numeroCuenta.substring(0, prefixEnd)
                + "******"
                + numeroCuenta.substring(numeroCuenta.length() - 4);
    }

    private String enmascararReferencia(String referencia) {
        if (referencia == null || referencia.length() < 4) {
            return "****";
        }
        return "******" + referencia.substring(referencia.length() - 4);
    }

    private String sanitizarLog(String message) {
        if (message == null) {
            return "";
        }
        return message
                .replaceAll("(?i)(bearer\\s+[\\w.-]+)", BEARER_PREFIX + "***")
                .replaceAll("(?i)(password|token|secret)=[^&\\s]+", "$1=***");
    }
}
