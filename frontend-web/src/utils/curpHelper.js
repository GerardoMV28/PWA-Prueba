// Utilidad bidireccional CURP <-> Datos Personales (Reglas oficiales RENAPO México)

export const ENTIDADES_CURP = [
  { clave: '01', curp: 'AS', nombre: 'Aguascalientes' },
  { clave: '02', curp: 'BC', nombre: 'Baja California' },
  { clave: '03', curp: 'BS', nombre: 'Baja California Sur' },
  { clave: '04', curp: 'CC', nombre: 'Campeche' },
  { clave: '05', curp: 'CL', nombre: 'Coahuila' },
  { clave: '06', curp: 'CM', nombre: 'Colima' },
  { clave: '07', curp: 'CS', nombre: 'Chiapas' },
  { clave: '08', curp: 'CH', nombre: 'Chihuahua' },
  { clave: '09', curp: 'DF', nombre: 'Ciudad de México' },
  { clave: '10', curp: 'DG', nombre: 'Durango' },
  { clave: '11', curp: 'GT', nombre: 'Guanajuato' },
  { clave: '12', curp: 'GR', nombre: 'Guerrero' },
  { clave: '13', curp: 'HG', nombre: 'Hidalgo' },
  { clave: '14', curp: 'JC', nombre: 'Jalisco' },
  { clave: '15', curp: 'MC', nombre: 'Estado de México' },
  { clave: '16', curp: 'MN', nombre: 'Michoacán' },
  { clave: '17', curp: 'MS', nombre: 'Morelos' },
  { clave: '18', curp: 'NT', nombre: 'Nayarit' },
  { clave: '19', curp: 'NL', nombre: 'Nuevo León' },
  { clave: '20', curp: 'OC', nombre: 'Oaxaca' },
  { clave: '21', curp: 'PL', nombre: 'Puebla' },
  { clave: '22', curp: 'QT', nombre: 'Querétaro' },
  { clave: '23', curp: 'QR', nombre: 'Quintana Roo' },
  { clave: '24', curp: 'SP', nombre: 'San Luis Potosí' },
  { clave: '25', curp: 'SL', nombre: 'Sinaloa' },
  { clave: '26', curp: 'SR', nombre: 'Sonora' },
  { clave: '27', curp: 'TC', nombre: 'Tabasco' },
  { clave: '28', curp: 'TS', nombre: 'Tamaulipas' },
  { clave: '29', curp: 'TL', nombre: 'Tlaxcala' },
  { clave: '30', curp: 'VZ', nombre: 'Veracruz' },
  { clave: '31', curp: 'YN', nombre: 'Yucatán' },
  { clave: '32', curp: 'ZS', nombre: 'Zacatecas' },
  { clave: 'NE', curp: 'NE', nombre: 'Nacido en el Extranjero' }
];

const ANTISONANTES = new Set([
  'BACA','BAKA','BUEI','BUEY','CACA','CACO','CAGA','CAGO','CAKA','CAKO','COGE','COGI',
  'COJA','COJE','COJI','COJO','COLA','CULO','FALO','FETO','GETA','GUEI','GUEY','JETA',
  'JOTO','KACA','KACO','KAGA','KAGO','KAKA','KAKO','KOGE','KOGI','KOJA','KOJE','KOJI',
  'KOJO','KOLA','KULO','LILO','LOCA','LOCO','LOKA','LOKO','MAME','MAMO','MEAR','MEAS',
  'MEON','MIAR','MION','MOCO','MOKO','MULA','MULO','NACA','NACO','PEDA','PEDO','PENE',
  'PIPI','PITO','POPO','PUTA','PUTO','QULO','RATA','ROBA','ROBE','ROBO','RUIN','SENO',
  'TETA','VACA','VAGA','VAGO','VAKA','VUEI','VUEY','WUEI','WUEY'
]);

const PREPOSICIONES = new Set(['DA','DAS','DE','DEL','DER','DI','DIE','DD','EL','LA','LOS','LAS','LE','LES','MAC','MC','VAN','VON','Y']);

