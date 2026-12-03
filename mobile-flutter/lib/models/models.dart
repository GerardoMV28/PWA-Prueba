class UserProfile {
  final int usuarioId;
  final int clienteId;
  final String username;
  final String correoElectronico;
  final String nombreCompleto;
  final String? curp;
  final String? rfc;
  final String? telefonoMovil;
  final String? numeroCuenta;
  final double saldoDisponible;
  final double? montoOperacionMax;
  final String? estatusCuenta;
  final bool totpEnabled;

  UserProfile({
    required this.usuarioId,
    required this.clienteId,
    required this.username,
    required this.correoElectronico,
    required this.nombreCompleto,
    this.curp,
    this.rfc,
    this.telefonoMovil,
    this.numeroCuenta,
    required this.saldoDisponible,
    this.montoOperacionMax,
    this.estatusCuenta,
    this.totpEnabled = false,
  });

  factory UserProfile.fromJson(Map<String, dynamic> json) {
    return UserProfile(
      usuarioId: (json['usuarioId'] as num).toInt(),
      clienteId: (json['clienteId'] as num).toInt(),
      username: json['username']?.toString() ?? '',
      correoElectronico: json['correoElectronico']?.toString() ?? '',
      nombreCompleto: json['nombreCompleto']?.toString() ?? '',
      curp: json['curp']?.toString(),
      rfc: json['rfc']?.toString(),
      telefonoMovil: json['telefonoMovil']?.toString(),
      numeroCuenta: json['numeroCuenta']?.toString(),
      saldoDisponible: (json['saldoDisponible'] as num?)?.toDouble() ?? 0.0,
      montoOperacionMax: (json['montoOperacionMax'] as num?)?.toDouble(),
      estatusCuenta: json['estatusCuenta']?.toString(),
      totpEnabled: json['totpEnabled'] == true,
    );
  }

  Map<String, dynamic> toJson() => {
        'usuarioId': usuarioId,
        'clienteId': clienteId,
        'username': username,
        'correoElectronico': correoElectronico,
        'nombreCompleto': nombreCompleto,
        'curp': curp,
        'rfc': rfc,
        'telefonoMovil': telefonoMovil,
        'numeroCuenta': numeroCuenta,
        'saldoDisponible': saldoDisponible,
        'montoOperacionMax': montoOperacionMax,
        'estatusCuenta': estatusCuenta,
        'totpEnabled': totpEnabled,
      };
}

class AuthResponseModel {
  final bool requiresTwoFactor;
  final String? challengeToken;
  final String? totpSecret;
  final String? totpUri;
  final String? accessToken;
  final String? refreshToken;
  final String tokenType;
  final String mensaje;
  final UserProfile? usuario;

  AuthResponseModel({
    required this.requiresTwoFactor,
    this.challengeToken,
    this.totpSecret,
    this.totpUri,
    this.accessToken,
    this.refreshToken,
    required this.tokenType,
    required this.mensaje,
    this.usuario,
  });

  factory AuthResponseModel.fromJson(Map<String, dynamic> json) {
    return AuthResponseModel(
      requiresTwoFactor: json['requiresTwoFactor'] == true,
      challengeToken: json['challengeToken']?.toString(),
      totpSecret: json['totpSecret']?.toString(),
      totpUri: json['totpUri']?.toString(),
      accessToken: json['accessToken']?.toString(),
      refreshToken: json['refreshToken']?.toString(),
      tokenType: json['tokenType']?.toString() ?? 'Bearer',
      mensaje: json['mensaje']?.toString() ?? '',
      usuario: json['usuario'] is Map<String, dynamic>
          ? UserProfile.fromJson(json['usuario'] as Map<String, dynamic>)
          : null,
    );
  }
}

class ProductoModel {
  final String id;
  final String idServicio;
  final String? sku;
  final String nombre;
  final String? descripcion;
  final double? precio;
  final String categoria;
  final String? logoUrl;
  final String? tipoReferencia;
  final String? formatoReferencia;
  final bool activo;

  ProductoModel({
    required this.id,
    required this.idServicio,
    this.sku,
    required this.nombre,
    this.descripcion,
    this.precio,
    required this.categoria,
    this.logoUrl,
    this.tipoReferencia,
    this.formatoReferencia,
    required this.activo,
  });

