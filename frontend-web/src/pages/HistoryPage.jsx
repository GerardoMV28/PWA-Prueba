import React, { useCallback, useEffect, useState } from 'react';
import { AlertCircle, Eye, Filter, RefreshCw, X } from 'lucide-react';
import { extraerMensajeError, transaccionesApi } from '../api/apiClient';
import { ServiceLogo } from '../components/ServiceLogo';
import { StatusBadge } from '../components/StatusBadge';
import { esFechaRealCalendario, formatearMoneda } from '../utils/validators';

export function HistoryPage() {
  const [transacciones, setTransacciones] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [detalle, setDetalle] = useState(null);
  const [desde, setDesde] = useState('');
  const [hasta, setHasta] = useState('');

  const cargarHistorial = useCallback(async (fDesde = '', fHasta = '') => {
    setError('');
    if (fDesde && !esFechaRealCalendario(fDesde)) {
      setError('La fecha "Desde" no es una fecha real de calendario (AAAA-MM-DD).');
      return;
    }
    if (fHasta && !esFechaRealCalendario(fHasta)) {
      setError('La fecha "Hasta" no es una fecha real de calendario (AAAA-MM-DD).');
      return;
    }
    if (fDesde && fHasta && fHasta < fDesde) {
      setError('La fecha "Hasta" debe ser mayor o igual a la fecha "Desde".');
      return;
    }

    setLoading(true);
    try {
      const params = {};
      if (fDesde) params.desde = fDesde;
      if (fHasta) params.hasta = fHasta;
      const lista = await transaccionesApi.misTransacciones(params);
      setTransacciones(Array.isArray(lista) ? lista : []);
    } catch (err) {
      setError(extraerMensajeError(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    cargarHistorial();
  }, [cargarHistorial]);

  const abrirDetalle = async (tx) => {
    try {
      const fresh = await transaccionesApi.detalleFolio(tx.folio);
      setDetalle(fresh);
    } catch {
      setDetalle(tx);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Historial de Pagos</h1>
          <p className="page-subtitle">Operaciones registradas exclusivamente en tu cuenta autenticada</p>
        </div>
        <button className="btn btn-outline" onClick={() => cargarHistorial(desde, hasta)} disabled={loading}>
          <RefreshCw size={16} /> Actualizar
        </button>
      </div>

      <div className="card" style={{ marginBottom: '1.2rem' }}>
        <div className="grid-2" style={{ alignItems: 'end' }}>
          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label" htmlFor="filtro-desde">Desde (AAAA-MM-DD)</label>
            <input id="filtro-desde" type="date" className="form-input" value={desde} onChange={(e) => setDesde(e.target.value)} />
          </div>
          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label" htmlFor="filtro-hasta">Hasta (AAAA-MM-DD)</label>
            <input id="filtro-hasta" type="date" className="form-input" value={hasta} onChange={(e) => setHasta(e.target.value)} />
          </div>
        </div>
        <div style={{ display: 'flex', gap: '0.6rem', marginTop: '0.9rem', flexWrap: 'wrap' }}>
          <button className="btn btn-primary" onClick={() => cargarHistorial(desde, hasta)}>
            <Filter size={15} /> Filtrar por fechas
          </button>
          {(desde || hasta) && (
            <button className="btn btn-outline" onClick={() => { setDesde(''); setHasta(''); cargarHistorial('', ''); }}>
              Limpiar filtros
            </button>
          )}
        </div>
      </div>

      {error && (
        <div className="alert alert-error">
          <AlertCircle size={18} /> <span>{error}</span>
        </div>
      )}

      {loading ? (
        <div className="card" style={{ textAlign: 'center', padding: '2.5rem' }}>Cargando historial...</div>
      ) : transacciones.length === 0 ? (
        <div className="card" style={{ textAlign: 'center', padding: '2.5rem', color: '#5f7188' }}>
          No se encontraron pagos registrados con los filtros actuales.
        </div>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.85rem' }}>
          {transacciones.map((tx) => (
            <div className="card" key={tx.folio} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '1rem', flexWrap: 'wrap' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.9rem' }}>
                <ServiceLogo logoUrl={tx.logoProveedor} nombre={tx.nombreProducto || tx.idServicio} size={48} />
                <div>
                  <div style={{ fontWeight: 700 }}>{tx.nombreProducto || tx.idProducto}</div>
                  <div style={{ fontSize: '0.84rem', color: '#5f7188' }}>
                    Fecha: {tx.fechaHora || '—'} • Ref: {tx.referencia}
                  </div>
                  <div style={{ fontSize: '0.8rem', color: '#5f7188' }}>Folio: {tx.folio}</div>
                </div>
              </div>

              <div style={{ display: 'flex', alignItems: 'center', gap: '1rem', flexWrap: 'wrap' }}>
                <div style={{ textAlign: 'right' }}>
                  <div style={{ fontWeight: 700, fontSize: '1.08rem', color: '#0f4c81' }}>
                    {formatearMoneda(tx.monto)}
                  </div>
                  <StatusBadge estatus={tx.estatus} />
                </div>
                <button className="btn btn-outline" onClick={() => abrirDetalle(tx)}>
                  <Eye size={16} /> Detalle
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      {detalle && (
        <div className="modal-backdrop" onClick={() => setDetalle(null)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem' }}>
              <h2 style={{ fontSize: '1.15rem' }}>Detalle de Transacción</h2>
              <button className="btn btn-outline" style={{ padding: '0.35rem 0.6rem' }} onClick={() => setDetalle(null)}>
                <X size={16} />
              </button>
            </div>

            <div style={{ display: 'flex', alignItems: 'center', gap: '0.85rem', marginBottom: '1rem' }}>
              <ServiceLogo logoUrl={detalle.logoProveedor} nombre={detalle.nombreProducto} size={52} />
              <div>
                <div style={{ fontWeight: 700 }}>{detalle.nombreProducto}</div>
                <StatusBadge estatus={detalle.estatus} />
              </div>
            </div>

            <div className="detail-row"><span>Folio</span><strong>{detalle.folio}</strong></div>
            <div className="detail-row"><span>Servicio</span><span>{detalle.idServicio}</span></div>
            <div className="detail-row"><span>Producto</span><span>{detalle.idProducto}</span></div>
            <div className="detail-row"><span>Referencia</span><strong>{detalle.referencia}</strong></div>
            <div className="detail-row"><span>Importe</span><strong>{formatearMoneda(detalle.monto)}</strong></div>
            <div className="detail-row"><span>Fecha</span><span>{detalle.fechaHora}</span></div>
            <div className="detail-row"><span>Cuenta</span><span>{detalle.numeroCuenta}</span></div>
            <div className="detail-row"><span>Saldo Anterior</span><span>{formatearMoneda(detalle.saldoAnterior)}</span></div>
            <div className="detail-row"><span>Saldo Posterior</span><strong>{formatearMoneda(detalle.saldoPosterior)}</strong></div>
            {detalle.folioProveedor && <div className="detail-row"><span>Folio Proveedor</span><strong>{detalle.folioProveedor}</strong></div>}
            {detalle.autorizacionProveedor && <div className="detail-row"><span>Autorización</span><strong>{detalle.autorizacionProveedor}</strong></div>}
            {detalle.mensaje && <div className="detail-row"><span>Mensaje</span><span>{detalle.mensaje}</span></div>}
            {detalle.motivoFalla && <div className="detail-row"><span>Observación</span><span>{detalle.motivoFalla}</span></div>}
          </div>
        </div>
      )}
    </div>
  );
}
