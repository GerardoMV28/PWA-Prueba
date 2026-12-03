import React from 'react';
import { Clock } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export function InactivityBanner() {
  const { showInactivityWarning, secondsLeft, extenderSesionActiva, logout } = useAuth();

  if (!showInactivityWarning) return null;

  return (
    <div className="alert alert-warn" style={{ justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap' }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem' }}>
        <Clock size={18} />
        <span>
          Tu sesión se cerrará automáticamente por inactividad en <strong>{secondsLeft}s</strong> (límite de 5 minutos).
        </span>
      </div>
      <div style={{ display: 'flex', gap: '0.5rem' }}>
        <button className="btn btn-primary" style={{ padding: '0.45rem 0.9rem', fontSize: '0.85rem' }} onClick={extenderSesionActiva}>
          Continuar conectado
        </button>
        <button className="btn btn-outline" style={{ padding: '0.45rem 0.9rem', fontSize: '0.85rem' }} onClick={logout}>
          Cerrar sesión
        </button>
      </div>
    </div>
  );
}
