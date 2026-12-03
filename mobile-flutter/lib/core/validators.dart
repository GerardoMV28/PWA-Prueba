import 'package:intl/intl.dart';

class Validators {
  static final RegExp nombreMx = RegExp(r'^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ ]{2,62}$');
  static final RegExp curp = RegExp(r'^[A-Z]{4}[0-9]{6}[HM][A-Z]{2}[B-DF-HJ-NP-TV-Z]{3}[A-Z0-9][0-9]$');
  static final RegExp rfc = RegExp(r'^[A-ZÑ&]{3,4}[0-9]{6}[A-Z0-9]{3}$');
  static final RegExp email = RegExp(r'^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$');
  static final RegExp telefono10 = RegExp(r'^[0-9]{10}$');
  static final RegExp cp5 = RegExp(r'^[0-9]{5}$');
  static final RegExp username = RegExp(r'^[a-zA-Z0-9._-]{4,50}$');
  static final RegExp passwordSegura = RegExp(r'^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&.#_-]).{12,100}$');
  static final RegExp otp6 = RegExp(r'^[0-9]{6}$');
  static final RegExp decimalMonto = RegExp(r'^\d{1,10}(\.\d{1,2})?$');
  static final RegExp busquedaSegura = RegExp(r'^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ0-9 .,&\-_/#()]*$');
  static final RegExp refServicio = RegExp(r'^[A-Za-z0-9\-_]{4,60}$');

  static String? validarNombre(String? value, String campo, {bool obligatorio = true}) {
    final v = (value ?? '').trim();
    if (v.isEmpty) return obligatorio ? '$campo es obligatorio.' : null;
    if (v.length < 2 || v.length > 62) return '$campo debe tener entre 2 y 62 caracteres.';
    if (!nombreMx.hasMatch(v)) return '$campo solo debe contener letras, acentos, Ñ y espacios.';
    return null;
  }

  static String? validarUsuario(String? value) {
    final v = (value ?? '').trim();
    return username.hasMatch(v) ? null : 'Usuario de 4 a 50 caracteres (letras, números, . _ -).';
  }

  static String? validarPassword(String? value) {
    final v = value ?? '';
    return passwordSegura.hasMatch(v)
        ? null
        : '12 a 100 chars con mayúscula, minúscula, número y símbolo (@\$!%*?&.#_-).';
  }

  static String? validarOtp6(String? value) {
    final v = (value ?? '').trim();
    return otp6.hasMatch(v) ? null : 'Ingresa exactamente 6 dígitos de Google Authenticator.';
  }

  static String? validarCurp(String? value) {
    final v = (value ?? '').trim().toUpperCase();
    return curp.hasMatch(v) ? null : 'Formato de CURP RENAPO inválido (18 caracteres).';
  }

  static String? validarRfc(String? value) {
    final v = (value ?? '').trim().toUpperCase();
    return rfc.hasMatch(v) ? null : 'Formato de RFC SAT inválido (12 o 13 caracteres).';
  }

  static String? validarEmail(String? value) {
    final v = (value ?? '').trim();
    if (v.length > 100 || !email.hasMatch(v)) return 'Correo electrónico inválido (máx. 100 chars).';
    return null;
  }

  static String? validarTelefono(String? value, {bool obligatorio = true}) {
    final v = (value ?? '').trim();
    if (v.isEmpty) return obligatorio ? 'El teléfono es obligatorio.' : null;
    if (!telefono10.hasMatch(v)) return 'Debe contener exactamente 10 dígitos numéricos.';
    if (RegExp(r'^0+$').hasMatch(v)) return 'El teléfono no puede ser solo ceros.';
    return null;
  }

  static String? validarCp(String? value) {
    final v = (value ?? '').trim();
    return cp5.hasMatch(v) ? null : 'El código postal debe tener exactamente 5 dígitos.';
  }

  static String? validarMontoDecimal(String? value, String campo) {
    final v = (value ?? '').trim();
    if (v.isEmpty) return '$campo es obligatorio.';
    if (!decimalMonto.hasMatch(v)) return '$campo debe ser decimal válido (máx. 2 decimales).';
    final n = double.tryParse(v) ?? 0;
    if (n < 0.01) return '$campo debe ser ≥ \$0.01.';
    return null;
  }

  static String? validarBusqueda(String? value) {
    final v = value ?? '';
    if (v.length > 60) return 'Máximo 60 caracteres en búsqueda.';
    if (!busquedaSegura.hasMatch(v)) return 'Caracteres no permitidos en búsqueda.';
    return null;
  }

  static String? validarEdad(DateTime? fechaNacimiento) {
    if (fechaNacimiento == null) return 'Selecciona tu fecha de nacimiento.';
    final hoy = DateTime.now();
    if (!fechaNacimiento.isBefore(hoy)) return 'La fecha debe ser pasada.';
    int edad = hoy.year - fechaNacimiento.year;
    if (hoy.month < fechaNacimiento.month ||
        (hoy.month == fechaNacimiento.month && hoy.day < fechaNacimiento.day)) {
      edad--;
    }
    if (edad < 18) return 'Debes ser mayor de 18 años.';
    if (edad > 120) return 'Edad máxima permitida: 120 años.';
    return null;
  }

  static String? validarReferencia(String? value, String? tipoReferencia) {
    final v = (value ?? '').trim();
    if (v.isEmpty) return 'La referencia es obligatoria.';
    if (RegExp(r'^0+$').hasMatch(v) || RegExp(r'^(.)\1{5,}$').hasMatch(v) || v.endsWith('99999')) {
      return 'Referencia inválida (solo ceros, dígitos repetidos o terminación 99999).';
    }
    if (tipoReferencia == 'TELEFONO') {
      return telefono10.hasMatch(v) ? null : 'Ingresa un número de exactamente 10 dígitos.';
    }
    return refServicio.hasMatch(v) ? null : 'Referencia de 4 a 60 caracteres (letras, números, - o _, sin espacios).';
  }

  static String formatearMoneda(num? monto) {
    final formatter = NumberFormat.currency(locale: 'es_MX', symbol: '\$');
    return formatter.format(monto ?? 0);
  }
}
