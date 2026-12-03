// Validaciones completas de la plataforma GestoPago

export const REGEX = {
  NOMBRE_MX: /^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ ]{2,62}$/,
  CURP: /^[A-Z]{4}[0-9]{6}[HM][A-Z]{2}[B-DF-HJ-NP-TV-Z]{3}[A-Z0-9][0-9]$/,
  RFC: /^[A-ZÑ&]{3,4}[0-9]{6}[A-Z0-9]{3}$/,
  EMAIL: /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/,
  TELEFONO_10: /^[0-9]{10}$/,
  CP_5: /^[0-9]{5}$/,
  USERNAME: /^[a-zA-Z0-9._-]{4,50}$/,
  PASSWORD_SEGURA: /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&.#_-]).{12,100}$/,
  OTP_6: /^[0-9]{6}$/,
  DECIMAL_MONTO: /^\d{1,10}(\.\d{1,2})?$/,
  BUSQUEDA_SEGURA: /^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ0-9 .,&\-_/#()]*$/,
  REF_SERVICIO: /^[A-Za-z0-9\-_]{4,60}$/
};

export function maxDate18() {
  const d = new Date();
  d.setFullYear(d.getFullYear() - 18);
  return d.toISOString().split('T')[0];
}

export function esFechaRealCalendario(yyyyMmDd) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(yyyyMmDd || '')) return false;
  const [y, m, d] = yyyyMmDd.split('-').map(Number);
  const dt = new Date(Date.UTC(y, m - 1, d));
  return dt.getUTCFullYear() === y && dt.getUTCMonth() === m - 1 && dt.getUTCDate() === d;
}

