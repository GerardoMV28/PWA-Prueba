# Proyecto Integrador: API de Onboarding de Clientes y Pasarela Financiera GestoPago

**Propietario del Proyecto:** Gerardo Manzano

![Java](https://img.shields.io/badge/Java-17%2B-orange?style=flat&logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.6-green?style=flat&logo=springboot)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15%2B-blue?style=flat&logo=postgresql)
![OpenAPI](https://img.shields.io/badge/Swagger-OpenAPI_3.0-brightgreen?style=flat&logo=swagger)

API REST desarrollada con Spring Boot para gestionar el ciclo completo de **onboarding de clientes personas físicas**, la administración de **cuentas bancarias**, la consulta del **catálogo externo de productos** y el procesamiento seguro de **transacciones financieras y conciliación** con la pasarela **GestoPago**.

---

## Tabla de Contenidos

- [Características Principales](#características-principales)
- [Arquitectura del Proyecto](#arquitectura-del-proyecto)
- [Tecnologías Utilizadas](#tecnologías-utilizadas)
- [Modelo de Base de Datos](#modelo-de-base-de-datos)
- [Reglas de Negocio](#reglas-de-negocio)
- [Requisitos Previos y Ejecución](#requisitos-previos-y-ejecución)
- [Endpoints REST](#endpoints-rest)
- [Manejo Centralizado de Excepciones](#manejo-centralizado-de-excepciones)
- [Documentación Complementaria](#documentación-complementaria)

---

## Características Principales

### 1. Onboarding de Clientes Personas Físicas y Cuentas
- Registro integral de datos personales, contacto, domicilio e información laboral.
- Validación de formato de CURP, RFC, correo electrónico, teléfono móvil (10 dígitos) y código postal (5 dígitos).
- Validación de mayoría de edad (18 años o más) y unicidad de CURP, RFC y correo electrónico.
- Creación automática de cuenta bancaria con formato `CTA-XXXXXXXXXX`, estatus `ACTIVA` y saldo inicial de `$1,000.00`.
- Actualización de información respetando la inmutabilidad de CURP, RFC y número de cuenta.
- Baja lógica del cliente (`activo = false`) y desactivación automática de la cuenta (`estatus = INACTIVA`).
- Consultas por ID, CURP, RFC, correo electrónico, estado activo y rango de fechas de registro.

### 2. Gestión Automática de Tokens GestoPago
- Autenticación programada (`@Scheduled`) contra `POST /sistema/app/jwt-gp/authenticate/`.
- Persistencia y actualización del token activo en PostgreSQL mediante MapStruct.

### 3. Integración con Catálogo de Productos (`getProductList.do`)
- Cliente HTTP declarativo con Spring Cloud OpenFeign y autenticación Bearer Token.
- Decodificación tipada de errores HTTP (`401`, `403`, `408`, `504`, `4xx`, `5xx`), timeouts configurables y sanitización de logs.

### 4. Transacciones Financieras y Conciliación (`sendTx.do`)
- Control de idempotencia mediante clave única `idempotencyKey`.
- Control de concurrencia con bloqueo pesimista (`PESSIMISTIC_WRITE`) sobre la cuenta bancaria.
- Débito preventivo de saldo y validación de catálogo y montos.
- Reverso automático inmediato ante rechazo explícito del proveedor o errores `4xx`.
- Retención de saldo en estado `PENDIENTE_CONCILIACION` ante timeouts o fallas de comunicación (sin reversos ciegos).
- Conciliación manual mediante endpoint dedicado (`CONFIRMAR`, `REVERSAR` o `CONSULTAR`).

### 5. Módulo Base de Personas
- Operaciones base de alta, actualización y eliminación sobre la tabla `personas`.

---

## Arquitectura del Proyecto

```text
com.proyecto.servicios
├── App.java                         # Punto de entrada Spring Boot
├── client/                          # Clientes OpenFeign (Auth, Productos, Transacciones)
├── config/                          # Configuración de BD (Hikari/JPA), Flyway, Feign y OpenAPI
├── controller/                      # Controladores REST y GlobalExceptionHandler
├── entity/                          # Entidades JPA (gestopago, onboarding, sf, transaccion)
├── exception/                       # Excepciones de dominio y de integración externa
├── mapper/                          # Mappers MapStruct
├── model/                           # DTOs de entrada/salida con validaciones Bean Validation
├── repositorys/                     # Repositorios Spring Data JPA
└── service/                         # Contratos de servicio e implementaciones (Impl)
```

---

## Tecnologías Utilizadas

| Tecnología | Uso |
|---|---|
| Java 17+ | Lenguaje base |
| Spring Boot 3.3.6 | Framework principal |
| Spring Cloud OpenFeign 4.1.4 | Consumo declarativo de APIs externas |
| Spring Data JPA & Hibernate | Persistencia ORM y bloqueo pesimista |
| PostgreSQL 15+ | Base de datos relacional |
| Flyway | Migraciones versionadas (`V1` a `V4`) |
| MapStruct & Lombok | Mapeo de objetos y reducción de boilerplate |
| SpringDoc OpenAPI / Swagger UI | Documentación interactiva de la API |
| JUnit 5, Mockito & JaCoCo | Pruebas unitarias y cobertura de código |
| Gradle 8.13 & Docker | Construcción y contenerización |

---

## Modelo de Base de Datos

Las migraciones se ejecutan automáticamente al iniciar la aplicación mediante Flyway (`src/main/resources/db/migration/`):
- `V1__create_gestopago_tokens.sql`: Tabla `gestopago_tokens`.
- `V2__create_onboarding_schema.sql`: Tablas `domicilios`, `clientes` y `cuentas` con índices y llaves foráneas.
- `V3__create_transacciones_schema.sql`: Tabla `transacciones` con índices de auditoría e idempotencia.
- `V4__create_personas_table.sql`: Tabla `personas`.

También se incluyen los entregables DDL en la raíz: `schema_onboarding.sql` y `schema_transacciones.sql`.

---

## Reglas de Negocio

| Regla | Comportamiento |
|---|---|
| **Mayoría de edad** | Todo cliente registrado debe tener al menos 18 años cumplidos. |
| **Unicidad** | CURP, RFC y correo electrónico deben ser únicos en el sistema. |
| **Inmutabilidad** | `PUT /clientes/{id}` nunca altera CURP, RFC ni número de cuenta. |
| **Cuenta automática** | Cada alta genera una cuenta `CTA-XXXXXXXXXX` activa con `$1,000.00`. |
| **Baja lógica** | `DELETE /clientes/{id}` desactiva al cliente y marca su cuenta como `INACTIVA`. |
| **Idempotencia** | No se permiten cobros duplicados para la misma `idempotencyKey`. |
| **Protección ante Timeout** | Ante timeout con GestoPago el saldo queda retenido en `PENDIENTE_CONCILIACION`. |

---

## Requisitos Previos y Ejecución

### Requisitos
- JDK 17 o superior (compatible con Java 21 compilando a bytecode Java 17).
- PostgreSQL 15+ con la base de datos `gesto_pago` creada.
- Variables de entorno (opcionales, con valores por defecto locales en `application.properties`):
  - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
  - `GESTOPAGO_PRODUCTOS_TOKEN`, `GESTOPAGO_TX_TOKEN`

### Compilar y ejecutar pruebas
```powershell
.\gradlew.bat clean test
```

### Ejecutar la aplicación
```powershell
.\gradlew.bat bootRun
```

### Swagger UI
Con la aplicación activa, abre en tu navegador:
```text
http://localhost:8081/swagger-ui/index.html
```

---

## Endpoints REST

### Clientes (`/clientes`)
| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/clientes` | Registrar cliente y crear cuenta bancaria automática |
| `GET` | `/clientes` | Listar todos los clientes |
| `GET` | `/clientes/{id}` | Consultar cliente por ID |
| `GET` | `/clientes/curp/{curp}` | Consultar cliente por CURP |
| `GET` | `/clientes/rfc/{rfc}` | Consultar cliente por RFC |
| `GET` | `/clientes/correo/{correo}` | Consultar cliente por correo electrónico |
| `GET` | `/clientes/activos` | Listar clientes activos |
| `GET` | `/clientes/rango-fechas` | Buscar clientes por rango de fechas (`inicio`, `fin`) |
| `PUT` | `/clientes/{id}` | Actualizar datos modificables del cliente |
| `DELETE` | `/clientes/{id}` | Baja lógica del cliente y desactivación de su cuenta |

### Cuentas (`/cuentas`)
| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/cuentas/{numeroCuenta}` | Consultar detalle de cuenta |
| `GET` | `/cuentas/{numeroCuenta}/saldo` | Consultar saldo disponible |
| `GET` | `/cuentas/activas` | Listar cuentas activas |

### Productos (`/productos`)
| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/productos` | Consultar catálogo de productos en GestoPago |

### Transacciones (`/transacciones`)
| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/transacciones/pagar` | Ejecutar pago de servicio/recarga con débito e idempotencia |
| `GET` | `/transacciones/{folio}` | Consultar transacción por folio UUID |
| `GET` | `/transacciones/cuenta/{numeroCuenta}` | Consultar historial por cuenta |
| `GET` | `/transacciones/cliente/{clienteId}` | Consultar historial por cliente |
| `POST` | `/transacciones/{folio}/conciliar` | Conciliar transacción (`CONFIRMAR`, `REVERSAR`, `CONSULTAR`) |

### Personas (`/personas`)
| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/personas` | Crear persona |
| `PUT` | `/personasActualiza` | Actualizar persona por nombre |
| `PUT` | `/personasElimina` | Eliminar persona por nombre |

---

## Manejo Centralizado de Excepciones

`GlobalExceptionHandler` estandariza todas las respuestas de error:
- `400 Bad Request`: Errores de validación Bean Validation o `BusinessException`.
- `401 Unauthorized`: `ServiceAuthenticationException`.
- `404 Not Found`: `ClienteNoEncontradoException` / `TransaccionNoEncontradaException`.
- `409 Conflict`: `TransaccionDuplicadaException`.
- `422 Unprocessable Entity`: `SaldoInsuficienteException`.
- `502 Bad Gateway`: `ServiceResponseException`.
- `503 Service Unavailable`: `ServiceCommunicationException`.
- `504 Gateway Timeout`: `ServiceTimeoutException`.
- `500 Internal Server Error`: Errores no controlados.

---

## Documentación Complementaria

- [DOCUMENTACION_INTEGRACION.md](DOCUMENTACION_INTEGRACION.md): Detalle técnico de la integración con `getProductList.do`.
- [DOCUMENTACION_SENDTX.md](DOCUMENTACION_SENDTX.md): Diseño transaccional, análisis de riesgos y flujo de conciliación de `sendTx.do`.
