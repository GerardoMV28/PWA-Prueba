import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, CheckCircle2, ShieldCheck, Sparkles, UserPlus } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { catalogosApi, extraerMensajeError } from '../api/apiClient';
import { QrCodeBox } from '../components/QrCodeBox';
import { calcularBaseCurpYRfc, extraerDatosDeCurp } from '../utils/curpHelper';
import {
  evaluarChecklistPassword,
  maxDate18,
  REGEX,
  validarCampoPerfil,
  validarRegistroCompleto
} from '../utils/validators';

const INITIAL_FORM = {
  username: '',
  password: '',
  confirmPassword: '',
  nombre: '',
  segundoNombre: '',
  apellidoPaterno: '',
  apellidoMaterno: '',
  fechaNacimiento: '',
  entidadNacimiento: '',
  curp: '',
  rfc: '',
  idGenero: '',
  sexo: '',
  idNacionalidad: '1',
  nacionalidad: 'Mexicana',
  idEstadoCivil: '',
  estadoCivil: '',
  correoElectronico: '',
  telefonoMovil: '',
  telefonoAlternativo: '',
  idProfesion: '',
  ocupacion: '',
  idMontoOperacion: '',
  empresa: '',
  ingresoMensual: '',
  claveEntidad: '',
  estado: '',
  municipio: '',
  calle: '',
  numeroExterior: '',
  numeroInterior: '',
  colonia: '',
  codigoPostal: '',
  pais: 'México'
};

