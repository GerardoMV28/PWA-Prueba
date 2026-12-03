import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { AlertCircle, ArrowRight, RefreshCw, Search } from 'lucide-react';
import { extraerMensajeError, productosApi } from '../api/apiClient';
import { ServiceLogo } from '../components/ServiceLogo';
import { formatearMoneda, validarBusquedaSegura } from '../utils/validators';

export function CatalogPage() {
  const navigate = useNavigate();
  const [productos, setProductos] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busqueda, setBusqueda] = useState('');
  const [searchError, setSearchError] = useState('');
  const [categoriaActiva, setCategoriaActiva] = useState('TODAS');

  const cargarCatalogo = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const resp = await productosApi.obtenerCatalogo();
      setProductos(Array.isArray(resp?.productos) ? resp.productos : []);
    } catch (err) {
      setError(extraerMensajeError(err));
      setProductos([]);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    cargarCatalogo();
  }, [cargarCatalogo]);

  const handleSearchChange = (value) => {
    const err = validarBusquedaSegura(value);
    setSearchError(err);
    if (!err) {
      setBusqueda(value);
    }
  };

  const categorias = useMemo(() => {
    const set = new Set(productos.map((p) => p.categoria || 'General'));
    return ['TODAS', ...Array.from(set)];
  }, [productos]);

  const filtrados = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return productos.filter((p) => {
      const matchCat = categoriaActiva === 'TODAS' || (p.categoria || 'General') === categoriaActiva;
      const matchTexto = !q
        || (p.nombre || '').toLowerCase().includes(q)
        || (p.descripcion || '').toLowerCase().includes(q)
        || (p.categoria || '').toLowerCase().includes(q)
        || (p.id || '').toLowerCase().includes(q);
      return matchCat && matchTexto;
    });
  }, [productos, busqueda, categoriaActiva]);

  const seleccionarServicio = (producto) => {
    navigate('/pagar', { state: { producto } });
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Catálogo de Productos y Servicios</h1>
          <p className="page-subtitle">Obtenido en tiempo real desde las APIs de GestoPago</p>
        </div>
        <button className="btn btn-outline" onClick={cargarCatalogo} disabled={loading}>
          <RefreshCw size={16} /> Actualizar catálogo
        </button>
      </div>

      <div className="card" style={{ marginBottom: '1.25rem' }}>
        <div className="form-group" style={{ marginBottom: '0.85rem' }}>
          <label className="form-label" htmlFor="buscar-servicio">Buscar proveedor, producto o categoría (máx. 60 caracteres)</label>
          <div style={{ position: 'relative' }}>
            <Search size={18} style={{ position: 'absolute', left: 12, top: 12, color: '#5f7188' }} />
            <input
              id="buscar-servicio"
              className={`form-input ${searchError ? 'invalid' : ''}`}
              style={{ paddingLeft: 38 }}
              value={busqueda}
              maxLength={60}
              onChange={(e) => handleSearchChange(e.target.value)}
              placeholder="Ej. Telcel, CFE, Agua, Telefonía..."
            />
          </div>
          {searchError && <span className="field-error">{searchError}</span>}
        </div>

        <div className="chip-row" style={{ marginBottom: 0 }}>
          {categorias.map((cat) => (
            <button
              key={cat}
              type="button"
              className={`chip ${categoriaActiva === cat ? 'active' : ''}`}
              onClick={() => setCategoriaActiva(cat)}
            >
              {cat}
            </button>
          ))}
        </div>
      </div>

      {error && (
        <div className="alert alert-error">
          <AlertCircle size={20} style={{ flexShrink: 0 }} />
          <div>
            <strong>Error al consultar el catálogo en vivo de GestoPago:</strong>
            <div style={{ marginTop: 4 }}>{error}</div>
          </div>
        </div>
      )}

      {loading ? (
        <div className="card" style={{ textAlign: 'center', padding: '2.5rem' }}>
          Consultando catálogo de GestoPago...
        </div>
      ) : filtrados.length === 0 ? (
        <div className="card" style={{ textAlign: 'center', padding: '2.5rem', color: '#5f7188' }}>
          No hay productos disponibles para mostrar con el filtro actual.
        </div>
      ) : (
        <div className="grid-3">
          {filtrados.map((prod) => (
            <article className="service-card" key={`${prod.id}-${prod.sku || ''}`}>
              <div style={{ display: 'flex', gap: '0.85rem', alignItems: 'center' }}>
                <ServiceLogo logoUrl={prod.logoUrl} nombre={prod.nombre} />
                <div style={{ minWidth: 0 }}>
                  <span className="badge badge-info" style={{ marginBottom: 4 }}>
                    {prod.categoria || 'Servicio'}
                  </span>
                  <h3 style={{ fontSize: '1.02rem', fontWeight: 700, wordBreak: 'break-word' }}>
                    {prod.nombre}
                  </h3>
                  <div style={{ fontSize: '0.8rem', color: '#5f7188' }}>
                    ID: {prod.id} {prod.idServicio ? `• ${prod.idServicio}` : ''}
                  </div>
                </div>
              </div>

              {prod.descripcion && (
                <p style={{ fontSize: '0.88rem', color: '#5f7188' }}>{prod.descripcion}</p>
              )}

              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 'auto' }}>
                <div style={{ fontWeight: 700, color: '#0f4c81', fontSize: '1.05rem' }}>
                  {prod.precio && Number(prod.precio) > 0 ? formatearMoneda(prod.precio) : 'Monto libre'}
                </div>
                <button className="btn btn-primary" onClick={() => seleccionarServicio(prod)}>
                  Pagar <ArrowRight size={16} />
                </button>
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  );
}