export function evaluarChecklistPassword(password = '') {
  return {
    longitud: password.length >= 12 && password.length <= 100,
    mayuscula: /[A-Z]/.test(password),
    minuscula: /[a-z]/.test(password),
    numero: /\d/.test(password),
    especial: /[@$!%*?&.#_-]/.test(password)
  };
}

export function validarNombreMexicano(valor, campo = 'El nombre', obligatorio = true) {
  const texto = (valor || '').trim();
  if (!texto) {
    return obligatorio ? `${campo} es obligatorio.` : '';
  }
  if (texto.length < 2 || texto.length > 62) {
    return `${campo} debe tener entre 2 y 62 caracteres.`;
  }
  if (!REGEX.NOMBRE_MX.test(texto)) {
    return `${campo} solo debe contener letras, acentos, Ñ y espacios.`;
  }
  return '';
}

export function validarEdad(fechaNacimiento) {
  if (!fechaNacimiento) return 'La fecha de nacimiento es obligatoria.';
  if (!esFechaRealCalendario(fechaNacimiento)) {
    return 'La fecha de nacimiento no es una fecha real de calendario (AAAA-MM-DD).';
  }
  const nacimiento = new Date(`${fechaNacimiento}T00:00:00`);
  const hoy = new Date();
  if (nacimiento >= hoy) return 'La fecha de nacimiento debe ser en el pasado.';

  let edad = hoy.getFullYear() - nacimiento.getFullYear();
  const mes = hoy.getMonth() - nacimiento.getMonth();
  if (mes < 0 || (mes === 0 && hoy.getDate() < nacimiento.getDate())) {
    edad--;
  }
  if (edad < 18) return 'Debes ser mayor de 18 años.';
  if (edad > 120) return 'La edad máxima permitida es 120 años.';
  return '';
}

export function validarTelefono10(valor, obligatorio = true, etiqueta = 'El teléfono celular') {
  const v = (valor || '').trim();
  if (!v) return obligatorio ? `${etiqueta} es obligatorio.` : '';
  if (!REGEX.TELEFONO_10.test(v)) return `${etiqueta} debe tener exactamente 10 dígitos numéricos.`;
  if (/^0+$/.test(v)) return `${etiqueta} no puede ser solo ceros.`;
  return '';
}

export function validarMontoDecimal(valor, etiqueta = 'El monto') {
  const str = String(valor ?? '').trim();
  if (!str) return `${etiqueta} es obligatorio.`;
  if (!REGEX.DECIMAL_MONTO.test(str)) {
    return `${etiqueta} debe ser un decimal válido (máx. 1 punto y 2 decimales).`;
  }
  if (Number(str) < 0.01) return `${etiqueta} debe ser mayor o igual a $0.01.`;
  return '';
}

export function validarCampoPerfil(campo, form) {
  switch (campo) {
    case 'username':
      return REGEX.USERNAME.test((form.username || '').trim()) ? '' : 'Usuario de 4 a 50 caracteres (letras, números, . _ -).';
    case 'password':
      return REGEX.PASSWORD_SEGURA.test(form.password || '') ? '' : '12 a 100 chars con mayúscula, minúscula, número y carácter especial (@$!%*?&.#_-).';
    case 'confirmPassword':
      return form.password === form.confirmPassword ? '' : 'Las contraseñas no coinciden.';
    case 'nombre':
      return validarNombreMexicano(form.nombre, 'El primer nombre', true);
    case 'segundoNombre':
      return validarNombreMexicano(form.segundoNombre, 'El segundo nombre', false);
    case 'apellidoPaterno':
      return validarNombreMexicano(form.apellidoPaterno, 'El apellido paterno', true);
    case 'apellidoMaterno':
      return validarNombreMexicano(form.apellidoMaterno, 'El apellido materno', false);
    case 'fechaNacimiento':
      return validarEdad(form.fechaNacimiento);
    case 'entidadNacimiento':
      return /^(0[1-9]|[12][0-9]|3[0-2]|NE)$/.test(form.entidadNacimiento || '') ? '' : 'Selecciona la entidad de nacimiento.';
    case 'curp':
      return REGEX.CURP.test((form.curp || '').trim().toUpperCase()) ? '' : 'CURP inválida (18 caracteres oficiales RENAPO).';
    case 'rfc':
      return REGEX.RFC.test((form.rfc || '').trim().toUpperCase()) ? '' : 'RFC inválido (12 o 13 caracteres SAT).';
    case 'correoElectronico': {
      const e = (form.correoElectronico || '').trim();
      return e.length <= 100 && REGEX.EMAIL.test(e) ? '' : 'Correo electrónico inválido (máx. 100 caracteres).';
    }
    case 'telefonoMovil':
      return validarTelefono10(form.telefonoMovil, true, 'El teléfono celular');
    case 'telefonoAlternativo':
      return validarTelefono10(form.telefonoAlternativo, false, 'El teléfono alternativo');
    case 'calle': {
      const s = (form.calle || '').trim();
      return s.length >= 3 && s.length <= 100 ? '' : 'La calle debe tener entre 3 y 100 caracteres.';
    }
    case 'numeroExterior': {
      const s = (form.numeroExterior || '').trim();
      return s.length >= 1 && s.length <= 10 ? '' : 'El número exterior debe tener entre 1 y 10 caracteres.';
    }
    case 'numeroInterior': {
      const s = (form.numeroInterior || '').trim();
      return s.length <= 10 ? '' : 'El número interior no debe exceder 10 caracteres.';
    }
    case 'colonia': {
      const s = (form.colonia || '').trim();
      return s.length >= 2 && s.length <= 80 ? '' : 'La colonia debe tener entre 2 y 80 caracteres.';
    }
    case 'claveEntidad':
      return /^[0-9]{2}$/.test(form.claveEntidad || '') ? '' : 'Selecciona una entidad federativa.';
    case 'municipio':
      return (form.municipio || '').trim().length >= 2 ? '' : 'Selecciona un municipio perteneciente a la entidad.';
    case 'codigoPostal':
      return REGEX.CP_5.test((form.codigoPostal || '').trim()) ? '' : 'El código postal debe tener exactamente 5 dígitos.';
    case 'empresa': {
      const s = (form.empresa || '').trim();
      return s.length >= 3 && s.length <= 100 ? '' : 'La empresa debe tener entre 3 y 100 caracteres.';
    }
    case 'ingresoMensual':
      return validarMontoDecimal(form.ingresoMensual, 'El ingreso mensual');
    case 'idGenero':
      return Number(form.idGenero) > 0 ? '' : 'Selecciona tu género.';
    case 'idNacionalidad':
      return Number(form.idNacionalidad) > 0 ? '' : 'Selecciona tu nacionalidad.';
    case 'idEstadoCivil':
      return Number(form.idEstadoCivil) > 0 ? '' : 'Selecciona tu estado civil.';
    case 'idProfesion':
      return Number(form.idProfesion) > 0 ? '' : 'Selecciona tu profesión.';
    case 'idMontoOperacion':
      return Number(form.idMontoOperacion) > 0 ? '' : 'Selecciona tu rango de monto de operación.';
    default:
      return '';
  }
}

export function validarRegistroCompleto(form, incluirCredenciales = true) {
  const campos = [
    ...(incluirCredenciales ? ['username', 'password', 'confirmPassword'] : []),
    'nombre', 'segundoNombre', 'apellidoPaterno', 'apellidoMaterno',
    'fechaNacimiento', 'entidadNacimiento', 'curp', 'rfc',
    'idGenero', 'idNacionalidad', 'idEstadoCivil',
    'correoElectronico', 'telefonoMovil', 'telefonoAlternativo',
    'idProfesion', 'idMontoOperacion', 'empresa', 'ingresoMensual',
    'claveEntidad', 'municipio', 'calle', 'numeroExterior', 'numeroInterior', 'colonia', 'codigoPostal'
  ];

  const errores = {};
  for (const c of campos) {
    const err = validarCampoPerfil(c, form);
    if (err) errores[c] = err;
  }
  return errores;
}

export function validarBusquedaSegura(texto) {
  if (!texto) return '';
  if (texto.length > 60) return 'La búsqueda no debe superar 60 caracteres.';
  if (!REGEX.BUSQUEDA_SEGURA.test(texto)) {
    return 'La búsqueda contiene caracteres no permitidos.';
  }
  return '';
}

export function validarReferenciaLocal(referencia, tipoReferencia) {
  const ref = (referencia || '').trim();
  if (!ref) return 'La referencia es obligatoria.';
  if (/^0+$/.test(ref) || /^(.)\1{5,}$/.test(ref) || ref.endsWith('99999')) {
    return 'Referencia inválida (no puede ser solo ceros, dígitos iguales ni terminar en 99999).';
  }
  if (tipoReferencia === 'TELEFONO') {
    if (!REGEX.TELEFONO_10.test(ref)) {
      return 'Para recargas ingresa exactamente 10 dígitos numéricos.';
    }
    return '';
  }
  if (!REGEX.REF_SERVICIO.test(ref)) {
    return 'La referencia debe tener entre 4 y 60 caracteres (letras, números, - o _, sin espacios).';
  }
  return '';
}

export function formatearMoneda(valor) {
  if (valor === null || valor === undefined || Number.isNaN(Number(valor))) return '$0.00';
  return new Intl.NumberFormat('es-MX', { style: 'currency', currency: 'MXN' }).format(Number(valor));
}