export function RegisterPage() {
  const { registerStep1, verify2Fa } = useAuth();
  const navigate = useNavigate();

  const [form, setForm] = useState(INITIAL_FORM);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // Catálogos desde backend
  const [generos, setGeneros] = useState([]);
  const [nacionalidades, setNacionalidades] = useState([]);
  const [estadosCiviles, setEstadosCiviles] = useState([]);
  const [entidades, setEntidades] = useState([]);
  const [municipios, setMunicipios] = useState([]);
  const [profesiones, setProfesiones] = useState([]);
  const [montosOperacion, setMontosOperacion] = useState([]);

  // Estado paso 2: activación Google Authenticator
  const [setup2Fa, setSetup2Fa] = useState(null);
  const [totpCode, setTotpCode] = useState('');
  const [autoMsg, setAutoMsg] = useState('');

  useEffect(() => {
    Promise.all([
      catalogosApi.generos(),
      catalogosApi.nacionalidades(),
      catalogosApi.estadosCiviles(),
      catalogosApi.entidades(),
      catalogosApi.profesiones(),
      catalogosApi.montosOperacion()
    ])
      .then(([g, n, ec, ent, prof, m]) => {
        setGeneros(g);
        setNacionalidades(n);
        setEstadosCiviles(ec);
        setEntidades(ent);
        setProfesiones(prof);
        setMontosOperacion(m);
      })
      .catch(() => {});
  }, []);

  useEffect(() => {
    if (!form.claveEntidad || form.claveEntidad === 'NE') {
      setMunicipios([]);
      return;
    }
    catalogosApi
      .municipios(form.claveEntidad)
      .then(setMunicipios)
      .catch(() => setMunicipios([]));
  }, [form.claveEntidad]);

  const update = (field, value) => {
    setForm((prev) => {
      const next = { ...prev, [field]: value };

      // Si cambia entidad de domicilio, reinicia municipio sin marcar error prematuro
      if (field === 'claveEntidad') {
        const entObj = entidades.find((e) => e.clave === value);
        next.estado = entObj ? entObj.nombre : '';
        next.municipio = '';
      }

      // Autorrelleno bidireccional: si ingresa CURP de 18 chars válida, extrae fecha, sexo, entidad y base RFC
      if (field === 'curp') {
        const extraido = extraerDatosDeCurp(value);
        if (extraido) {
          if (extraido.fechaNacimiento) next.fechaNacimiento = extraido.fechaNacimiento;
          next.sexo = extraido.sexo;
          next.idGenero = String(extraido.idGenero);
          if (extraido.entidadNacimiento) next.entidadNacimiento = extraido.entidadNacimiento;
          if (!next.rfc || next.rfc.length < 10) next.rfc = extraido.rfcBase10;
          setAutoMsg('Se autorrellenaron fecha de nacimiento, género, entidad de nacimiento y base del RFC desde tu CURP.');
        }
      }

      // Validación en tiempo real del campo modificado
      const fieldError = validarCampoPerfil(field, next);
      setErrors((errPrev) => ({
        ...errPrev,
        [field]: fieldError,
        ...(field === 'claveEntidad' ? { municipio: '' } : {}),
        ...(field === 'password' && next.confirmPassword ? { confirmPassword: validarCampoPerfil('confirmPassword', next) } : {})
      }));

      return next;
    });
  };

  const precalcularCurpYRfc = () => {
    const calc = calcularBaseCurpYRfc(form);
    if (!calc) {
      setAutoMsg('Captura al menos primer nombre, apellido paterno y fecha de nacimiento para precalcular CURP y RFC.');
      return;
    }
    setForm((prev) => ({
      ...prev,
      curp: calc.curpBase16 ? (prev.curp.length === 18 ? calc.curpBase16 + prev.curp.slice(16) : calc.curpBase16) : prev.curp,
      rfc: prev.rfc.length >= 12 ? calc.rfcBase10 + prev.rfc.slice(10) : calc.rfcBase10
    }));
    setAutoMsg(
      calc.curpBase16
        ? 'Se precalculó la base oficial de 16 caracteres de tu CURP y 10 de tu RFC. Solo completa tu homoclave final.'
        : 'Se precalculó la base de 10 caracteres de tu RFC. Selecciona entidad de nacimiento y género para precalcular los 16 de CURP.'
    );
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setServerError('');

    const validationErrors = validarRegistroCompleto(form, true);
    if (Object.keys(validationErrors).length > 0) {
      setErrors(validationErrors);
      setServerError('Revisa los campos marcados en rojo antes de continuar.');
      return;
    }

    const payload = {
      username: form.username.trim(),
      password: form.password,
      cliente: {
        nombre: form.nombre.trim(),
        segundoNombre: form.segundoNombre.trim() || null,
        apellidoPaterno: form.apellidoPaterno.trim(),
        apellidoMaterno: form.apellidoMaterno.trim() || null,
        fechaNacimiento: form.fechaNacimiento,
        entidadNacimiento: form.entidadNacimiento,
        claveEntidad: form.claveEntidad,
        curp: form.curp.trim().toUpperCase(),
        rfc: form.rfc.trim().toUpperCase(),
        idGenero: Number(form.idGenero),
        sexo: form.sexo,
        idNacionalidad: Number(form.idNacionalidad),
        nacionalidad: form.nacionalidad,
        idEstadoCivil: Number(form.idEstadoCivil),
        estadoCivil: form.estadoCivil,
        idProfesion: Number(form.idProfesion),
        ocupacion: form.ocupacion,
        idMontoOperacion: Number(form.idMontoOperacion),
        correoElectronico: form.correoElectronico.trim().toLowerCase(),
        telefonoMovil: form.telefonoMovil.trim(),
        telefonoAlternativo: form.telefonoAlternativo.trim() || null,
        empresa: form.empresa.trim(),
        ingresoMensual: Number(form.ingresoMensual),
        domicilio: {
          calle: form.calle.trim(),
          numeroExterior: form.numeroExterior.trim(),
          numeroInterior: form.numeroInterior.trim() || null,
          colonia: form.colonia.trim(),
          municipio: form.municipio.trim(),
          estado: form.estado.trim(),
          codigoPostal: form.codigoPostal.trim(),
          pais: form.pais.trim()
        }
      }
    };

    setSubmitting(true);
    try {
      const resp = await registerStep1(payload);
      setSetup2Fa(resp);
    } catch (err) {
      setServerError(extraerMensajeError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleActivar2Fa = async (e) => {
    e.preventDefault();
    setServerError('');
    if (!REGEX.OTP_6.test(totpCode.trim())) {
      setServerError('Ingresa el código de 6 dígitos generado por Google Authenticator.');
      return;
    }
    setSubmitting(true);
    try {
      await verify2Fa(setup2Fa.challengeToken, totpCode.trim());
      navigate('/catalogo');
    } catch (err) {
      setServerError(extraerMensajeError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const checklist = evaluarChecklistPassword(form.password);

  const renderInput = (name, label, opts = {}) => (
    <div className="form-group">
      <label className="form-label" htmlFor={name}>{label}</label>
      <input
        id={name}
        type={opts.type || 'text'}
        autoComplete={opts.autoComplete}
        max={opts.max}
        className={`form-input ${errors[name] ? 'invalid' : ''}`}
        value={form[name]}
        onChange={(e) => {
          let v = e.target.value;
          if (opts.upper) v = v.toUpperCase();
          if (opts.digitsOnly) v = v.replace(/\D/g, '');
          update(name, v);
        }}
        placeholder={opts.placeholder || ''}
        maxLength={opts.maxLength}
      />
      {opts.hint && !errors[name] && <span className="field-hint">{opts.hint}</span>}
      {errors[name] && <span className="field-error">{errors[name]}</span>}
    </div>
  );

  if (setup2Fa) {
    return (
      <div className="auth-wrapper">
        <div className="auth-card">
          <div style={{ textAlign: 'center', marginBottom: '1rem' }}>
            <h1 className="page-title">Activa Google Authenticator</h1>
            <p className="page-subtitle">
              Tu cuenta <strong>{setup2Fa.usuario?.numeroCuenta}</strong> se creó con $1,000.00. Activa tu 2FA para acceder.
            </p>
          </div>

          {serverError && (
            <div className="alert alert-error">
              <AlertCircle size={18} style={{ flexShrink: 0 }} />
              <span>{serverError}</span>
            </div>
          )}

          <QrCodeBox uri={setup2Fa.totpUri} secret={setup2Fa.totpSecret} />

          <form onSubmit={handleActivar2Fa} noValidate>
            <div className="form-group">
              <label className="form-label">Código de 6 dígitos de Google Authenticator</label>
              <input
                className="form-input"
                type="text"
                inputMode="numeric"
                autoComplete="one-time-code"
                value={totpCode}
                onChange={(e) => setTotpCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                placeholder="000000"
                maxLength={6}
                style={{ fontSize: '1.35rem', letterSpacing: 6, textAlign: 'center', fontWeight: 700 }}
              />
            </div>

            <button className="btn btn-success" style={{ width: '100%' }} disabled={submitting || totpCode.length !== 6}>
              <ShieldCheck size={18} />
              {submitting ? 'Activando 2FA...' : 'Confirmar Google Authenticator y Entrar'}
            </button>
          </form>
        </div>
      </div>
    );
  }

  return (
    <div className="auth-wrapper">
      <div className="auth-card wide">
        <div style={{ marginBottom: '1rem' }}>
          <h1 className="page-title">Apertura de Cuenta y Registro</h1>
          <p className="page-subtitle">
            Credenciales compartidas para Web y Móvil Flutter con 2FA de Google Authenticator y validaciones oficiales.
          </p>
        </div>

        {serverError && (
          <div className="alert alert-error">
            <AlertCircle size={18} style={{ flexShrink: 0 }} />
            <span>{serverError}</span>
          </div>
        )}

        {autoMsg && (
          <div className="alert alert-success">
            <Sparkles size={18} style={{ flexShrink: 0 }} />
            <span>{autoMsg}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="section-heading">1. Credenciales y Contraseña Fuerte (12 a 100 caracteres)</div>
          <div className="grid-2">
            {renderInput('username', 'Usuario *', { maxLength: 50, placeholder: 'usuario.ejemplo', hint: '4 a 50 caracteres' })}
            {renderInput('correoElectronico', 'Correo Electrónico *', { type: 'email', maxLength: 100, placeholder: 'correo@ejemplo.com' })}
            {renderInput('password', 'Contraseña *', { type: 'password', maxLength: 100, autoComplete: 'new-password' })}
            {renderInput('confirmPassword', 'Confirmar Contraseña *', { type: 'password', maxLength: 100, autoComplete: 'new-password' })}
          </div>

          <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.5rem', marginBottom: '1rem', fontSize: '0.78rem' }}>
            {[
              ['longitud', '12 a 100 caracteres'],
              ['mayuscula', '1 mayúscula'],
              ['minuscula', '1 minúscula'],
              ['numero', '1 número'],
              ['especial', '1 símbolo (@$!%*?&.#_-)']
            ].map(([k, txt]) => (
              <span key={k} className={`badge ${checklist[k] ? 'badge-success' : 'badge-info'}`}>
                {checklist[k] && <CheckCircle2 size={12} />} {txt}
              </span>
            ))}
          </div>

          <div className="section-heading" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 8 }}>
            <span>2. Datos Personales y Autorrelleno CURP / RFC</span>
            <button type="button" className="btn btn-outline" style={{ padding: '0.35rem 0.75rem', fontSize: '0.8rem' }} onClick={precalcularCurpYRfc}>
              <Sparkles size={14} /> Precalcular base CURP / RFC
            </button>
          </div>
          <div className="grid-2">
            {renderInput('nombre', 'Primer Nombre *', { maxLength: 62, hint: '2 a 62 letras' })}
            {renderInput('segundoNombre', 'Segundo Nombre (opcional)', { maxLength: 62 })}
            {renderInput('apellidoPaterno', 'Apellido Paterno *', { maxLength: 62, hint: '2 a 62 letras' })}
            {renderInput('apellidoMaterno', 'Apellido Materno (opcional)', { maxLength: 62 })}
            {renderInput('fechaNacimiento', 'Fecha de Nacimiento *', { type: 'date', max: maxDate18(), hint: 'Mayor de 18 y menor o igual a 120 años' })}

            <div className="form-group">
              <label className="form-label">Entidad de Nacimiento *</label>
              <select
                className={`form-select ${errors.entidadNacimiento ? 'invalid' : ''}`}
                value={form.entidadNacimiento}
                onChange={(e) => update('entidadNacimiento', e.target.value)}
              >
                <option value="">-- Selecciona entidad --</option>
                {entidades.map((ent) => (
                  <option key={ent.clave} value={ent.clave}>{ent.clave} - {ent.nombre} ({ent.codigoCurp})</option>
                ))}
              </select>
              {errors.entidadNacimiento && <span className="field-error">{errors.entidadNacimiento}</span>}
            </div>

            <div className="form-group">
              <label className="form-label">Género *</label>
              <select
                className={`form-select ${errors.idGenero ? 'invalid' : ''}`}
                value={form.idGenero}
                onChange={(e) => {
                  const id = e.target.value;
                  const g = generos.find((x) => String(x.id) === id);
                  update('idGenero', id);
                  update('sexo', g ? g.nombre : '');
                }}
              >
                <option value="">-- Selecciona género --</option>
                {generos.map((g) => <option key={g.id} value={g.id}>{g.nombre}</option>)}
              </select>
              {errors.idGenero && <span className="field-error">{errors.idGenero}</span>}
            </div>

            {renderInput('curp', 'CURP (18 caracteres) *', { maxLength: 18, upper: true, autoComplete: 'off', placeholder: 'Ingresa CURP para autorrellenar fecha/sexo/entidad' })}
            {renderInput('rfc', 'RFC (12 o 13 caracteres) *', { maxLength: 13, upper: true, autoComplete: 'off', placeholder: 'XXXX000000XX0' })}

            <div className="form-group">
              <label className="form-label">Nacionalidad *</label>
              <select
                className={`form-select ${errors.idNacionalidad ? 'invalid' : ''}`}
                value={form.idNacionalidad}
                onChange={(e) => {
                  const id = e.target.value;
                  const n = nacionalidades.find((x) => String(x.id) === id);
                  update('idNacionalidad', id);
                  update('nacionalidad', n ? n.nombre : '');
                }}
              >
                <option value="">-- Selecciona nacionalidad --</option>
                {nacionalidades.map((n) => <option key={n.id} value={n.id}>{n.nombre}</option>)}
              </select>
              {errors.idNacionalidad && <span className="field-error">{errors.idNacionalidad}</span>}
            </div>

            <div className="form-group">
              <label className="form-label">Estado Civil *</label>
              <select
                className={`form-select ${errors.idEstadoCivil ? 'invalid' : ''}`}
                value={form.idEstadoCivil}
                onChange={(e) => {
                  const id = e.target.value;
                  const ec = estadosCiviles.find((x) => String(x.id) === id);
                  update('idEstadoCivil', id);
                  update('estadoCivil', ec ? ec.nombre : '');
                }}
              >
                <option value="">-- Selecciona estado civil --</option>
                {estadosCiviles.map((ec) => <option key={ec.id} value={ec.id}>{ec.nombre}</option>)}
              </select>
              {errors.idEstadoCivil && <span className="field-error">{errors.idEstadoCivil}</span>}
            </div>

            {renderInput('telefonoMovil', 'Teléfono Celular (10 dígitos) *', { maxLength: 10, digitsOnly: true, placeholder: '5512345678' })}
            {renderInput('telefonoAlternativo', 'Teléfono Alternativo (opcional)', { maxLength: 10, digitsOnly: true })}
          </div>

          <div className="section-heading">3. Perfil Laboral y Límite de Monto de Operación</div>
          <div className="grid-2">
            <div className="form-group">
              <label className="form-label">Profesión *</label>
              <select
                className={`form-select ${errors.idProfesion ? 'invalid' : ''}`}
                value={form.idProfesion}
                onChange={(e) => {
                  const id = e.target.value;
                  const p = profesiones.find((x) => String(x.id) === id);
                  update('idProfesion', id);
                  update('ocupacion', p ? p.nombre : '');
                }}
              >
                <option value="">-- Selecciona profesión --</option>
                {profesiones.map((p) => <option key={p.id} value={p.id}>{p.nombre}</option>)}
              </select>
              {errors.idProfesion && <span className="field-error">{errors.idProfesion}</span>}
            </div>

            <div className="form-group">
              <label className="form-label">Rango de Monto de Operación (rangos de $5,000) *</label>
              <select
                className={`form-select ${errors.idMontoOperacion ? 'invalid' : ''}`}
                value={form.idMontoOperacion}
                onChange={(e) => update('idMontoOperacion', e.target.value)}
              >
                <option value="">-- Selecciona rango --</option>
                {montosOperacion.map((m) => <option key={m.id} value={m.id}>{m.descripcion}</option>)}
              </select>
              {errors.idMontoOperacion && <span className="field-error">{errors.idMontoOperacion}</span>}
            </div>

            {renderInput('empresa', 'Empresa *', { maxLength: 100, hint: '3 a 100 caracteres' })}
            {renderInput('ingresoMensual', 'Ingreso Mensual (MXN) *', { placeholder: '15000.00', hint: 'Decimal válido ≥ $0.01 (máx. 2 decimales)' })}
          </div>

          <div className="section-heading">4. Domicilio</div>
          <div className="grid-2">
            <div className="form-group">
              <label className="form-label">Entidad Federativa *</label>
              <select
                className={`form-select ${errors.claveEntidad ? 'invalid' : ''}`}
                value={form.claveEntidad}
                onChange={(e) => update('claveEntidad', e.target.value)}
              >
                <option value="">-- Selecciona estado --</option>
                {entidades.filter((e) => e.clave !== 'NE').map((ent) => (
                  <option key={ent.clave} value={ent.clave}>{ent.clave} - {ent.nombre}</option>
                ))}
              </select>
              {errors.claveEntidad && <span className="field-error">{errors.claveEntidad}</span>}
            </div>

            <div className="form-group">
              <label className="form-label">Municipio / Alcaldía *</label>
              <select
                className={`form-select ${errors.municipio ? 'invalid' : ''}`}
                value={form.municipio}
                disabled={!form.claveEntidad}
                onChange={(e) => update('municipio', e.target.value)}
              >
                <option value="">-- Selecciona municipio --</option>
                {municipios.map((m) => <option key={m.id} value={m.nombre}>{m.nombre}</option>)}
              </select>
              {errors.municipio && <span className="field-error">{errors.municipio}</span>}
            </div>

            {renderInput('calle', 'Calle *', { maxLength: 100, hint: '3 a 100 caracteres' })}
            {renderInput('numeroExterior', 'Número Exterior *', { maxLength: 10 })}
            {renderInput('numeroInterior', 'Número Interior (opcional)', { maxLength: 10 })}
            {renderInput('colonia', 'Colonia *', { maxLength: 80, hint: '2 a 80 caracteres' })}
            {renderInput('codigoPostal', 'Código Postal (5 dígitos) *', { maxLength: 5, digitsOnly: true, placeholder: '06000' })}
            {renderInput('pais', 'País *', { maxLength: 50 })}
          </div>

          <button className="btn btn-primary" style={{ width: '100%', marginTop: 12 }} disabled={submitting}>
            <UserPlus size={18} />
            {submitting ? 'Registrando cuenta...' : 'Crear Cuenta y Configurar Google Authenticator'}
          </button>
        </form>

        <div style={{ marginTop: '1rem', textAlign: 'center', fontSize: '0.92rem' }}>
          ¿Ya tienes cuenta?{' '}
          <Link to="/login" style={{ color: '#0f4c81', fontWeight: 700 }}>
            Inicia sesión
          </Link>
        </div>
      </div>
    </div>
  );
}
