# Plataforma de Pagos de Servicios — GestoPago (Web + Móvil Flutter + API REST)

**Propietario del Proyecto:** Gerardo Manzano

Solución integral multiplataforma para la consulta del catálogo de productos y servicios de **GestoPago**, validación de referencias, procesamiento seguro de pagos con idempotencia y conciliación, e historial de transacciones compartido entre **Aplicación Web Responsiva (PWA)** y **Aplicación Móvil Flutter** utilizando las mismas credenciales JWT.

---

## Estructura del Monorepo

```text
Pwa-Prueba/
├── backend/                     # API REST Spring Boot 3.3.6 / Java 17 / PostgreSQL / Flyway / OpenFeign
├── frontend-web/                # Aplicación Web Responsiva (PWA) en React 18 + Vite
├── mobile-flutter/              # Aplicación Móvil en Flutter 3 + Dart (Material Design 3)
├── render.yaml                  # Blueprint de despliegue para Render (Backend + Web + PostgreSQL)
├── DOCUMENTACION_ARQUITECTURA.md # Documento técnico de arquitectura, seguridad y APIs consumidas
└── README.md
```

---

## Funcionalidades Compartidas (Paridad 100% Web y Móvil)

1. **Autenticación Compartida (`/auth/register`, `/auth/login`, `/auth/me`, `/auth/logout`)**:
   - Registro con Onboarding completo de cliente persona física y creación automática de cuenta bancaria (`CTA-XXXXXXXXXX`, saldo inicial `$1,000.00`).
   - Validaciones estrictas para México: nombres y apellidos de **2 a 70 caracteres**, CURP (18 caracteres RENAPO), RFC (13 caracteres SAT), edad de 18 a 120 años, correo electrónico, teléfono de 10 dígitos, código postal de 5 dígitos y contraseña segura (BCrypt).
   - Sesiones protegidas con JWT firmado y cierre de sesión real con revocación en base de datos (`revoked_tokens`).
2. **Catálogo Dinámico de Productos (`GET /productos`)**:
   - Consumo en tiempo real de `GET /sistema/service/getProductList.do` de GestoPago (soporte JSON y XML, renovación automática del token en `gestopago_tokens`), con búsqueda, filtro por categoría, logotipos, descripción y precios.
3. **Consulta y Validación de Referencias (`POST /transacciones/validar-referencia`)**:
   - Valida formato según el servicio seleccionado (10 dígitos para telefonía/recargas, 6 a 30 caracteres alfanuméricos para servicios) y bloquea el paso al pago si la referencia es inválida.
4. **Confirmación y Procesamiento de Pagos (`POST /transacciones/pagar`)**:
   - Resumen de operación, confirmación explícita del usuario, bloqueo pesimista (`PESSIMISTIC_WRITE`), idempotencia, consumo real de `sendTx.do` y diferenciación clara entre `COMPLETADA`, `RECHAZADA` y `PENDIENTE_CONCILIACION`.
5. **Historial de Pagos del Usuario Autenticado (`GET /transacciones/mis-transacciones`)**:
   - Muestra únicamente las transacciones del usuario autenticado (con logotipo, fecha, referencia, monto, folio y estado) y vista de detalle por transacción.

---

## Ejecución Local

### 1. Backend (Spring Boot — Puerto `8081`)
```powershell
cd backend
$env:JAVA_HOME = "C:\Users\gerar\.jdks\corretto-21.0.12.1"
.\gradlew.bat bootRun
```
Swagger UI: `http://localhost:8081/swagger-ui/index.html`

### 2. Frontend Web PWA (React + Vite — Puerto `5173`)
```powershell
cd frontend-web
npm install
npm run dev
```
*(Puedes configurar la URL del backend de Render en `.env` con `VITE_API_URL=https://tu-backend.onrender.com` o desde el botón "Configurar URL de Servidor" en el login).*

### 3. App Móvil Flutter (Material Design 3)
```powershell
cd mobile-flutter
flutter pub get
flutter run --dart-define=API_URL=https://tu-backend.onrender.com
```
*(En emulador Android apunta automáticamente a `http://10.0.2.2:8081`, y también incluye opción en pantalla para cambiar la URL al servidor de Render).*

---

## Despliegue en Render (Necesario para IP autorizada de GestoPago)

GestoPago valida la IP de origen para el distribuidor `83` (`GPS83-TPV-17`). Al desplegar `backend/` en **Render** (Docker Web Service) conectado a PostgreSQL de Render:
1. Sube este monorepo a tu repositorio de GitHub.
2. En Render selecciona **New + → Blueprint** (usando `render.yaml`) o crea manualmente:
   - **PostgreSQL** (`gesto_pago`)
   - **Web Service (Docker)** con `Root Directory = backend` y variables `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `GESTOPAGO_AUTH_PASSWORD`
   - **Static Site** con `Root Directory = frontend-web`, `Build Command = npm install && npm run build`, `Publish Directory = dist` y `VITE_API_URL = https://<tu-backend>.onrender.com`
3. Apunta la App Flutter a `https://<tu-backend>.onrender.com`.
