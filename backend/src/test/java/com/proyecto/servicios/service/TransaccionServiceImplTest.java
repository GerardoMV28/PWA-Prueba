package com.proyecto.servicios.service;

import com.proyecto.servicios.client.GestoPagoTxClient;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.transaccion.EstatusTransaccion;
import com.proyecto.servicios.entity.transaccion.Transaccion;
import com.proyecto.servicios.exception.BusinessException;
import com.proyecto.servicios.exception.SaldoInsuficienteException;
import com.proyecto.servicios.exception.ServiceCommunicationException;
import com.proyecto.servicios.exception.ServiceTimeoutException;
import com.proyecto.servicios.exception.TransaccionDuplicadaException;
import com.proyecto.servicios.model.producto.ProductoDTO;
import com.proyecto.servicios.model.producto.ProductoListResponse;
import com.proyecto.servicios.model.transaccion.ConciliarTransaccionRequest;
import com.proyecto.servicios.model.transaccion.GestoPagoTxResponse;
import com.proyecto.servicios.model.transaccion.PagarServicioRequest;
import com.proyecto.servicios.model.transaccion.TransaccionResponse;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.repositorys.transaccion.TransaccionRepository;
import com.proyecto.servicios.service.Impl.TransaccionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransaccionServiceImplTest {

    @Mock
    private TransaccionRepository transaccionRepository;

    @Mock
    private CuentaRepository cuentaRepository;

    @Mock
    private ProductoService productoService;

    @Mock
    private GestoPagoTxClient gestoPagoTxClient;

    @Mock
    private GestoPagoTokenService gestoPagoTokenService;

    private TransaccionServiceImpl transaccionService;

    private Cliente clienteActivo;
    private Cuenta cuentaActiva;
    private PagarServicioRequest solicitudValida;

    @BeforeEach
    void setUp() {
        transaccionService = new TransaccionServiceImpl(
                transaccionRepository,
                cuentaRepository,
                productoService,
                gestoPagoTxClient,
                gestoPagoTokenService
        );

        ReflectionTestUtils.setField(transaccionService, "configuredToken", "test-bearer-token-gerardo");
        ReflectionTestUtils.setField(transaccionService, "idDistribuidor", 83);
        ReflectionTestUtils.setField(transaccionService, "codigoDispositivo", "GPS83-TPV-17");

        clienteActivo = Cliente.builder()
                .id(1L)
                .nombre("Gerardo")
                .apellidoPaterno("Manzano")
                .apellidoMaterno("Gómez")
                .activo(true)
                .build();

        cuentaActiva = Cuenta.builder()
                .id(10L)
                .numeroCuenta("CTA-1234567890")
                .saldo(new BigDecimal("1000.00"))
                .estatus("ACTIVA")
                .cliente(clienteActivo)
                .build();

        solicitudValida = PagarServicioRequest.builder()
                .numeroCuenta("CTA-1234567890")
                .clienteId(1L)
                .idServicio("TELEFONIA")
                .idProducto("PROD-01")
                .monto(new BigDecimal("50.00"))
                .referencia("5512345678")
                .idempotencyKey("IDEMP-KEY-2026-001")
                .build();
    }

    @Test
    @DisplayName("Flujo exitoso: debita saldo, envía a GestoPago y marca COMPLETADA")
    void procesarPagoServicio_Exitoso() {
        ProductoDTO producto = ProductoDTO.builder()
                .id("PROD-01")
                .nombre("Recarga Telcel 50")
                .precio(new BigDecimal("50.00"))
                .activo(true)
                .build();

        when(productoService.obtenerListaProductos())
                .thenReturn(ProductoListResponse.builder().productos(List.of(producto)).build());
        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.empty());
        when(cuentaRepository.findByNumeroCuentaForUpdate("CTA-1234567890")).thenReturn(Optional.of(cuentaActiva));
        when(transaccionRepository.saveAndFlush(any(Transaccion.class))).thenAnswer(inv -> {
            Transaccion tx = inv.getArgument(0);
            tx.setId(100L);
            return tx;
        });
        when(gestoPagoTxClient.sendTx(anyString(), any())).thenReturn(
                GestoPagoTxResponse.builder()
                        .status(0)
                        .message("TRANSACCION EXITOSA")
                        .folio("GP-999888")
                        .autorizacion("AUTH-123456")
                        .build()
        );

        TransaccionResponse response = transaccionService.procesarPagoServicio(solicitudValida);

        assertNotNull(response);
        assertEquals(EstatusTransaccion.COMPLETADA, response.getEstatus());
        assertEquals("GP-999888", response.getFolioProveedor());
        assertEquals("AUTH-123456", response.getAutorizacionProveedor());
        assertEquals(new BigDecimal("950.00"), cuentaActiva.getSaldo());
        verify(cuentaRepository, times(1)).save(cuentaActiva);
        verify(transaccionRepository, atLeastOnce()).save(any(Transaccion.class));
    }

    @Test
    @DisplayName("Idempotencia: retorna la transacción previa completada sin duplicar cargo")
    void procesarPagoServicio_IdempotenteCompletada_SinDobleCargo() {
        Transaccion previa = Transaccion.builder()
                .id(50L)
                .folio("FOLIO-PREV-001")
                .idempotencyKey("IDEMP-KEY-2026-001")
                .numeroCuenta("CTA-1234567890")
                .cliente(clienteActivo)
                .idServicio("TELEFONIA")
                .idProducto("PROD-01")
                .monto(new BigDecimal("50.00"))
                .referencia("5512345678")
                .estatus(EstatusTransaccion.COMPLETADA)
                .saldoAnterior(new BigDecimal("1000.00"))
                .saldoPosterior(new BigDecimal("950.00"))
                .folioProveedor("GP-EXISTENTE")
                .autorizacionProveedor("AUTH-EXISTENTE")
                .fechaCreacion(LocalDateTime.now())
                .build();

        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.of(previa));

        TransaccionResponse response = transaccionService.procesarPagoServicio(solicitudValida);

        assertEquals("FOLIO-PREV-001", response.getFolio());
        assertEquals(EstatusTransaccion.COMPLETADA, response.getEstatus());
        verifyNoInteractions(cuentaRepository);
        verifyNoInteractions(gestoPagoTxClient);
    }

    @Test
    @DisplayName("Idempotencia: lanza TransaccionDuplicadaException si la clave está EN_PROCESO")
    void procesarPagoServicio_IdempotenteEnProceso_LanzaExcepcion() {
        Transaccion enProceso = Transaccion.builder()
                .id(51L)
                .folio("FOLIO-EN-PROC")
                .idempotencyKey("IDEMP-KEY-2026-001")
                .estatus(EstatusTransaccion.EN_PROCESO)
                .build();

        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.of(enProceso));

        assertThrows(TransaccionDuplicadaException.class,
                () -> transaccionService.procesarPagoServicio(solicitudValida));
        verifyNoInteractions(gestoPagoTxClient);
    }

    @Test
    @DisplayName("Validación cuenta: lanza BusinessException si la cuenta no existe")
    void procesarPagoServicio_CuentaNoExiste_LanzaBusinessException() {
        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.empty());
        when(productoService.obtenerListaProductos()).thenReturn(ProductoListResponse.builder().build());
        when(cuentaRepository.findByNumeroCuentaForUpdate("CTA-1234567890")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> transaccionService.procesarPagoServicio(solicitudValida));
        assertTrue(ex.getMessage().contains("no existe en el sistema"));
    }

    @Test
    @DisplayName("Validación cuenta: lanza BusinessException si la cuenta está INACTIVA")
    void procesarPagoServicio_CuentaInactiva_LanzaBusinessException() {
        cuentaActiva.setEstatus("INACTIVA");
        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.empty());
        when(productoService.obtenerListaProductos()).thenReturn(ProductoListResponse.builder().build());
        when(cuentaRepository.findByNumeroCuentaForUpdate("CTA-1234567890")).thenReturn(Optional.of(cuentaActiva));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> transaccionService.procesarPagoServicio(solicitudValida));
        assertTrue(ex.getMessage().contains("no se encuentra ACTIVA"));
    }

    @Test
    @DisplayName("Validación titularidad: lanza BusinessException si el cliente no es titular")
    void procesarPagoServicio_ClienteNoTitular_LanzaBusinessException() {
        solicitudValida.setClienteId(999L);
        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.empty());
        when(productoService.obtenerListaProductos()).thenReturn(ProductoListResponse.builder().build());
        when(cuentaRepository.findByNumeroCuentaForUpdate("CTA-1234567890")).thenReturn(Optional.of(cuentaActiva));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> transaccionService.procesarPagoServicio(solicitudValida));
        assertTrue(ex.getMessage().contains("no está autorizado"));
    }

    @Test
    @DisplayName("Validación cliente: lanza BusinessException si el cliente está inactivo")
    void procesarPagoServicio_ClienteInactivo_LanzaBusinessException() {
        clienteActivo.setActivo(false);
        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.empty());
        when(productoService.obtenerListaProductos()).thenReturn(ProductoListResponse.builder().build());
        when(cuentaRepository.findByNumeroCuentaForUpdate("CTA-1234567890")).thenReturn(Optional.of(cuentaActiva));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> transaccionService.procesarPagoServicio(solicitudValida));
        assertTrue(ex.getMessage().contains("se encuentra inactivo"));
    }

    @Test
    @DisplayName("Validación saldo: lanza SaldoInsuficienteException cuando el saldo es insuficiente")
    void procesarPagoServicio_SaldoInsuficiente_LanzaExcepcion() {
        cuentaActiva.setSaldo(new BigDecimal("25.00"));
        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.empty());
        when(productoService.obtenerListaProductos()).thenReturn(ProductoListResponse.builder().build());
        when(cuentaRepository.findByNumeroCuentaForUpdate("CTA-1234567890")).thenReturn(Optional.of(cuentaActiva));

        SaldoInsuficienteException ex = assertThrows(SaldoInsuficienteException.class,
                () -> transaccionService.procesarPagoServicio(solicitudValida));
        assertTrue(ex.getMessage().contains("Saldo insuficiente"));
        verifyNoInteractions(gestoPagoTxClient);
    }

    @Test
    @DisplayName("Validación catálogo: lanza BusinessException si el monto difiere del precio fijo")
    void procesarPagoServicio_MontoInvalidoCatalogo_LanzaBusinessException() {
        ProductoDTO prod = ProductoDTO.builder()
                .id("PROD-01")
                .nombre("Recarga 100")
                .precio(new BigDecimal("100.00"))
                .activo(true)
                .build();

        when(productoService.obtenerListaProductos())
                .thenReturn(ProductoListResponse.builder().productos(List.of(prod)).build());
        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> transaccionService.procesarPagoServicio(solicitudValida));
        assertTrue(ex.getMessage().contains("no coincide con el valor permitido"));
    }

    @Test
    @DisplayName("Rechazo explícito del proveedor: reversa saldo automáticamente y marca RECHAZADA")
    void procesarPagoServicio_RechazoProveedor_ReversoAutomatico() {
        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.empty());
        when(productoService.obtenerListaProductos()).thenReturn(ProductoListResponse.builder().build());
        when(cuentaRepository.findByNumeroCuentaForUpdate("CTA-1234567890")).thenReturn(Optional.of(cuentaActiva));
        when(transaccionRepository.saveAndFlush(any(Transaccion.class))).thenAnswer(i -> i.getArgument(0));
        when(gestoPagoTxClient.sendTx(anyString(), any())).thenReturn(
                GestoPagoTxResponse.builder().status(1).message("PRODUCTO NO DISPONIBLE").build()
        );

        TransaccionResponse response = transaccionService.procesarPagoServicio(solicitudValida);

        assertEquals(EstatusTransaccion.RECHAZADA, response.getEstatus());
        assertEquals("PRODUCTO NO DISPONIBLE", response.getMensaje());
        assertEquals(new BigDecimal("1000.00"), cuentaActiva.getSaldo());
        verify(cuentaRepository, times(2)).save(cuentaActiva);
    }

    @Test
    @DisplayName("Timeout externo: retiene el saldo sin reverso ciego y marca PENDIENTE_CONCILIACION")
    void procesarPagoServicio_Timeout_RetieneSaldoYMarcaPendiente() {
        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.empty());
        when(productoService.obtenerListaProductos()).thenReturn(ProductoListResponse.builder().build());
        when(cuentaRepository.findByNumeroCuentaForUpdate("CTA-1234567890")).thenReturn(Optional.of(cuentaActiva));
        when(transaccionRepository.saveAndFlush(any(Transaccion.class))).thenAnswer(i -> i.getArgument(0));
        when(gestoPagoTxClient.sendTx(anyString(), any()))
                .thenThrow(new ServiceTimeoutException("Read timed out"));

        TransaccionResponse response = transaccionService.procesarPagoServicio(solicitudValida);

        assertEquals(EstatusTransaccion.PENDIENTE_CONCILIACION, response.getEstatus());
        assertTrue(response.getMotivoFalla().contains("Tiempo de espera agotado"));
        assertEquals(new BigDecimal("950.00"), cuentaActiva.getSaldo());
        verify(cuentaRepository, times(1)).save(cuentaActiva);
    }

    @Test
    @DisplayName("Fallo de comunicación de red: marca PENDIENTE_CONCILIACION y conserva retención")
    void procesarPagoServicio_ErrorRed_MarcaPendiente() {
        when(transaccionRepository.findByIdempotencyKey("IDEMP-KEY-2026-001")).thenReturn(Optional.empty());
        when(productoService.obtenerListaProductos()).thenReturn(ProductoListResponse.builder().build());
        when(cuentaRepository.findByNumeroCuentaForUpdate("CTA-1234567890")).thenReturn(Optional.of(cuentaActiva));
        when(transaccionRepository.saveAndFlush(any(Transaccion.class))).thenAnswer(i -> i.getArgument(0));
        when(gestoPagoTxClient.sendTx(anyString(), any()))
                .thenThrow(new ServiceCommunicationException("Connection refused"));

        TransaccionResponse response = transaccionService.procesarPagoServicio(solicitudValida);

        assertEquals(EstatusTransaccion.PENDIENTE_CONCILIACION, response.getEstatus());
        assertEquals(new BigDecimal("950.00"), cuentaActiva.getSaldo());
    }

    @Test
    @DisplayName("Conciliación CONFIRMAR: actualiza transacción pendiente a COMPLETADA")
    void conciliarTransaccion_Confirmar_Exito() {
        Transaccion tx = Transaccion.builder()
                .id(1L)
                .folio("FOLIO-CONCIL-1")
                .estatus(EstatusTransaccion.PENDIENTE_CONCILIACION)
                .monto(new BigDecimal("50.00"))
                .numeroCuenta("CTA-1234567890")
                .build();

        when(transaccionRepository.findByFolio("FOLIO-CONCIL-1")).thenReturn(Optional.of(tx));

        ConciliarTransaccionRequest req = ConciliarTransaccionRequest.builder()
                .accion("CONFIRMAR")
                .folioProveedor("GP-OK-111")
                .autorizacion("AUTH-OK-222")
                .observaciones("Confirmada con mesa de control")
                .build();

        TransaccionResponse resp = transaccionService.conciliarTransaccion("FOLIO-CONCIL-1", req);

        assertEquals(EstatusTransaccion.COMPLETADA, resp.getEstatus());
        assertEquals("GP-OK-111", resp.getFolioProveedor());
        assertEquals("AUTH-OK-222", resp.getAutorizacionProveedor());
    }

    @Test
    @DisplayName("Conciliación REVERSAR: devuelve saldo a la cuenta y marca REVERTIDA")
    void conciliarTransaccion_Reversar_Exito() {
        Transaccion tx = Transaccion.builder()
                .id(2L)
                .folio("FOLIO-CONCIL-2")
                .estatus(EstatusTransaccion.PENDIENTE_CONCILIACION)
                .monto(new BigDecimal("50.00"))
                .numeroCuenta("CTA-1234567890")
                .build();

        cuentaActiva.setSaldo(new BigDecimal("950.00"));

        when(transaccionRepository.findByFolio("FOLIO-CONCIL-2")).thenReturn(Optional.of(tx));
        when(cuentaRepository.findByNumeroCuentaForUpdate("CTA-1234567890")).thenReturn(Optional.of(cuentaActiva));

        ConciliarTransaccionRequest req = ConciliarTransaccionRequest.builder()
                .accion("REVERSAR")
                .observaciones("Proveedor confirmó inexistencia del cargo")
                .build();

        TransaccionResponse resp = transaccionService.conciliarTransaccion("FOLIO-CONCIL-2", req);

        assertEquals(EstatusTransaccion.REVERTIDA, resp.getEstatus());
        assertEquals(new BigDecimal("1000.00"), cuentaActiva.getSaldo());
        verify(cuentaRepository, times(1)).save(cuentaActiva);
    }

    @Test
    @DisplayName("Conciliación: lanza BusinessException si la transacción ya está COMPLETADA")
    void conciliarTransaccion_YaCompletada_LanzaExcepcion() {
        Transaccion tx = Transaccion.builder()
                .id(3L)
                .folio("FOLIO-COMPLETO")
                .estatus(EstatusTransaccion.COMPLETADA)
                .build();

        when(transaccionRepository.findByFolio("FOLIO-COMPLETO")).thenReturn(Optional.of(tx));

        ConciliarTransaccionRequest req = ConciliarTransaccionRequest.builder().accion("CONFIRMAR").build();

        assertThrows(BusinessException.class,
                () -> transaccionService.conciliarTransaccion("FOLIO-COMPLETO", req));
    }
}
