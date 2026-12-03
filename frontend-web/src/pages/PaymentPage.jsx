import React, { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { AlertCircle, CheckCircle2, Clock, RefreshCw, ShieldCheck, XCircle } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { authApi, extraerMensajeError, transaccionesApi } from '../api/apiClient';
import { ServiceLogo } from '../components/ServiceLogo';
import { StatusBadge } from '../components/StatusBadge';
import { formatearMoneda, REGEX, validarMontoDecimal, validarReferenciaLocal } from '../utils/validators';

export function PaymentPage() {
  const { state } = useLocation();
  const navigate = useNavigate();
  const { user, refrescarPerfil } = useAuth();

  const productoInicial = state?.producto || null;

  const [step, setStep] = useState(1); // 1: Referencia, 2: Confirmación + 2FA Google Authenticator, 3: Recibo
  const [idServicio, setIdServicio] = useState(productoInicial?.idServicio || productoInicial?.categoria || '');
  const [idProducto, setIdProducto] = useState(productoInicial?.id || '');
  const [nombreProducto, setNombreProducto] = useState(productoInicial?.nombre || '');
  const [logoProveedor, setLogoProveedor] = useState(productoInicial?.logoUrl || '');
  const [tipoReferencia] = useState(productoInicial?.tipoReferencia || 'REFERENCIA_SERVICIO');
  const [referencia, setReferencia] = useState('');
  const [monto, setMonto] = useState(productoInicial?.precio ? String(productoInicial.precio) : '');

  const [validando, setValidando] = useState(false);
  const [validacion, setValidacion] = useState(null);
  const [confirmado, setConfirmado] = useState(false);
  const [totpCode, setTotpCode] = useState('');
  const [pagando, setPagando] = useState(false);
  const [actualizandoEstado, setActualizandoEstado] = useState(false);
  const [error, setError] = useState('');
  const [resultado, setResultado] = useState(null);

  const handleValidarReferencia = async (e) => {
    e.preventDefault();
    setError('');
    setValidacion(null);

    if (!idServicio.trim() || !idProducto.trim()) {
      setError('Selecciona un servicio desde el catálogo o captura el ID de servicio y producto.');
      return;
    }

    const errLocal = validarReferenciaLocal(referencia, tipoReferencia);
    if (errLocal) {
      setError(errLocal);
      return;
    }

    setValidando(true);
    try {
      const resp = await transaccionesApi.validarReferencia({
        idServicio: idServicio.trim(),
        idProducto: idProducto.trim(),
        referencia: referencia.trim()
      });
      setValidacion(resp);
      if (resp.nombreProducto) setNombreProducto(resp.nombreProducto);
      if (resp.logoProveedor) setLogoProveedor(resp.logoProveedor);
      if (resp.montoFijo && resp.montoSugerido) {
        setMonto(String(resp.montoSugerido));
      }
      if (!resp.valida) {
        setError(resp.mensaje || 'La referencia no es válida. No es posible continuar.');
      }
    } catch (err) {
      setError(extraerMensajeError(err));
    } finally {
      setValidando(false);
    }
  };

  const irAConfirmacion = () => {
    setError('');
    if (!validacion?.valida) {
      setError('Debes validar correctamente la referencia antes de continuar.');
      return;
    }
    const errMonto = validarMontoDecimal(monto, 'El monto del pago');
    if (errMonto) {
      setError(errMonto);
      return;
    }
    const valorMonto = Number(monto);
    if (user?.saldoDisponible !== undefined && valorMonto > Number(user.saldoDisponible)) {
      setError(`Saldo insuficiente. Tu saldo disponible es ${formatearMoneda(user.saldoDisponible)}.`);
      return;
    }
    if (user?.montoOperacionMax && valorMonto > Number(user.montoOperacionMax)) {
      setError(`El monto excede tu límite de operación configurado (${formatearMoneda(user.montoOperacionMax)}).`);
      return;
    }
    setStep(2);
  };

  const handleConfirmarPago = async () => {
    setError('');
    if (!confirmado) {
      setError('Marca la casilla de confirmación explícita para autorizar el pago.');
      return;
    }
    if (!REGEX.OTP_6.test(totpCode.trim())) {
      setError('Ingresa el código de 6 dígitos de Google Authenticator para autorizar el pago.');
      return;
    }

    setPagando(true);
    try {
      // 1. Obtener X-Confirmation-Token (TTL 120 s, un solo uso) mediante Google Authenticator
      const conf = await authApi.confirm2Fa(totpCode.trim());
      // 2. Ejecutar pago con idempotencyKey y X-Confirmation-Token
      const idempotencyKey = `WEB-${user.clienteId}-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
      const resp = await transaccionesApi.pagar(
        {
          numeroCuenta: user.numeroCuenta,
          clienteId: user.clienteId,
          idServicio: idServicio.trim(),
          idProducto: idProducto.trim(),
          monto: Number(monto),
          referencia: referencia.trim(),
          idempotencyKey,
          logoProveedor: logoProveedor || null
        },
        conf.confirmationToken
      );
      setResultado(resp);
      setTotpCode('');
      setStep(3);
      await refrescarPerfil();
    } catch (err) {
      setError(extraerMensajeError(err));
    } finally {
      setPagando(false);
    }
  };

  const refrescarEstadoRecibo = async () => {
    if (!resultado?.folio) return;
    setActualizandoEstado(true);
    try {
      const updated = await transaccionesApi.detalleFolio(resultado.folio);
      setResultado(updated);
      await refrescarPerfil();
    } catch (err) {
      setError(extraerMensajeError(err));
    } finally {
      setActualizandoEstado(false);
    }
  };

  return (
    <div style={{ maxWidth: 740, margin: '0 auto' }}>
      <div className="page-header">
        <div>
          <h1 className="page-title">Pago de Servicios</h1>
          <p className="page-subtitle">Valida la referencia, autoriza con Google Authenticator y recibe tu comprobante</p>
        </div>
      </div>

      <div className="stepper">
        <div className={`step-pill ${step === 1 ? 'active' : 'done'}`}>1. Validar Referencia</div>
        <div className={`step-pill ${step === 2 ? 'active' : step > 2 ? 'done' : ''}`}>2. Confirmar con 2FA</div>
        <div className={`step-pill ${step === 3 ? 'active' : ''}`}>3. Resultado</div>
      </div>

      {error && (
        <div className="alert alert-error">
          <AlertCircle size={18} style={{ flexShrink: 0 }} />
          <span>{error}</span>
        </div>
      )}

      {step === 1 && (
        <div className="card">
          {productoInicial && (
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.9rem', marginBottom: '1.2rem', paddingBottom: '1rem', borderBottom: '1px solid #dde5ef' }}>
              <ServiceLogo logoUrl={logoProveedor} nombre={nombreProducto} size={56} />
              <div>
                <div style={{ fontWeight: 700, fontSize: '1.08rem' }}>{nombreProducto}</div>
                <div style={{ fontSize: '0.86rem', color: '#5f7188' }}>
                  Servicio: {idServicio} • Producto: {idProducto}
                </div>
              </div>
            </div>
          )}

          <form onSubmit={handleValidarReferencia} noValidate>
            {!productoInicial && (
              <div className="grid-2">
                <div className="form-group">
                  <label className="form-label">ID del Servicio *</label>
                  <input className="form-input" value={idServicio} onChange={(e) => { setIdServicio(e.target.value); setValidacion(null); }} placeholder="TELEFONIA, CFE, AGUA" />
                </div>
                <div className="form-group">
                  <label className="form-label">ID del Producto *</label>
                  <input className="form-input" value={idProducto} onChange={(e) => { setIdProducto(e.target.value); setValidacion(null); }} placeholder="PROD-01" />
                </div>
              </div>
            )}

            <div className="form-group">
              <label className="form-label">Referencia de Pago *</label>
              <input
                className="form-input"
                value={referencia}
                onChange={(e) => {
                  setReferencia(e.target.value);
                  setValidacion(null); // Invalida y exige revalidar si cambia la referencia
                }}
                placeholder={tipoReferencia === 'TELEFONO' ? 'Número a 10 dígitos (ej. 5512345678)' : 'Referencia sin espacios (4 a 60 caracteres)'}
                maxLength={60}
              />
              <span className="field-hint">
                {productoInicial?.formatoReferencia || 'Vigencia de validación: 300 s. Si cambias referencia o monto deberás revalidar.'}
              </span>
            </div>

            <div className="form-group">
              <label className="form-label">Monto a Pagar (MXN) *</label>
              <input
                className="form-input"
                type="text"
                inputMode="decimal"
                value={monto}
                disabled={Boolean(validacion?.montoFijo)}
                onChange={(e) => {
                  setMonto(e.target.value);
                  setValidacion(null); // Si cambia monto, exige revalidar
                }}
                placeholder="50.00"
              />
              {user?.montoOperacionMax && (
                <span className="field-hint">
                  Tu límite máximo por operación configurado es: {formatearMoneda(user.montoOperacionMax)}
                </span>
              )}
            </div>

            <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
              <button type="submit" className="btn btn-outline" disabled={validando}>
                <ShieldCheck size={17} />
                {validando ? 'Verificando referencia...' : 'Validar Referencia'}
              </button>

              <button
                type="button"
                className="btn btn-primary"
                disabled={!validacion?.valida}
                onClick={irAConfirmacion}
              >
                Continuar a Confirmación
              </button>
            </div>
          </form>

          {validacion && (
            <div className={`alert ${validacion.valida ? 'alert-success' : 'alert-error'}`} style={{ marginTop: '1rem', marginBottom: 0 }}>
              {validacion.valida ? <CheckCircle2 size={18} /> : <XCircle size={18} />}
              <div>
                <strong>{validacion.valida ? 'Referencia válida (vigencia 300 s)' : 'Referencia rechazada'}</strong>
                <div>{validacion.mensaje}</div>
              </div>
            </div>
          )}
        </div>
      )}

      {step === 2 && (
        <div className="card">
          <h2 style={{ fontSize: '1.15rem', marginBottom: '1rem' }}>Resumen y Confirmación con Google Authenticator</h2>

          <div className="detail-row"><span>Servicio / Producto</span><strong>{nombreProducto || idProducto}</strong></div>
          <div className="detail-row"><span>Categoría / Servicio</span><strong>{idServicio}</strong></div>
          <div className="detail-row"><span>Referencia Validada</span><strong>{referencia}</strong></div>
          <div className="detail-row"><span>Cuenta de Cargo</span><strong>{user?.numeroCuenta}</strong></div>
          <div className="detail-row"><span>Saldo Disponible</span><strong>{formatearMoneda(user?.saldoDisponible)}</strong></div>
          <div className="detail-row"><span>Importe Total</span><strong style={{ fontSize: '1.2rem', color: '#0f4c81' }}>{formatearMoneda(monto)}</strong></div>

          <div className="form-group" style={{ marginTop: '1.2rem' }}>
            <label className="form-label" htmlFor="pago-totp">Código de Google Authenticator (6 dígitos) *</label>
            <input
              id="pago-totp"
              className="form-input"
              type="text"
              inputMode="numeric"
              autoComplete="one-time-code"
              value={totpCode}
              onChange={(e) => setTotpCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
              placeholder="000000"
              maxLength={6}
              style={{ fontSize: '1.3rem', letterSpacing: 6, textAlign: 'center', fontWeight: 700, maxWidth: 260 }}
            />
            <span className="field-hint">Requerido para emitir el token de confirmación de un solo uso (TTL 120 s).</span>
          </div>

          <label style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', margin: '1rem 0 1.2rem', cursor: 'pointer', fontSize: '0.92rem' }}>
            <input type="checkbox" checked={confirmado} onChange={(e) => setConfirmado(e.target.checked)} />
            <span>Confirmo que los datos de la referencia y el importe son correctos y autorizo procesar el pago.</span>
          </label>

          <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
            <button type="button" className="btn btn-outline" onClick={() => setStep(1)} disabled={pagando}>
              Regresar
            </button>
            <button
              type="button"
              className="btn btn-success"
              onClick={handleConfirmarPago}
              disabled={!confirmado || totpCode.length !== 6 || pagando}
            >
              <ShieldCheck size={17} />
              {pagando ? 'Autorizando y procesando...' : 'Confirmar y Pagar Ahora'}
            </button>
          </div>
        </div>
      )}

      {step === 3 && resultado && (
        <div className="card">
          <div style={{ textAlign: 'center', marginBottom: '1.2rem' }}>
            {resultado.estatus === 'COMPLETADA' && <CheckCircle2 size={52} color="#0f7a4b" />}
            {resultado.estatus === 'RECHAZADA' && <XCircle size={52} color="#b42318" />}
            {resultado.estatus === 'PENDIENTE_CONCILIACION' && <Clock size={52} color="#b56500" />}

            <h2 style={{ marginTop: 10 }}>
              {resultado.estatus === 'COMPLETADA' && 'Pago Aplicado Exitosamente'}
              {resultado.estatus === 'RECHAZADA' && 'Pago Rechazado — Saldo Reversado'}
              {resultado.estatus === 'PENDIENTE_CONCILIACION' && 'Operación Por Confirmar / Pendiente'}
            </h2>
            <div style={{ marginTop: 8 }}>
              <StatusBadge estatus={resultado.estatus} />
            </div>
          </div>

          {resultado.estatus === 'PENDIENTE_CONCILIACION' && (
            <div className="alert alert-warn" style={{ justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap' }}>
              <span>
                No se recibió confirmación definitiva del proveedor. Tu saldo permanece protegido en estado <strong>PENDIENTE_CONCILIACION</strong>.
              </span>
              <button className="btn btn-outline" onClick={refrescarEstadoRecibo} disabled={actualizandoEstado}>
                <RefreshCw size={15} /> {actualizandoEstado ? 'Consultando...' : 'Actualizar Estado'}
              </button>
            </div>
          )}

          <div className="detail-row"><span>Folio de Operación</span><strong>{resultado.folio}</strong></div>
          {resultado.folioProveedor && <div className="detail-row"><span>Folio Proveedor</span><strong>{resultado.folioProveedor}</strong></div>}
          {resultado.autorizacionProveedor && <div className="detail-row"><span>Autorización</span><strong>{resultado.autorizacionProveedor}</strong></div>}
          <div className="detail-row"><span>Producto</span><strong>{resultado.nombreProducto}</strong></div>
          <div className="detail-row"><span>Referencia</span><strong>{resultado.referencia}</strong></div>
          <div className="detail-row"><span>Importe</span><strong>{formatearMoneda(resultado.monto)}</strong></div>
          <div className="detail-row"><span>Saldo Anterior</span><span>{formatearMoneda(resultado.saldoAnterior)}</span></div>
          <div className="detail-row"><span>Saldo Posterior</span><strong>{formatearMoneda(resultado.saldoPosterior)}</strong></div>
          {(resultado.mensaje || resultado.motivoFalla) && (
            <div className="detail-row"><span>Detalle</span><span>{resultado.mensaje || resultado.motivoFalla}</span></div>
          )}

          <div style={{ display: 'flex', gap: '0.75rem', marginTop: '1.25rem', flexWrap: 'wrap' }}>
            <button className="btn btn-primary" onClick={() => navigate('/historial')}>Ver Historial</button>
            <button className="btn btn-outline" onClick={() => navigate('/catalogo')}>Volver al Catálogo</button>
          </div>
        </div>
      )}
    </div>
  );
}