function limpiarPalabra(txt) {
  return (txt || '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toUpperCase()
    .replace(/Ñ/g, 'X')
    .replace(/[^A-Z ]/g, ' ')
    .trim();
}

function palabraSignificativa(texto, esNombre = false) {
  const partes = limpiarPalabra(texto).split(/\s+/).filter(Boolean);
  if (partes.length === 0) return '';
  if (esNombre && partes.length > 1 && (partes[0] === 'MARIA' || partes[0] === 'MA' || partes[0] === 'JOSE' || partes[0] === 'J')) {
    partes.shift();
  }
  const filtradas = partes.filter((p) => !PREPOSICIONES.has(p));
  return filtradas[0] || partes[0] || '';
}

function primeraVocalInterna(palabra) {
  for (let i = 1; i < palabra.length; i++) {
    if ('AEIOU'.includes(palabra[i])) return palabra[i];
  }
  return 'X';
}

function primeraConsonanteInterna(palabra) {
  for (let i = 1; i < palabra.length; i++) {
    const ch = palabra[i];
    if ('BCDFGHJKLMNPQRSTVWXYZ'.includes(ch)) return ch;
  }
  return 'X';
}

/**
 * Calcula los 16 caracteres base oficiales de la CURP y los 10 caracteres base del RFC
 * a partir de los datos personales capturados.
 */
export function calcularBaseCurpYRfc({
  nombre,
  segundoNombre,
  apellidoPaterno,
  apellidoMaterno,
  fechaNacimiento,
  sexo,
  entidadNacimiento
}) {
  const apPat = palabraSignificativa(apellidoPaterno, false);
  const apMat = palabraSignificativa(apellidoMaterno, false);
  const nombresCompletos = `${nombre || ''} ${segundoNombre || ''}`.trim();
  const nom = palabraSignificativa(nombresCompletos, true);

  if (!apPat || !nom || !fechaNacimiento || !/^\d{4}-\d{2}-\d{2}$/.test(fechaNacimiento)) {
    return null;
  }

  let prefijo4 = (
    (apPat[0] || 'X') +
    primeraVocalInterna(apPat) +
    (apMat ? apMat[0] : 'X') +
    (nom[0] || 'X')
  ).toUpperCase();

  if (ANTISONANTES.has(prefijo4)) {
    prefijo4 = `${prefijo4[0]}X${prefijo4.slice(2)}`;
  }

  const [yyyy, mm, dd] = fechaNacimiento.split('-');
  const yy = yyyy.slice(2);
  const rfcBase10 = `${prefijo4}${yy}${mm}${dd}`;

  const sexoLetra = (sexo || '').toUpperCase().startsWith('F') || (sexo || '').toUpperCase() === 'M' ? 'M' : 'H';
  const ent = ENTIDADES_CURP.find((e) => e.clave === entidadNacimiento || e.curp === entidadNacimiento);
  if (!ent) {
    return { curpBase16: null, rfcBase10 };
  }

  const consonantes3 =
    primeraConsonanteInterna(apPat) +
    (apMat ? primeraConsonanteInterna(apMat) : 'X') +
    primeraConsonanteInterna(nom);

  const curpBase16 = `${prefijo4}${yy}${mm}${dd}${sexoLetra}${ent.curp}${consonantes3}`;
  return { curpBase16, rfcBase10 };
}

/**
 * Extrae fecha de nacimiento, sexo, entidad de nacimiento y base de RFC
 * cuando el usuario ingresa una CURP de 18 caracteres.
 */
export function extraerDatosDeCurp(curpRaw) {
  const curp = (curpRaw || '').trim().toUpperCase();
  if (!/^[A-Z]{4}[0-9]{6}[HM][A-Z]{2}[B-DF-HJ-NP-TV-Z]{3}[A-Z0-9][0-9]$/.test(curp)) {
    return null;
  }

  const yy = parseInt(curp.slice(4, 6), 10);
  const mm = curp.slice(6, 8);
  const dd = curp.slice(8, 10);
  const homoclaveSiglo = curp[16];
  const siglo = /[0-9]/.test(homoclaveSiglo) ? 1900 : 2000;
  const yyyy = siglo + yy;
  const fechaNacimiento = `${yyyy}-${mm}-${dd}`;

  // Verificar que sea una fecha real de calendario
  const dt = new Date(`${fechaNacimiento}T00:00:00`);
  const fechaValida =
    !Number.isNaN(dt.getTime()) &&
    dt.getFullYear() === yyyy &&
    dt.getMonth() + 1 === parseInt(mm, 10) &&
    dt.getDate() === parseInt(dd, 10);

  const sexoLetra = curp[10];
  const sexo = sexoLetra === 'M' ? 'FEMENINO' : 'MASCULINO';
  const idGenero = sexoLetra === 'M' ? 2 : 1;

  const codigoEnt = curp.slice(11, 13);
  const entidad = ENTIDADES_CURP.find((e) => e.curp === codigoEnt);

  return {
    fechaNacimiento: fechaValida ? fechaNacimiento : null,
    sexo,
    idGenero,
    entidadNacimiento: entidad ? entidad.clave : null,
    rfcBase10: curp.slice(0, 10)
  };
}
