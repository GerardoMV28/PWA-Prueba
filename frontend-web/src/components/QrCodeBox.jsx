import React, { useEffect, useState } from 'react';
import QRCode from 'qrcode';

export function QrCodeBox({ uri, secret }) {
  const [dataUrl, setDataUrl] = useState('');

  useEffect(() => {
    if (!uri) return;
    QRCode.toDataURL(uri, { width: 210, margin: 2 })
      .then(setDataUrl)
      .catch(() => setDataUrl(''));
  }, [uri]);

  if (!uri && !secret) return null;

  return (
    <div style={{ textAlign: 'center', padding: '1rem', background: '#f4f7fb', borderRadius: 12, border: '1px solid #dde5ef', marginBottom: '1rem' }}>
      <p style={{ fontSize: '0.88rem', fontWeight: 700, color: '#0f4c81', marginBottom: 8 }}>
        Configura Google Authenticator (2FA)
      </p>
      <p style={{ fontSize: '0.82rem', color: '#5f7188', marginBottom: 10 }}>
        Escanea este código QR con la app <strong>Google Authenticator</strong> o ingresa la clave manual:
      </p>
      {dataUrl && (
        <img src={dataUrl} alt="QR Google Authenticator" style={{ width: 196, height: 196, borderRadius: 8, background: '#fff', padding: 6 }} />
      )}
      {secret && (
        <div style={{ marginTop: 10 }}>
          <div style={{ fontSize: '0.75rem', color: '#5f7188' }}>Clave secreta manual (Base32):</div>
          <code style={{ display: 'inline-block', marginTop: 4, padding: '6px 10px', background: '#fff', borderRadius: 8, border: '1px solid #dde5ef', fontWeight: 700, letterSpacing: 1.5 }}>
            {secret}
          </code>
        </div>
      )}
    </div>
  );
}
