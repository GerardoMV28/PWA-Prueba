# Documentación Técnica: Transacciones y Conciliación con GestoPago (`sendTx.do`)

**Propietario del Proyecto:** Gerardo Manzano

## 1. Objetivo y Alcance
Implementar el módulo de procesamiento transaccional para pagos de servicios y recargas contra la pasarela **GestoPago** (`POST /sistema/service/sendTx.do`), garantizando consistencia de saldos, control de concurrencia, idempotencia, protección ante timeouts y trazabilidad completa mediante un flujo de conciliación.

---

## 2. Mitigación de Riesgos Financieros

| Riesgo | Estrategia Implementada |
|---|---|
| **Concurrencia / Doble gasto** | Bloqueo pesimista (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) en `CuentaRepository.findByNumeroCuentaForUpdate`. |
| **Reintentos duplicados** | Clave `idempotency_key` con restricción `UNIQUE`. Si ya existe `COMPLETADA` devuelve el resultado original sin reenviar ni cobrar; si está `EN_PROCESO` o `PENDIENTE_CONCILIACION` responde `409 Conflict`. |
| **Timeout / Caída de red** | Regla de protección: **no se reversa el saldo ciegamente**. La transacción pasa a `PENDIENTE_CONCILIACION` hasta confirmar con el proveedor vía `POST /transacciones/{folio}/conciliar`. |
| **Rechazo explícito del proveedor** | Ante status distinto de `0`/`200` o HTTP `4xx`, el sistema restituye automáticamente el monto a la cuenta y registra estatus `RECHAZADA`. |
| **Manipulación de producto/monto** | Validación previa contra el catálogo en vivo (`ProductoService`) con respaldo en modo contingencia (`$0.01` - `$50,000.00`). |
| **Exposición de datos sensibles** | Enmascaramiento de número de cuenta (`CTA-******7890`) y referencia (`******5678`) en respuestas y logs, además de sanitización de tokens. |

---

## 3. Flujo Transaccional

```mermaid
sequenceDiagram
    autonumber
    actor Cliente
    participant Controller as TransaccionController
    participant Service as TransaccionServiceImpl
    participant DB as PostgreSQL
    participant GestoPago as GestoPago (sendTx.do)

    Cliente->>Controller: POST /transacciones/pagar
    Controller->>Service: procesarPagoServicio(request)
    Service->>DB: Verificar idempotencyKey
    alt Transacción ya COMPLETADA
        Service-->>Cliente: 200 OK (respuesta previa sin doble cargo)
    end
    Service->>Service: Validar producto y monto en catálogo
    Service->>DB: SELECT FOR UPDATE cuentas (Bloqueo pesimista)
    Service->>DB: Debitar saldo y registrar transacción (EN_PROCESO)
    Service->>GestoPago: POST /sistema/service/sendTx.do (Bearer Token)
    alt Aprobada (status 0 / 200)
        GestoPago-->>Service: Folio y autorización
        Service->>DB: Estatus = COMPLETADA
        Service-->>Cliente: 200 OK (COMPLETADA)
    else Rechazo explícito / HTTP 4xx
        GestoPago-->>Service: Código de rechazo
        Service->>DB: Restaurar saldo y Estatus = RECHAZADA
        Service-->>Cliente: 200 OK (RECHAZADA)
    else Timeout / Error de red / HTTP 5xx
        GestoPago-->>Service: Sin confirmación
        Service->>DB: Retener saldo y Estatus = PENDIENTE_CONCILIACION
        Service-->>Cliente: 200 OK (PENDIENTE_CONCILIACION)
    end
```

---

## 4. Estados de Transacción (`EstatusTransaccion`)

1. `INICIADA`: Intención inicial de pago.
2. `EN_PROCESO`: Débito preventivo aplicado, solicitud enviada al proveedor.
3. `COMPLETADA`: Confirmada por GestoPago o conciliada como exitosa.
4. `RECHAZADA`: Rechazada explícitamente por GestoPago con reverso automático de saldo.
5. `REVERTIDA`: Saldo devuelto tras conciliación manual (`REVERSAR`).
6. `PENDIENTE_CONCILIACION`: Sin confirmación del proveedor por timeout o fallo de comunicación; saldo retenido.

---

## 5. Endpoints y Ejemplos

| Método | Endpoint | Códigos HTTP |
|---|---|---|
| `POST` | `/transacciones/pagar` | `200`, `400`, `401`, `404`, `409`, `422`, `500` |
| `GET` | `/transacciones/{folio}` | `200`, `404` |
| `GET` | `/transacciones/cuenta/{numeroCuenta}` | `200` |
| `GET` | `/transacciones/cliente/{clienteId}` | `200` |
| `POST` | `/transacciones/{folio}/conciliar` | `200`, `400`, `404` |

### Ejemplo de Pago (`POST /transacciones/pagar`)
```json
{
  "numeroCuenta": "CTA-1234567890",
  "clienteId": 1,
  "idServicio": "TELEFONIA",
  "idProducto": "PROD-01",
  "monto": 50.00,
  "referencia": "5512345678",
  "idempotencyKey": "TX-REQ-20261202-001"
}
```

### Ejemplo de Conciliación (`POST /transacciones/{folio}/conciliar`)
```json
{
  "accion": "REVERSAR",
  "observaciones": "Proveedor confirmó que la operación no fue procesada"
}
```

---

## 6. Pruebas Automatizadas

- **`TransaccionServiceImplTest` (15 pruebas):** flujo exitoso, idempotencia completada y en proceso, validaciones de cuenta/titularidad/cliente/saldo/catálogo, reverso automático por rechazo, retención ante timeout y error de red, conciliación `CONFIRMAR`/`REVERSAR` y bloqueo de conciliación en estado final.
- **`TransaccionControllerTest` (7 pruebas):** códigos HTTP `200`, `400`, `404`, `409`, `422` y conciliación REST.

### Ejecución
```powershell
.\gradlew.bat clean test
```
