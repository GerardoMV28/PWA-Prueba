# Documentación Técnica: Integración del Catálogo de Productos GestoPago

**Propietario del Proyecto:** Gerardo Manzano

## 1. Resumen de la Solución
Se implementó la integración con el servicio externo de catálogo de productos (`GET /sistema/service/getProductList.do`) utilizando **Spring Boot 3.3.6**, **Java 17** y **Spring Cloud OpenFeign**. La integración incorpora autenticación desacoplada por **Bearer Token**, decodificación de errores HTTP, registro sanitizado de trazas y pruebas unitarias automatizadas.

---

## 2. Componentes de la Integración

```text
src/main/java/com/proyecto/servicios/
├── client/
│   └── GestoPagoProductoClient.java          # Cliente declarativo OpenFeign
├── config/
│   ├── FeignClientConfig.java                # Timeouts, Logger.Level.BASIC y ErrorDecoder
│   └── FeignErrorDecoder.java                # Traducción de códigos HTTP a excepciones tipadas
├── controller/
│   ├── ProductoController.java               # Endpoint REST GET /productos documentado en OpenAPI
│   └── GlobalExceptionHandler.java           # Manejador centralizado de respuestas de error
├── exception/
│   ├── ExternalServiceException.java         # Excepción base de servicios externos
│   ├── ServiceAuthenticationException.java   # 401 / 403
│   ├── ServiceTimeoutException.java          # 408 / 504 / SocketTimeout
│   ├── ServiceCommunicationException.java    # Errores de red / conexión
│   └── ServiceResponseException.java         # Respuestas remotas 4xx / 5xx
├── model/
│   ├── ErrorResponse.java                    # Estructura uniforme de error
│   └── producto/
│       ├── ProductoDTO.java                  # Modelo de producto individual
│       └── ProductoListResponse.java         # Modelo de respuesta del catálogo
└── service/
    ├── ProductoService.java                  # Contrato de negocio
    └── Impl/ProductoServiceImpl.java         # Validación de token, invocación y manejo seguro
```

---

## 3. Configuración y Seguridad del Bearer Token

Las propiedades están centralizadas en `src/main/resources/application.properties` con soporte para variables de entorno:

```properties
gestopago.productos.url=${gestopago.auth.url}
gestopago.productos.endpoint=/sistema/service/getProductList.do
gestopago.productos.token=${GESTOPAGO_PRODUCTOS_TOKEN:bearer_token_de_configuracion_12345}
gestopago.productos.connect-timeout=5000
gestopago.productos.read-timeout=10000
```

- **Sin duplicación del prefijo:** `ProductoServiceImpl` verifica si el token ya inicia con `Bearer ` (sin distinguir mayúsculas/minúsculas) antes de añadirlo.
- **Protección de credenciales en logs:** El nivel de Feign está en `Logger.Level.BASIC` (no imprime encabezados HTTP) y tanto el servicio como `FeignErrorDecoder` sanitizan patrones `Bearer ***`, `password=***`, `token=***` y `secret=***`.

---

## 4. Mapa de Excepciones y Códigos HTTP

| Escenario | Excepción | HTTP Retornado |
|---|---|---|
| Token ausente, `401` o `403` | `ServiceAuthenticationException` | `401 Unauthorized` |
| Timeout de conexión o lectura (`408`/`504`) | `ServiceTimeoutException` | `504 Gateway Timeout` |
| Host inalcanzable o error de red | `ServiceCommunicationException` | `503 Service Unavailable` |
| Respuesta remota fallida (`500`, respuesta nula, etc.) | `ServiceResponseException` | `502 Bad Gateway` |
| Error inesperado | `Exception` | `500 Internal Server Error` |

---

## 5. Cobertura de Pruebas Unitarias

- **`ProductoServiceImplTest` (8 pruebas):** escenario exitoso, prefijo `Bearer ` ya presente, token vacío, error `401`, `SocketTimeoutException`, fallo de red, error `500` y respuesta nula (`502`).
- **`ProductoControllerTest` (5 pruebas):** respuestas HTTP `200`, `401`, `504`, `503` y `502` validadas con `MockMvc` y `GlobalExceptionHandler`.

### Verificación local
```powershell
.\gradlew.bat test --tests "*Producto*"
```
