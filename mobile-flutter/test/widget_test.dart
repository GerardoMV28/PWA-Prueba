import 'package:flutter_test/flutter_test.dart';
import 'package:gestopago_mobile/core/curp_helper.dart';
import 'package:gestopago_mobile/core/validators.dart';

void main() {
  test('Validación de nombres mexicanos (2 a 62 caracteres)', () {
    expect(Validators.validarNombre('Al', 'Nombre'), isNull);
    expect(Validators.validarNombre('Juan Carlos', 'Nombre'), isNull);
    expect(Validators.validarNombre('A', 'Nombre'), isNotNull);
    expect(Validators.validarNombre('A' * 63, 'Nombre'), isNotNull);
    expect(Validators.validarNombre('Nombre123', 'Nombre'), isNotNull);
  });

  test('Validación de CURP, RFC, teléfono no solo ceros y contraseña fuerte (12-100)', () {
    expect(Validators.validarCurp('PELJ000515HDFRNR01'), isNull);
    expect(Validators.validarCurp('CURP-MAL'), isNotNull);
    expect(Validators.validarRfc('PELJ000515AB1'), isNull);
    expect(Validators.validarTelefono('5512345678'), isNull);
    expect(Validators.validarTelefono('0000000000'), isNotNull);
    expect(Validators.validarPassword('ClaveSegura2026!'), isNull);
    expect(Validators.validarPassword('Corta1!'), isNotNull);
  });

  test('Autorrelleno bidireccional CURP <-> Datos personales', () {
    final extracted = CurpHelper.extraerDeCurp('PELJ950820HDFRNR01');
    expect(extracted, isNotNull);
    expect(extracted!.sexo, 'MASCULINO');
    expect(extracted.entidadNacimiento, '09');
    expect(extracted.fechaNacimiento, DateTime(1995, 8, 20));

    final base = CurpHelper.calcularBase(
      nombre: 'Juan',
      apellidoPaterno: 'Perez',
      apellidoMaterno: 'Lopez',
      fechaNacimiento: DateTime(1995, 8, 20),
      sexo: 'MASCULINO',
      entidadClave: '09',
    );
    expect(base, isNotNull);
    expect(base!.curpBase16!.startsWith('PELJ950820HDF'), isTrue);
  });

  test('Validación de búsqueda segura y referencias', () {
    expect(Validators.validarBusqueda('Telcel 50'), isNull);
    expect(Validators.validarBusqueda('<script>alert(1)</script>'), isNotNull);
    expect(Validators.validarReferencia('5512345678', 'TELEFONO'), isNull);
    expect(Validators.validarReferencia('1234599999', 'TELEFONO'), isNotNull);
    expect(Validators.validarReferencia('CFE-987654', 'REFERENCIA_SERVICIO'), isNull);
  });
}
