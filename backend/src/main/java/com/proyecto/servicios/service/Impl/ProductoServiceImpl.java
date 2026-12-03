package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoProductoClient;
import com.proyecto.servicios.entity.gestopago.GestoPagoToken;
import com.proyecto.servicios.exception.ExternalServiceException;
import com.proyecto.servicios.exception.ServiceAuthenticationException;
import com.proyecto.servicios.exception.ServiceCommunicationException;
import com.proyecto.servicios.exception.ServiceResponseException;
import com.proyecto.servicios.exception.ServiceTimeoutException;
import com.proyecto.servicios.model.producto.ProductoDTO;
import com.proyecto.servicios.model.producto.ProductoListResponse;
import com.proyecto.servicios.service.GestoPagoTokenService;
import com.proyecto.servicios.service.ProductoService;
import feign.FeignException;
import feign.RetryableException;
import feign.codec.DecodeException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
public class ProductoServiceImpl implements ProductoService {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final Pattern PATRON_IP_GESTOPAGO = Pattern.compile("IP=([0-9a-fA-F.:]+)");

    private final GestoPagoProductoClient productoClient;
    private final String apiToken;
    private final GestoPagoTokenService gestoPagoTokenService;
    private final Integer idDistribuidor;
    private final String codigoDispositivo;

    public ProductoServiceImpl(GestoPagoProductoClient productoClient, String apiToken) {
        this(productoClient, apiToken, null, 83, "GPS83-TPV-17");
    }

    @Autowired
    public ProductoServiceImpl(
            GestoPagoProductoClient productoClient,
            @Value("${gestopago.productos.token:}") String apiToken,
            GestoPagoTokenService gestoPagoTokenService,
            @Value("${gestopago.auth.id-distribuidor:83}") Integer idDistribuidor,
            @Value("${gestopago.auth.codigo-dispositivo:GPS83-TPV-17}") String codigoDispositivo
    ) {
        this.productoClient = productoClient;
        this.apiToken = apiToken;
        this.gestoPagoTokenService = gestoPagoTokenService;
        this.idDistribuidor = idDistribuidor;
        this.codigoDispositivo = codigoDispositivo;
    }

    @Override
    public ProductoListResponse obtenerListaProductos() {
        log.info("Iniciando invocación a servicio externo: [GET /sistema/service/getProductList.do]");
        String authorizationHeader = construirHeaderBearer();

        try {
            ProductoListResponse response = productoClient.getProductList(authorizationHeader);

            if (response == null) {
                log.error("El servicio externo de productos retornó una respuesta vacía");
                throw new ServiceResponseException("Respuesta vacía del servicio externo", 502);
            }

            enriquecerMetadataProductos(response);
            int totalProductos = response.getProductos() != null ? response.getProductos().size() : 0;
            log.info("Invocación completada con éxito. Total de productos obtenidos: {}", totalProductos);
            return response;

        } catch (DecodeException de) {
            log.info("La respuesta de GestoPago no fue JSON estándar; intentando interpretar respuesta XML");
            return obtenerYParsearXml(authorizationHeader, de);

        } catch (ExternalServiceException ese) {
            log.error("Error tipado al consumir catálogo de productos: tipo={}, mensaje={}",
                    ese.getClass().getSimpleName(), ese.getMessage());
            throw ese;

        } catch (RetryableException re) {
            log.error("Error de red o timeout al consultar productos: {}", sanitizarMensaje(re.getMessage()));
            if (re.getCause() instanceof SocketTimeoutException) {
                throw new ServiceTimeoutException("Tiempo de espera agotado al conectar con el servicio de productos", re);
            }
            throw new ServiceCommunicationException("Fallo en la comunicación con el servicio externo de productos", re);

        } catch (FeignException.Unauthorized | FeignException.Forbidden feAuth) {
            log.error("Error de autenticación con el servicio externo de productos: status={}", feAuth.status());
            throw new ServiceAuthenticationException("Error de autenticación con el servicio externo", feAuth);

        } catch (FeignException fe) {
            log.error("Error HTTP al consultar productos: status={}, detalle={}",
                    fe.status(), sanitizarMensaje(fe.getMessage()));
            throw new ServiceResponseException("Error al consumir el servicio externo de productos", fe.status());

        } catch (Exception ex) {
            log.error("Error inesperado al comunicarse con el servicio de productos: {}", sanitizarMensaje(ex.getMessage()));
            throw new ServiceCommunicationException("Error inesperado en la comunicación con el servicio externo", ex);
        }
    }

    private ProductoListResponse obtenerYParsearXml(String authorizationHeader, DecodeException original) {
        try {
            String rawXml = productoClient.getProductListRaw(authorizationHeader);
            if (rawXml == null || rawXml.isBlank()) {
                throw new ServiceResponseException("Respuesta vacía del servicio externo", 502);
            }
            if (rawXml.contains("validIPS") || rawXml.contains("isValid=false")) {
                Matcher matcher = PATRON_IP_GESTOPAGO.matcher(rawXml);
                String ipReportada = matcher.find() ? matcher.group(1) : "desconocida";
                log.warn("GestoPago rechazó la IP de origen '{}' para distribuidor {}", ipReportada, idDistribuidor);
                throw new ExternalServiceException(
                        "GestoPago rechazó la conexión (Código 05) porque la IP de origen (" + ipReportada
                                + ") no está autorizada en la lista blanca (validIPS) del distribuidor "
                                + idDistribuidor + ". Solicita al administrador de GestoPago dar de alta esta IP fija.",
                        org.springframework.http.HttpStatus.FORBIDDEN);
            }
            return parsearCatalogoXml(rawXml);
        } catch (ExternalServiceException ese) {
            throw ese;
        } catch (Exception ex) {
            log.error("No fue posible interpretar la respuesta XML de GestoPago: {}", sanitizarMensaje(ex.getMessage()));
            throw new ServiceResponseException("Error al interpretar el catálogo devuelto por GestoPago", original, 502);
        }
    }

