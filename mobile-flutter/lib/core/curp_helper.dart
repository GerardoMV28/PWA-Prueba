class CurpExtractedData {
  final DateTime? fechaNacimiento;
  final String sexo;
  final int idGenero;
  final String? entidadNacimiento;
  final String rfcBase10;

  CurpExtractedData({
    required this.fechaNacimiento,
    required this.sexo,
    required this.idGenero,
    required this.entidadNacimiento,
    required this.rfcBase10,
  });
}

class CurpHelper {
  static const Map<String, String> curpToClaveInegi = {
    'AS': '01', 'BC': '02', 'BS': '03', 'CC': '04', 'CL': '05', 'CM': '06',
    'CS': '07', 'CH': '08', 'DF': '09', 'DG': '10', 'GT': '11', 'GR': '12',
    'HG': '13', 'JC': '14', 'MC': '15', 'MN': '16', 'MS': '17', 'NT': '18',
    'NL': '19', 'OC': '20', 'PL': '21', 'QT': '22', 'QR': '23', 'SP': '24',
    'SL': '25', 'SR': '26', 'TC': '27', 'TS': '28', 'TL': '29', 'VZ': '30',
    'YN': '31', 'ZS': '32', 'NE': 'NE',
  };

  static final Map<String, String> claveInegiToCurp = {
    for (final e in curpToClaveInegi.entries) e.value: e.key,
  };

  static const Set<String> _preposiciones = {
    'DA', 'DAS', 'DE', 'DEL', 'DER', 'DI', 'DIE', 'DD', 'EL', 'LA', 'LOS', 'LAS', 'LE', 'LES', 'MAC', 'MC', 'VAN', 'VON', 'Y'
  };

  static String _limpiar(String raw) {
    const mapa = {
      'Á': 'A', 'É': 'E', 'Í': 'I', 'Ó': 'O', 'Ú': 'U', 'Ü': 'U', 'Ñ': 'X',
      'á': 'A', 'é': 'E', 'í': 'I', 'ó': 'O', 'ú': 'U', 'ü': 'U', 'ñ': 'X',
    };
    final sb = StringBuffer();
    for (final rune in raw.toUpperCase().runes) {
      final ch = String.fromCharCode(rune);
      sb.write(mapa[ch] ?? ch);
    }
    return sb.toString().replaceAll(RegExp(r'[^A-Z ]'), ' ').trim();
  }

  static String _palabraSignificativa(String texto, {bool esNombre = false}) {
    final partes = _limpiar(texto).split(RegExp(r'\s+')).where((e) => e.isNotEmpty).toList();
    if (partes.isEmpty) return '';
    if (esNombre && partes.length > 1 && ['MARIA', 'MA', 'JOSE', 'J'].contains(partes.first)) {
      partes.removeAt(0);
    }
    final filtradas = partes.where((p) => !_preposiciones.contains(p)).toList();
    return filtradas.isNotEmpty ? filtradas.first : partes.first;
  }

  static String _primeraVocalInterna(String w) {
    for (int i = 1; i < w.length; i++) {
      if ('AEIOU'.contains(w[i])) return w[i];
    }
    return 'X';
  }

  static String _primeraConsonanteInterna(String w) {
    for (int i = 1; i < w.length; i++) {
      if ('BCDFGHJKLMNPQRSTVWXYZ'.contains(w[i])) return w[i];
    }
    return 'X';
  }

  static ({String? curpBase16, String rfcBase10})? calcularBase({
    required String nombre,
    String segundoNombre = '',
    required String apellidoPaterno,
    String apellidoMaterno = '',
    required DateTime? fechaNacimiento,
    required String sexo,
    required String entidadClave,
  }) {
    final apPat = _palabraSignificativa(apellidoPaterno);
    final apMat = _palabraSignificativa(apellidoMaterno);
    final nom = _palabraSignificativa('$nombre $segundoNombre'.trim(), esNombre: true);
    if (apPat.isEmpty || nom.isEmpty || fechaNacimiento == null) return null;

    final p4 = '${apPat[0]}${_primeraVocalInterna(apPat)}${apMat.isNotEmpty ? apMat[0] : 'X'}${nom[0]}';
    final yy = (fechaNacimiento.year % 100).toString().padLeft(2, '0');
    final mm = fechaNacimiento.month.toString().padLeft(2, '0');
    final dd = fechaNacimiento.day.toString().padLeft(2, '0');
    final rfcBase10 = '$p4$yy$mm$dd';

    final curpEnt = claveInegiToCurp[entidadClave.toUpperCase()];
    if (curpEnt == null) return (curpBase16: null, rfcBase10: rfcBase10);

    final sexoChar = sexo.toUpperCase().startsWith('F') ? 'M' : 'H';
    final cons3 = '${_primeraConsonanteInterna(apPat)}${apMat.isNotEmpty ? _primeraConsonanteInterna(apMat) : 'X'}${_primeraConsonanteInterna(nom)}';
    return (curpBase16: '$p4$yy$mm$dd$sexoChar$curpEnt$cons3', rfcBase10: rfcBase10);
  }

  static CurpExtractedData? extraerDeCurp(String raw) {
    final curp = raw.trim().toUpperCase();
    if (!RegExp(r'^[A-Z]{4}[0-9]{6}[HM][A-Z]{2}[B-DF-HJ-NP-TV-Z]{3}[A-Z0-9][0-9]$').hasMatch(curp)) {
      return null;
    }
    final yy = int.parse(curp.substring(4, 6));
    final mm = int.parse(curp.substring(6, 8));
    final dd = int.parse(curp.substring(8, 10));
    final century = RegExp(r'^[0-9]$').hasMatch(curp[16]) ? 1900 : 2000;
    final yyyy = century + yy;
    DateTime? fecha;
    try {
      final dt = DateTime(yyyy, mm, dd);
      if (dt.year == yyyy && dt.month == mm && dt.day == dd) fecha = dt;
    } catch (_) {}

    final isFem = curp[10] == 'M';
    return CurpExtractedData(
      fechaNacimiento: fecha,
      sexo: isFem ? 'FEMENINO' : 'MASCULINO',
      idGenero: isFem ? 2 : 1,
      entidadNacimiento: curpToClaveInegi[curp.substring(11, 13)],
      rfcBase10: curp.substring(0, 10),
    );
  }
}
