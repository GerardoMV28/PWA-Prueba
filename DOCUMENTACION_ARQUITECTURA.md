# Documento Técnico de Arquitectura e Integración — Plataforma GestoPago

**Propietario del Proyecto:** Gerardo Manzano

## 1. Arquitectura General

La solución implementa una arquitectura cliente-servidor desacoplada con **un único backend REST** y **dos clientes independientes** (Web PWA y Móvil Flutter) que comparten las mismas credenciales, lógica de negocio y estado transaccional:

```text
  +-------------------------+           +-------------------------+
  |  Frontend Web (PWA)     |           |  App Móvil (Flutter)    |
  |  React 18 + Vite        |           |  Dart + Material 3      |
  +-----------+-------------+           +-----------+-------------+
              |  HTTPS / REST + Bearer JWT          |
              +------------------+------------------+
                                 v
            +----------------------------------------+
            |   Backend API REST (Spring Boot 3.3.6) |
            |   Desplegado en Render (Docker)        |
            |   - Auth JWT + BCrypt + Logout real    |
            |   - Onboarding & Cuentas               |
            |   - Validación de Referencias          |
            |   - Transacciones (Idempotencia/Lock)  |
            +----------+------------------+----------+
                       |                  |
        Spring Data JPA + Flyway   OpenFeign + Bearer Token
                       v                  v
            +------------------+   +---------------------------+
            |  PostgreSQL 17   |   |  Pasarela GestoPago       |
            |  (gesto_pago)    |   |  - authenticate/          |
            |  V1..V5 Flyway   |   |  - getProductList.do      |
            +------------------+   |  - sendTx.do              |
                                   +---------------------------+
```

---

## 2. Servicios Consumidos y Expuestos

### Servicios Externos de GestoPago
| Operación | Método y Ruta | Uso |
|---|---|---|
| Autenticación distribuidor | `POST /sistema/app/jwt-gp/authenticate/` | Renovación programada (`@Scheduled`) del token JWT en tabla `gestopago_tokens`. |
| Catálogo de productos | `GET /sistema/service/getProductList.do` | Obtención dinámica de productos, categorías, precios y logotipos (soporte JSON y XML). |
| Envío de transacción | `POST /sistema/service/sendTx.do` | Procesamiento real de pago de servicios/recargas con folio y código de autorización. |

### API REST Interna Consumida por Web y Flutter
| Módulo | Método y Ruta | Seguridad | Descripción |
|---|---|---|---|
| Autenticación | `POST /auth/register` | Pública | Registro de usuario + onboarding cliente + cuenta bancaria (`$1,000.00`). |
| Autenticación | `POST /auth/login` | Pública | Inicio de sesión con usuario o correo y contraseña (devuelve JWT). |
| Autenticación | `GET /auth/me` | JWT | Datos actualizados del usuario y saldo disponible. |
| Autenticación | `POST /auth/logout` | JWT | Cierre de sesión con revocación del token en `revoked_tokens`. |
| Catálogo | `GET /productos` | Pública / JWT | Catálogo dinámico de GestoPago con metadatos de referencia. |
| Referencias | `POST /transacciones/validar-referencia` | Pública / JWT | Validación de formato y servicio antes de habilitar el pago. |
| Pagos | `POST /transacciones/pagar` | JWT (titularidad) | Débito preventivo, bloqueo pesimista, idempotencia y envío a `sendTx.do`. |
| Historial | `GET /transacciones/mis-transacciones` | JWT | Historial filtrado exclusivamente para el usuario autenticado. |
| Historial | `GET /transacciones/mis-transacciones/{folio}` | JWT | Detalle de transacción propia validando titularidad. |
| Conciliación | `POST /transacciones/{folio}/conciliar` | API | Resolución `CONFIRMAR` / `REVERSAR` de operaciones `PENDIENTE_CONCILIACION`. |

---

## 3. Reglas de Validación (Backend + Web + Flutter)

- **Nombres y apellidos (estándar México):** mínimo **2 caracteres** y máximo **70 caracteres**, solo letras y espacios simples.
- **CURP:** 18 caracteres con expresión regular oficial RENAPO.
- **RFC:** 13 caracteres con expresión regular SAT.
- **Fecha de nacimiento:** fecha pasada, edad entre **18 y 120 años**.
- **Teléfono móvil / alternativo:** exactamente 10 dígitos numéricos.
- **Código postal:** exactamente 5 dígitos numéricos.
- **Contraseña:** 8 a 72 caracteres, al menos una mayúscula, una minúscula, un dígito y un carácter especial; almacenada con hash **BCrypt**.
- **Referencias de servicio:** 10 dígitos numéricos para telefonía/recargas; 6 a 30 caracteres alfanuméricos sin espacios para servicios generales; se rechazan secuencias repetidas o solo ceros.

---

## 4. Seguridad y Resiliencia

- **Protección de sesiones:** JWT firmado con HMAC-SHA256 (`APP_JWT_SECRET` por variable de entorno) y revocación en base de datos al hacer logout.
- **Aislamiento de historial:** `/transacciones/mis-transacciones` extrae `clienteId` directamente del JWT verificado, impidiendo consultar transacciones ajenas.
- **Consistencia financiera:** bloqueo pesimista sobre `cuentas`, idempotencia única por petición, reverso automático solo ante rechazo explícito y retención `PENDIENTE_CONCILIACION` ante timeouts/fallos de red.
- **Sin secretos en código fuente:** credenciales de BD, JWT y GestoPago desacopladas mediante variables de entorno.