    private ProductoListResponse parsearCatalogoXml(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        Document doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));

        NodeList nodos = doc.getElementsByTagName("PRODUCTO");
        if (nodos.getLength() == 0) {
            nodos = doc.getElementsByTagName("producto");
        }

        List<ProductoDTO> lista = new ArrayList<>();
        for (int i = 0; i < nodos.getLength(); i++) {
            Element el = (Element) nodos.item(i);
            String id = leerAtributoOElemento(el, "idProducto", "id", "codigo");
            String idServicio = leerAtributoOElemento(el, "idServicio", "servicioId", "servicio");
            String nombre = leerAtributoOElemento(el, "producto", "nombre", "descripcion");
            String descripcion = leerAtributoOElemento(el, "descripcion", "leyenda", "producto");
            String categoria = leerAtributoOElemento(el, "tipoServicio", "categoria", "tipo");
            String logo = leerAtributoOElemento(el, "imagen", "logo", "logoUrl");
            String precioStr = leerAtributoOElemento(el, "precio", "monto", "importe");

            BigDecimal precio = null;
            if (precioStr != null && !precioStr.isBlank()) {
                try {
                    precio = new BigDecimal(precioStr.replaceAll("[^0-9.]", ""));
                } catch (NumberFormatException ignored) {
                    precio = null;
                }
            }

            lista.add(ProductoDTO.builder()
                    .id(id != null ? id : "PROD-" + (i + 1))
                    .idServicio(idServicio != null ? idServicio : "SERVICIO")
                    .sku(id)
                    .nombre(nombre != null ? nombre : "Servicio " + (i + 1))
                    .descripcion(descripcion)
                    .categoria(categoria != null ? categoria : "Servicios")
                    .logoUrl(logo)
                    .precio(precio)
                    .activo(Boolean.TRUE)
                    .build());
        }

        ProductoListResponse response = ProductoListResponse.builder()
                .status(200)
                .message("OK")
                .productos(lista)
                .build();
        enriquecerMetadataProductos(response);
        return response;
    }

    private String leerAtributoOElemento(Element el, String... nombres) {
        for (String n : nombres) {
            if (el.hasAttribute(n) && !el.getAttribute(n).isBlank()) {
                return el.getAttribute(n).trim();
            }
            NodeList list = el.getElementsByTagName(n);
            if (list.getLength() > 0 && list.item(0).getTextContent() != null && !list.item(0).getTextContent().isBlank()) {
                return list.item(0).getTextContent().trim();
            }
        }
        return null;
    }

    private void enriquecerMetadataProductos(ProductoListResponse response) {
        if (response.getProductos() == null) {
            return;
        }
        for (ProductoDTO p : response.getProductos()) {
            String cat = (p.getCategoria() != null ? p.getCategoria() : "").toUpperCase();
            String serv = (p.getIdServicio() != null ? p.getIdServicio() : "").toUpperCase();
            boolean esTelefonia = cat.contains("TELEF") || cat.contains("TIEMPO AIRE") || cat.contains("RECARGA")
                    || serv.contains("TELEF") || serv.contains("TELCEL") || serv.contains("ATT") || serv.contains("MOVISTAR");

            if (p.getTipoReferencia() == null) {
                p.setTipoReferencia(esTelefonia ? "TELEFONO" : "REFERENCIA_SERVICIO");
            }
            if (p.getFormatoReferencia() == null) {
                p.setFormatoReferencia(esTelefonia
                        ? "Número telefónico de 10 dígitos numéricos"
                        : "Referencia de servicio de 6 a 30 caracteres alfanuméricos");
            }
            if (p.getLongitudMinReferencia() == null) {
                p.setLongitudMinReferencia(esTelefonia ? 10 : 6);
            }
            if (p.getLongitudMaxReferencia() == null) {
                p.setLongitudMaxReferencia(esTelefonia ? 10 : 30);
            }
        }
    }

    private String construirHeaderBearer() {
        if (gestoPagoTokenService != null) {
            Optional<GestoPagoToken> tokenActivo = gestoPagoTokenService.obtenerTokenActivo(idDistribuidor, codigoDispositivo);
            if (tokenActivo.isPresent() && tokenActivo.get().getToken() != null && !tokenActivo.get().getToken().isBlank()) {
                String dbToken = tokenActivo.get().getToken().trim();
                return dbToken.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())
                        ? dbToken
                        : BEARER_PREFIX + dbToken;
            }
        }

        if (apiToken == null || apiToken.trim().isEmpty()) {
            log.error("No se encontró Bearer Token configurado en la propiedad 'gestopago.productos.token'");
            throw new ServiceAuthenticationException("Bearer Token no configurado en la aplicación");
        }

        String tokenLimpio = apiToken.trim();
        return tokenLimpio.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())
                ? tokenLimpio
                : BEARER_PREFIX + tokenLimpio;
    }

    private String sanitizarMensaje(String message) {
        if (message == null) {
            return "";
        }
        return message
                .replaceAll("(?i)(bearer\\s+[\\w.-]+)", BEARER_PREFIX + "***")
                .replaceAll("(?i)(password|token|secret)=[^&\\s]+", "$1=***");
    }
}