  factory ProductoModel.fromJson(Map<String, dynamic> json) {
    return ProductoModel(
      id: json['id']?.toString() ?? '',
      idServicio: json['idServicio']?.toString() ?? json['categoria']?.toString() ?? 'SERVICIO',
      sku: json['sku']?.toString(),
      nombre: json['nombre']?.toString() ?? 'Servicio',
      descripcion: json['descripcion']?.toString(),
      precio: (json['precio'] as num?)?.toDouble(),
      categoria: json['categoria']?.toString() ?? 'Servicios',
      logoUrl: json['logoUrl']?.toString(),
      tipoReferencia: json['tipoReferencia']?.toString(),
      formatoReferencia: json['formatoReferencia']?.toString(),
      activo: json['activo'] != false,
    );
  }
}

class ValidarReferenciaModel {
  final bool valida;
  final String mensaje;
  final String? nombreProducto;
  final String? logoProveedor;
  final double? montoSugerido;
  final bool montoFijo;
  final String? formatoEsperado;
  final String? validationToken;

  ValidarReferenciaModel({
    required this.valida,
    required this.mensaje,
    this.nombreProducto,
    this.logoProveedor,
    this.montoSugerido,
    required this.montoFijo,
    this.formatoEsperado,
    this.validationToken,
  });

  factory ValidarReferenciaModel.fromJson(Map<String, dynamic> json) {
    return ValidarReferenciaModel(
      valida: json['valida'] == true,
      mensaje: json['mensaje']?.toString() ?? '',
      nombreProducto: json['nombreProducto']?.toString(),
      logoProveedor: json['logoProveedor']?.toString(),
      montoSugerido: (json['montoSugerido'] as num?)?.toDouble(),
      montoFijo: json['montoFijo'] == true,
      formatoEsperado: json['formatoEsperado']?.toString(),
      validationToken: json['validationToken']?.toString(),
    );
  }
}

class TransaccionModel {
  final String folio;
  final String? idempotencyKey;
  final String numeroCuenta;
  final String idServicio;
  final String idProducto;
  final String? nombreProducto;
  final String? logoProveedor;
  final double monto;
  final String referencia;
  final String estatus;
  final double? saldoAnterior;
  final double? saldoPosterior;
  final String? folioProveedor;
  final String? autorizacionProveedor;
  final String? mensaje;
  final String? motivoFalla;
  final String? fechaHora;

  TransaccionModel({
    required this.folio,
    this.idempotencyKey,
    required this.numeroCuenta,
    required this.idServicio,
    required this.idProducto,
    this.nombreProducto,
    this.logoProveedor,
    required this.monto,
    required this.referencia,
    required this.estatus,
    this.saldoAnterior,
    this.saldoPosterior,
    this.folioProveedor,
    this.autorizacionProveedor,
    this.mensaje,
    this.motivoFalla,
    this.fechaHora,
  });

  factory TransaccionModel.fromJson(Map<String, dynamic> json) {
    return TransaccionModel(
      folio: json['folio']?.toString() ?? '',
      idempotencyKey: json['idempotencyKey']?.toString(),
      numeroCuenta: json['numeroCuenta']?.toString() ?? '',
      idServicio: json['idServicio']?.toString() ?? '',
      idProducto: json['idProducto']?.toString() ?? '',
      nombreProducto: json['nombreProducto']?.toString(),
      logoProveedor: json['logoProveedor']?.toString(),
      monto: (json['monto'] as num?)?.toDouble() ?? 0.0,
      referencia: json['referencia']?.toString() ?? '',
      estatus: json['estatus']?.toString() ?? 'PENDIENTE',
      saldoAnterior: (json['saldoAnterior'] as num?)?.toDouble(),
      saldoPosterior: (json['saldoPosterior'] as num?)?.toDouble(),
      folioProveedor: json['folioProveedor']?.toString(),
      autorizacionProveedor: json['autorizacionProveedor']?.toString(),
      mensaje: json['mensaje']?.toString(),
      motivoFalla: json['motivoFalla']?.toString(),
      fechaHora: json['fechaHora']?.toString(),
    );
  }
}
