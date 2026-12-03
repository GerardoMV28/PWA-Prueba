import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, LogIn, Settings, ShieldCheck, Wallet } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { extraerMensajeError } from '../api/apiClient';
import { getApiBaseUrl, setApiBaseUrl } from '../config/apiConfig';
import { QrCodeBox } from '../components/QrCodeBox';
import { REGEX } from '../utils/validators';

export function LoginPage() {
  const { loginStep1, verify2Fa } = useAuth();
  const navigate = useNavigate();

  const [step, setStep] = useState(1); // 1: Credenciales, 2: Código Google Authenticator
  const [identificador, setIdentificador] = useState('');
  const [password, setPassword] = useState('');

  const [challengeToken, setChallengeToken] = useState('');
  const [totpUri, setTotpUri] = useState('');
  const [totpSecret, setTotpSecret] = useState('');
  const [totpCode, setTotpCode] = useState('');

  const [error, setError] = useState('');
  const [info, setInfo] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const [showApiConfig, setShowApiConfig] = useState(false);
  const [apiUrl, setApiUrl] = useState(getApiBaseUrl());

  const handleLoginStep1 = async (e) => {
    e.preventDefault();
    setError('');
    setInfo('');

    const idLimpio = identificador.trim();
    if (!idLimpio || idLimpio.length > 100) {
      setError('Ingresa tu correo electrónico o usuario (máx. 100 caracteres).');
      return;
    }
    if (idLimpio.includes('@') && !REGEX.EMAIL.test(idLimpio)) {
      setError('El correo electrónico no tiene un formato válido.');
      return;
    }
    if (password.length < 12 || password.length > 100) {
      setError('La contraseña debe tener entre 12 y 100 caracteres.');
      return;
    }

    setSubmitting(true);
    try {
      const resp = await loginStep1(idLimpio, password);
      setChallengeToken(resp.challengeToken);
      setTotpUri(resp.totpUri || '');
      setTotpSecret(resp.totpSecret || '');
      setInfo(resp.mensaje || 'Ingresa el código de 6 dígitos de Google Authenticator.');
      setStep(2);
    } catch (err) {
      setError(extraerMensajeError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleVerify2Fa = async (e) => {
    e.preventDefault();
    setError('');
    if (!REGEX.OTP_6.test(totpCode.trim())) {
      setError('El código de Google Authenticator debe tener exactamente 6 dígitos numéricos.');
      return;
    }

    setSubmitting(true);
    try {
      await verify2Fa(challengeToken, totpCode.trim());
      navigate('/catalogo');
    } catch (err) {
      setError(extraerMensajeError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleSaveApiUrl = () => {
    setApiBaseUrl(apiUrl);
    setShowApiConfig(false);
  };

  return (
    <div className="auth-wrapper">
      <div className="auth-card">
        <div style={{ textAlign: 'center', marginBottom: '1.4rem' }}>
          <div style={{ display: 'inline-flex', padding: 14, borderRadius: 16, background: '#e6f0fa', color: '#0f4c81', marginBottom: 10 }}>
            <Wallet size={32} />
          </div>
          <h1 className="page-title">GestoPago</h1>
          <p className="page-subtitle">Acceso seguro con Google Authenticator (2FA) • Sesión de 5 min</p>
        </div>

        {error && (
          <div className="alert alert-error">
            <AlertCircle size={18} style={{ flexShrink: 0 }} />
            <span>{error}</span>
          </div>
        )}

        {info && !error && (
          <div className="alert alert-success">
            <ShieldCheck size={18} style={{ flexShrink: 0 }} />
            <span>{info}</span>
          </div>
        )}

        {step === 1 ? (
          <form onSubmit={handleLoginStep1} noValidate>
            <div className="form-group">
              <label className="form-label" htmlFor="identificador">Correo electrónico o usuario</label>
              <input
                id="identificador"
                className="form-input"
                type="text"
                value={identificador}
                onChange={(e) => setIdentificador(e.target.value)}
                placeholder="correo@ejemplo.com"
                maxLength={100}
                required
              />
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="password">Contraseña</label>
              <input
                id="password"
                className="form-input"
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Mínimo 12 caracteres"
                maxLength={100}
                required
              />
            </div>

            <button className="btn btn-primary" style={{ width: '100%', marginTop: 6 }} disabled={submitting}>
              <LogIn size={18} />
              {submitting ? 'Validando credenciales...' : 'Continuar a Google Authenticator'}
            </button>
          </form>
        ) : (
          <form onSubmit={handleVerify2Fa} noValidate>
            {totpUri && <QrCodeBox uri={totpUri} secret={totpSecret} />}

            <div className="form-group">
              <label className="form-label" htmlFor="totpCode">Código de Google Authenticator (6 dígitos)</label>
              <input
                id="totpCode"
                className="form-input"
                type="text"
                inputMode="numeric"
                autoComplete="one-time-code"
                value={totpCode}
                onChange={(e) => setTotpCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                placeholder="000000"
                maxLength={6}
                style={{ fontSize: '1.35rem', letterSpacing: 6, textAlign: 'center', fontWeight: 700 }}
                required
              />
            </div>

            <div style={{ display: 'flex', gap: '0.6rem' }}>
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => { setStep(1); setTotpCode(''); setError(''); }}
                disabled={submitting}
              >
                Regresar
              </button>
              <button className="btn btn-primary" style={{ flex: 1 }} disabled={submitting || totpCode.length !== 6}>
                <ShieldCheck size={18} />
                {submitting ? 'Verificando 2FA...' : 'Verificar e Ingresar'}
              </button>
            </div>
          </form>
        )}

        <div style={{ marginTop: '1.25rem', textAlign: 'center', fontSize: '0.92rem' }}>
          ¿Aún no tienes cuenta?{' '}
          <Link to="/registro" style={{ color: '#0f4c81', fontWeight: 700 }}>
            Regístrate aquí
          </Link>
        </div>

        <div style={{ marginTop: '1.25rem', paddingTop: '1rem', borderTop: '1px solid #dde5ef' }}>
          <button
            type="button"
            className="btn btn-outline"
            style={{ width: '100%', fontSize: '0.84rem', padding: '0.5rem' }}
            onClick={() => setShowApiConfig((v) => !v)}
          >
            <Settings size={15} /> Configurar URL de Servidor (Render / Local)
          </button>

          {showApiConfig && (
            <div style={{ marginTop: '0.8rem' }}>
              <label className="form-label">URL del Backend API</label>
              <input
                className="form-input"
                value={apiUrl}
                onChange={(e) => setApiUrl(e.target.value)}
                placeholder="https://tu-backend.onrender.com"
              />
              <button
                type="button"
                className="btn btn-success"
                style={{ width: '100%', marginTop: 8, padding: '0.55rem' }}
                onClick={handleSaveApiUrl}
              >
                Guardar URL
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
