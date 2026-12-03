import React, { useState } from 'react';

export function ServiceLogo({ logoUrl, nombre, size = 52 }) {
  const [imgError, setImgError] = useState(false);
  const iniciales = (nombre || 'GP')
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0].toUpperCase())
    .join('');

  return (
    <div className="service-logo" style={{ width: size, height: size }}>
      {logoUrl && !imgError ? (
        <img src={logoUrl} alt={nombre || 'Proveedor'} onError={() => setImgError(true)} />
      ) : (
        <span>{iniciales || 'GP'}</span>
      )}
    </div>
  );
}
