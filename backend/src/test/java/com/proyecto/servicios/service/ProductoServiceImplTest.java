package com.proyecto.servicios.service;

import com.proyecto.servicios.client.GestoPagoProductoClient;
import com.proyecto.servicios.exception.ServiceAuthenticationException;
import com.proyecto.servicios.exception.ServiceCommunicationException;
import com.proyecto.servicios.exception.ServiceResponseException;
import com.proyecto.servicios.exception.ServiceTimeoutException;
import com.proyecto.servicios.model.producto.ProductoDTO;
import com.proyecto.servicios.model.producto.ProductoListResponse;
import com.proyecto.servicios.service.Impl.ProductoServiceImpl;
import feign.Request;
import feign.RetryableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductoServiceImplTest {

    @Mock
    private GestoPagoProductoClient productoClient;

    private static final String TEST_TOKEN = "jwt-demo-token-98765";

    private ProductoServiceImpl productoService;

    @BeforeEach
    void setUp() {
        productoService = new ProductoServiceImpl(productoClient, TEST_TOKEN);
    }

    @Test
    @DisplayName("Debe obtener el catálogo de productos exitosamente")
    void obtenerListaProductos_Exitoso() {
        ProductoDTO item = ProductoDTO.builder()
                .id("PROD-01")
                .sku("SKU-TEL-50")
                .nombre("Recarga Telefónica 50")
                .descripcion("Tiempo aire nacional")
                .precio(new BigDecimal("50.00"))
                .categoria("TELEFONIA")
                .activo(true)
                .build();

        ProductoListResponse mockResp = ProductoListResponse.builder()
                .status(200)
                .message("OK")
                .productos(List.of(item))
                .build();

        when(productoClient.getProductList("Bearer " + TEST_TOKEN)).thenReturn(mockResp);

        ProductoListResponse resultado = productoService.obtenerListaProductos();

        assertNotNull(resultado);
        assertEquals(200, resultado.getStatus());
        assertEquals(1, resultado.getProductos().size());
        assertEquals("PROD-01", resultado.getProductos().get(0).getId());
        verify(productoClient, times(1)).getProductList("Bearer " + TEST_TOKEN);
    }

    @Test
    @DisplayName("Debe conservar el prefijo 'Bearer ' sin duplicarlo cuando ya viene configurado")
    void obtenerListaProductos_ConPrefijoBearer_Exitoso() {
        String tokenConPrefijo = "Bearer token-ya-formateado";
        ProductoServiceImpl service = new ProductoServiceImpl(productoClient, tokenConPrefijo);

        when(productoClient.getProductList(tokenConPrefijo))
                .thenReturn(ProductoListResponse.builder().status(200).productos(Collections.emptyList()).build());

        ProductoListResponse resultado = service.obtenerListaProductos();

        assertNotNull(resultado);
        verify(productoClient, times(1)).getProductList(tokenConPrefijo);
    }

    @Test
    @DisplayName("Debe lanzar ServiceAuthenticationException si el token está vacío o nulo")
    void obtenerListaProductos_SinToken_LanzaExcepcion() {
        ProductoServiceImpl serviceSinToken = new ProductoServiceImpl(productoClient, "   ");

        ServiceAuthenticationException ex = assertThrows(
                ServiceAuthenticationException.class,
                serviceSinToken::obtenerListaProductos
        );

        assertTrue(ex.getMessage().contains("Bearer Token no configurado"));
        verifyNoInteractions(productoClient);
    }

    @Test
    @DisplayName("Debe propagar ServiceAuthenticationException ante rechazo 401")
    void obtenerListaProductos_Error401_LanzaExcepcion() {
        when(productoClient.getProductList(anyString()))
                .thenThrow(new ServiceAuthenticationException("No autorizado"));

        assertThrows(ServiceAuthenticationException.class, () -> productoService.obtenerListaProductos());
        verify(productoClient, times(1)).getProductList(anyString());
    }

    @Test
    @DisplayName("Debe lanzar ServiceTimeoutException ante SocketTimeoutException en RetryableException")
    void obtenerListaProductos_SocketTimeout_LanzaServiceTimeoutException() {
        Request request = Request.create(
                Request.HttpMethod.GET,
                "/sistema/service/getProductList.do",
                Collections.emptyMap(),
                null,
                StandardCharsets.UTF_8,
                null
        );

        RetryableException retryable = new RetryableException(
                504,
                "Read timed out",
                Request.HttpMethod.GET,
                new SocketTimeoutException("Read timed out"),
                new Date().getTime(),
                request
        );

        when(productoClient.getProductList(anyString())).thenThrow(retryable);

        ServiceTimeoutException ex = assertThrows(
                ServiceTimeoutException.class,
                () -> productoService.obtenerListaProductos()
        );
        assertTrue(ex.getMessage().contains("Tiempo de espera agotado"));
    }

    @Test
    @DisplayName("Debe propagar ServiceCommunicationException ante fallo de red")
    void obtenerListaProductos_FalloRed_LanzaServiceCommunicationException() {
        when(productoClient.getProductList(anyString()))
                .thenThrow(new ServiceCommunicationException("Host inalcanzable"));

        ServiceCommunicationException ex = assertThrows(
                ServiceCommunicationException.class,
                () -> productoService.obtenerListaProductos()
        );
        assertTrue(ex.getMessage().contains("Host inalcanzable"));
    }

    @Test
    @DisplayName("Debe propagar ServiceResponseException cuando el proveedor responde 500")
    void obtenerListaProductos_Error500_LanzaServiceResponseException() {
        when(productoClient.getProductList(anyString()))
                .thenThrow(new ServiceResponseException("Error interno remoto", 500));

        ServiceResponseException ex = assertThrows(
                ServiceResponseException.class,
                () -> productoService.obtenerListaProductos()
        );
        assertEquals(500, ex.getRawStatusCode());
    }

    @Test
    @DisplayName("Debe lanzar ServiceResponseException con código 502 si la respuesta es nula")
    void obtenerListaProductos_RespuestaNula_LanzaServiceResponseException() {
        when(productoClient.getProductList(anyString())).thenReturn(null);

        ServiceResponseException ex = assertThrows(
                ServiceResponseException.class,
                () -> productoService.obtenerListaProductos()
        );
        assertEquals(502, ex.getRawStatusCode());
        assertTrue(ex.getMessage().contains("Respuesta vacía"));
    }
}
