import React, { useEffect, useState } from 'react';
import { AlertCircle, CheckCircle2, RefreshCw, Save, ShieldCheck } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { catalogosApi, clientesApi, extraerMensajeError } from '../api/apiClient';
import { formatearMoneda, validarCampoPerfil, validarRegistroCompleto } from '../utils/validators';
import { getApiBaseUrl, setApiBaseUrl } from '../config/apiConfig';

export function ProfilePage() {
  const { user, refrescarPerfil } = useAuth();
  const [apiUrl, setApiUrl] = useState(getApiBaseUrl());
  const [guardadoUrl, setGuardadoUrl] = useState(false);

  const [editando, setEditando] = useState(false);
  const [form, setForm] = useState(null);
  const [errors, setErrors] = useState({});
  const [errorMsg, setErrorMsg] = useState('');
  const [okMsg, setOkMsg] = useState('');
  const [saving, setSaving] = useState(false);

  const [generos, setGeneros] = useState([]);
  const [nacionalidades, setNacionalidades] = useState([]);
  const [estadosCiviles, setEstadosCiviles] = useState([]);
  const [entidades, setEntidades] = useState([]);
  const [municipios, setMunicipios] = useState([]);
  const [profesiones, setProfesiones] = useState([]);
  const [montosOperacion, setMontosOperacion] = useState([]);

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
    if (!user) return;
    setForm({
      nombre: user.nombre || '',
      segundoNombre: user.segundoNombre || '',
      apellidoPaterno: user.apellidoPaterno || '',
      apellidoMaterno: user.apellidoMaterno || '',
      fechaNacimiento: user.fechaNacimiento || '',
      entidadNacimiento: user.entidadNacimiento || '09',
      curp: user.curp || '',
      rfc: user.rfc || '',
      idGenero: String(user.idGenero || 1),
      sexo: user.sexo || 'MASCULINO',
      idNacionalidad: String(user.idNacionalidad || 1),
      nacionalidad: user.nacionalidad || 'Mexicana',
      idEstadoCivil: String(user.idEstadoCivil || 1),
      estadoCivil: user.estadoCivil || 'Soltero(a)',
      correoElectronico: user.correoElectronico || '',
      telefonoMovil: user.telefonoMovil || '',
      telefonoAlternativo: user.telefonoAlternativo || '',
      idProfesion: String(user.idProfesion || 1),
      ocupacion: user.ocupacion || '',
      idMontoOperacion: String(user.idMontoOperacion || 1),
      empresa: user.empresa || '',
      ingresoMensual: user.ingresoMensual != null ? String(user.ingresoMensual) : '',
      claveEntidad: user.claveEntidad || '09',
      estado: user.domicilio?.estado || '',
      municipio: user.domicilio?.municipio || '',
      calle: user.domicilio?.calle || '',
      numeroExterior: user.domicilio?.numeroExterior || '',
      numeroInterior: user.domicilio?.numeroInterior || '',
      colonia: user.domicilio?.colonia || '',
      codigoPostal: user.domicilio?.codigoPostal || '',
      pais: user.domicilio?.pais || 'México'
    });
  }, [user]);

  useEffect(() => {
    if (!form?.claveEntidad) return;
    catalogosApi
      .municipios(form.claveEntidad)
      .then(setMunicipios)
      .catch(() => setMunicipios([]));
  }, [form?.claveEntidad]);

  const update = (field, value) => {
    setForm((prev) => {
      const next = { ...prev, [field]: value };
      if (field === 'claveEntidad') {
        const entObj = entidades.find((e) => e.clave === value);
        next.estado = entObj ? entObj.nombre : '';
        next.municipio = '';
      }
      setErrors((ePrev) => ({
        ...ePrev,
        [field]: validarCampoPerfil(field, next),
        ...(field === 'claveEntidad' ? { municipio: '' } : {})
      }));
      return next;
    });
  };

  const handleGuardarPerfil = async (e) => {
    e.preventDefault();
    setErrorMsg('');
    setOkMsg('');

    const valErrors = validarRegistroCompleto(form, false);
    if (Object.keys(valErrors).length > 0) {
      setErrors(valErrors);
      setErrorMsg('Corrige los campos marcados en rojo antes de guardar.');
      return;
    }

    setSaving(true);
    try {
      await clientesApi.editarPerfil({
        nombre: form.nombre.trim(),
        segundoNombre: form.segundoNombre.trim() || null,
        apellidoPaterno: form.apellidoPaterno.trim(),
        apellidoMaterno: form.apellidoMaterno.trim() || null,
        fechaNacimiento: form.fechaNacimiento,
        entidadNacimiento: form.entidadNacimiento,
        claveEntidad: form.claveEntidad,
        curp: form.curp,
        rfc: form.rfc,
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
      });
      await refrescarPerfil();
      setOkMsg('Perfil actualizado correctamente.');
      setEditando(false);
    } catch (err) {
      setErrorMsg(extraerMensajeError(err));
    } finally {
      setSaving(false);
    }
  };

  const guardarServidor = () => {
    setApiBaseUrl(apiUrl);
    setGuardadoUrl(true);
    setTimeout(() => setGuardadoUrl(false), 2500);
  };

  return (
    <div style={{ maxWidth: 800, margin: '0 auto' }}>
      <div className="page-header">
        <div>
          <h1 className="page-title">Mi Cuenta y Perfil</h1>
          <p className="page-subtitle">Información del titular, límite de operación y seguridad 2FA</p>
        </div>
        <div style={{ display: 'flex', gap: '0.5rem' }}>
          <button className="btn btn-outline" onClick={refrescarPerfil}>
            <RefreshCw size={16} /> Actualizar Saldo
          </button>
          <button className="btn btn-primary" onClick={() => { setEditando((v) => !v); setErrorMsg(''); setOkMsg(''); }}>
            {editando ? 'Cancelar edición' : 'Editar Perfil'}
          </button>
        </div>
      </div>

      {errorMsg && (
        <div className="alert alert-error"><AlertCircle size={18} /> <span>{errorMsg}</span></div>
      )}
      {okMsg && (
        <div className="alert alert-success"><CheckCircle2 size={18} /> <span>{okMsg}</span></div>
      )}

      {!editando ? (
        <div className="card" style={{ marginBottom: '1.2rem' }}>
          <div className="detail-row"><span>Nombre Completo</span><strong>{user?.nombreCompleto}</strong></div>
          <div className="detail-row"><span>Usuario</span><strong>{user?.username}</strong></div>
          <div className="detail-row"><span>Correo Electrónico</span><span>{user?.correoElectronico}</span></div>
          <div className="detail-row"><span>CURP (inmutable)</span><strong>{user?.curp}</strong></div>
          <div className="detail-row"><span>RFC (inmutable)</span><strong>{user?.rfc}</strong></div>
          <div className="detail-row"><span>Teléfono Celular</span><span>{user?.telefonoMovil}</span></div>
          <div className="detail-row"><span>Profesión / Empresa</span><span>{user?.ocupacion} • {user?.empresa}</span></div>
          <div className="detail-row"><span>Límite Monto Operación</span><strong>{user?.montoOperacionMax ? formatearMoneda(user.montoOperacionMax) : 'Sin límite específico'}</strong></div>
          <div className="detail-row"><span>Google Authenticator 2FA</span><span className="badge badge-success"><ShieldCheck size={13} /> {user?.totpEnabled ? 'ACTIVO' : 'PENDIENTE'}</span></div>
          <div className="detail-row"><span>Número de Cuenta</span><strong>{user?.numeroCuenta}</strong></div>
          <div className="detail-row"><span>Saldo Disponible</span><strong style={{ fontSize: '1.25rem', color: '#0f4c81' }}>{formatearMoneda(user?.saldoDisponible)}</strong></div>
        </div>
      ) : form && (
        <form className="card" style={{ marginBottom: '1.2rem' }} onSubmit={handleGuardarPerfil} noValidate>
          <h3 style={{ marginBottom: '1rem' }}>Editar Perfil (Validación en tiempo real • CURP y RFC inmutables)</h3>
          <div className="grid-2">
            {[
              ['nombre', 'Primer Nombre *', 62],
              ['segundoNombre', 'Segundo Nombre', 62],
              ['apellidoPaterno', 'Apellido Paterno *', 62],
              ['apellidoMaterno', 'Apellido Materno', 62],
              ['correoElectronico', 'Correo Electrónico *', 100],
              ['telefonoMovil', 'Teléfono Celular (10 dígitos) *', 10],
              ['telefonoAlternativo', 'Teléfono Alternativo', 10],
              ['empresa', 'Empresa *', 100],
              ['ingresoMensual', 'Ingreso Mensual (MXN) *', 13],
              ['calle', 'Calle *', 100],
              ['numeroExterior', 'Número Exterior *', 10],
              ['numeroInterior', 'Número Interior', 10],
              ['colonia', 'Colonia *', 80],
              ['codigoPostal', 'Código Postal (5 dígitos) *', 5]
            ].map(([name, label, max]) => (
              <div className="form-group" key={name}>
                <label className="form-label">{label}</label>
                <input
                  className={`form-input ${errors[name] ? 'invalid' : ''}`}
                  value={form[name]}
                  maxLength={max}
                  onChange={(e) => update(name, name.includes('telefono') || name === 'codigoPostal' ? e.target.value.replace(/\D/g, '') : e.target.value)}
                />
                {errors[name] && <span className="field-error">{errors[name]}</span>}
              </div>
            ))}

            <div className="form-group">
              <label className="form-label">Profesión *</label>
              <select className="form-select" value={form.idProfesion} onChange={(e) => {
                const p = profesiones.find((x) => String(x.id) === e.target.value);
                update('idProfesion', e.target.value);
                update('ocupacion', p ? p.nombre : '');
              }}>
                {profesiones.map((p) => <option key={p.id} value={p.id}>{p.nombre}</option>)}
              </select>
            </div>

            <div className="form-group">
              <label className="form-label">Rango de Monto de Operación *</label>
              <select className="form-select" value={form.idMontoOperacion} onChange={(e) => update('idMontoOperacion', e.target.value)}>
                {montosOperacion.map((m) => <option key={m.id} value={m.id}>{m.descripcion}</option>)}
              </select>
            </div>

            <div className="form-group">
              <label className="form-label">Entidad Federativa *</label>
              <select className="form-select" value={form.claveEntidad} onChange={(e) => update('claveEntidad', e.target.value)}>
                {entidades.filter((e) => e.clave !== 'NE').map((ent) => (
                  <option key={ent.clave} value={ent.clave}>{ent.clave} - {ent.nombre}</option>
                ))}
              </select>
            </div>

            <div className="form-group">
              <label className="form-label">Municipio *</label>
              <select className={`form-select ${errors.municipio ? 'invalid' : ''}`} value={form.municipio} onChange={(e) => update('municipio', e.target.value)}>
                <option value="">-- Selecciona municipio --</option>
                {municipios.map((m) => <option key={m.id} value={m.nombre}>{m.nombre}</option>)}
              </select>
              {errors.municipio && <span className="field-error">{errors.municipio}</span>}
            </div>

            <div className="form-group">
              <label className="form-label">Género *</label>
              <select className="form-select" value={form.idGenero} onChange={(e) => {
                const g = generos.find((x) => String(x.id) === e.target.value);
                update('idGenero', e.target.value);
                update('sexo', g ? g.nombre : '');
              }}>
                {generos.map((g) => <option key={g.id} value={g.id}>{g.nombre}</option>)}
              </select>
            </div>

            <div className="form-group">
              <label className="form-label">Nacionalidad *</label>
              <select className="form-select" value={form.idNacionalidad} onChange={(e) => {
                const n = nacionalidades.find((x) => String(x.id) === e.target.value);
                update('idNacionalidad', e.target.value);
                update('nacionalidad', n ? n.nombre : '');
              }}>
                {nacionalidades.map((n) => <option key={n.id} value={n.id}>{n.nombre}</option>)}
              </select>
            </div>

            <div className="form-group">
              <label className="form-label">Estado Civil *</label>
              <select className="form-select" value={form.idEstadoCivil} onChange={(e) => {
                const ec = estadosCiviles.find((x) => String(x.id) === e.target.value);
                update('idEstadoCivil', e.target.value);
                update('estadoCivil', ec ? ec.nombre : '');
              }}>
                {estadosCiviles.map((ec) => <option key={ec.id} value={ec.id}>{ec.nombre}</option>)}
              </select>
            </div>
          </div>

          <button className="btn btn-success" disabled={saving}>
            <Save size={16} /> {saving ? 'Guardando cambios...' : 'Guardar Cambios'}
          </button>
        </form>
      )}

      <div className="card">
        <h3 style={{ marginBottom: '0.75rem' }}>Conexión con Backend (Render / Local)</h3>
        <div className="form-group">
          <label className="form-label">URL Base de la API</label>
          <input className="form-input" value={apiUrl} onChange={(e) => setApiUrl(e.target.value)} placeholder="https://tu-backend.onrender.com" />
        </div>
        <button className="btn btn-primary" onClick={guardarServidor}>
          <Save size={16} /> Guardar URL del Servidor
        </button>
        {guardadoUrl && <span style={{ marginLeft: 12, color: '#0f7a4b', fontWeight: 600 }}>URL guardada.</span>}
      </div>
    </div>
  );
}
