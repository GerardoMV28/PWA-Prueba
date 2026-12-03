import 'dart:convert';
import 'package:http/http.dart' as http;
import '../core/api_config.dart';
import '../models/models.dart';

class ApiException implements Exception {
  final String message;
  final int? statusCode;
  ApiException(this.message, [this.statusCode]);

  @override
  String toString() => message;
}

class ApiService {
  Future<Map<String, String>> _headers({String? token, String? confirmationToken}) async {
    final headers = <String, String>{
      'Content-Type': 'application/json',
      'Accept': 'application/json',
    };
    if (token != null && token.isNotEmpty) {
      headers['Authorization'] = 'Bearer $token';
    }
    if (confirmationToken != null && confirmationToken.isNotEmpty) {
      headers['X-Confirmation-Token'] = confirmationToken;
    }
    return headers;
  }

  dynamic _procesarRespuesta(http.Response response) {
    dynamic body;
    if (response.body.isNotEmpty) {
      try {
        body = jsonDecode(utf8.decode(response.bodyBytes));
      } catch (_) {
        body = response.body;
      }
    }

    if (response.statusCode >= 200 && response.statusCode < 300) {
      return body;
    }

    if (body is Map<String, dynamic>) {
      if (body['detalles'] is Map) {
        final detalles = (body['detalles'] as Map).values.join(' • ');
        throw ApiException(detalles, response.statusCode);
      }
      final msg = body['detalle'] ?? body['mensaje'] ?? body['message'] ?? 'Error del servidor';
      throw ApiException(msg.toString(), response.statusCode);
    }

    throw ApiException('Error HTTP ${response.statusCode}', response.statusCode);
  }

  Future<AuthResponseModel> login(String identificador, String password) async {
    final base = await ApiConfig.getBaseUrl();
    final resp = await http
        .post(
          Uri.parse('$base/auth/login'),
          headers: await _headers(),
          body: jsonEncode({'identificador': identificador, 'password': password}),
        )
        .timeout(const Duration(seconds: 15));
    return AuthResponseModel.fromJson(_procesarRespuesta(resp) as Map<String, dynamic>);
  }

  Future<AuthResponseModel> verify2Fa(String challengeToken, String totpCode) async {
    final base = await ApiConfig.getBaseUrl();
    final resp = await http
        .post(
          Uri.parse('$base/auth/verify-2fa'),
          headers: await _headers(),
          body: jsonEncode({'challengeToken': challengeToken, 'totpCode': totpCode}),
        )
        .timeout(const Duration(seconds: 15));
    return AuthResponseModel.fromJson(_procesarRespuesta(resp) as Map<String, dynamic>);
  }

  Future<AuthResponseModel> refreshToken(String refreshToken) async {
    final base = await ApiConfig.getBaseUrl();
    final resp = await http
        .post(
          Uri.parse('$base/auth/refresh'),
          headers: await _headers(),
          body: jsonEncode({'refreshToken': refreshToken}),
        )
        .timeout(const Duration(seconds: 15));
    return AuthResponseModel.fromJson(_procesarRespuesta(resp) as Map<String, dynamic>);
  }

  Future<String> confirmPago2Fa(String token, String totpCode) async {
    final base = await ApiConfig.getBaseUrl();
    final resp = await http
        .post(
          Uri.parse('$base/auth/confirm-2fa'),
          headers: await _headers(token: token),
          body: jsonEncode({'totpCode': totpCode}),
        )
        .timeout(const Duration(seconds: 15));
    final map = _procesarRespuesta(resp) as Map<String, dynamic>;
    return map['confirmationToken']?.toString() ?? '';
  }

  Future<AuthResponseModel> register(Map<String, dynamic> payload) async {
    final base = await ApiConfig.getBaseUrl();
    final resp = await http
        .post(
          Uri.parse('$base/auth/register'),
          headers: await _headers(),
          body: jsonEncode(payload),
        )
        .timeout(const Duration(seconds: 15));
    return AuthResponseModel.fromJson(_procesarRespuesta(resp) as Map<String, dynamic>);
  }

  Future<UserProfile> obtenerPerfil(String token) async {
    final base = await ApiConfig.getBaseUrl();
    final resp = await http
        .get(Uri.parse('$base/auth/me'), headers: await _headers(token: token))
        .timeout(const Duration(seconds: 15));
    return UserProfile.fromJson(_procesarRespuesta(resp) as Map<String, dynamic>);
  }

  Future<void> logout(String token) async {
    final base = await ApiConfig.getBaseUrl();
    await http
        .post(Uri.parse('$base/auth/logout'), headers: await _headers(token: token))
        .timeout(const Duration(seconds: 10));
  }

  Future<List<ProductoModel>> obtenerProductos(String token) async {
    final base = await ApiConfig.getBaseUrl();
    final resp = await http
        .get(Uri.parse('$base/productos'), headers: await _headers(token: token))
        .timeout(const Duration(seconds: 15));
    final data = _procesarRespuesta(resp) as Map<String, dynamic>;
    final list = (data['productos'] as List?) ?? [];
    return list.map((e) => ProductoModel.fromJson(e as Map<String, dynamic>)).toList();
  }

  Future<ValidarReferenciaModel> validarReferencia({
    required String token,
    required String idServicio,
    required String idProducto,
    required String referencia,
  }) async {
    final base = await ApiConfig.getBaseUrl();
    final resp = await http
        .post(
          Uri.parse('$base/transacciones/validar-referencia'),
          headers: await _headers(token: token),
          body: jsonEncode({
            'idServicio': idServicio,
            'idProducto': idProducto,
            'referencia': referencia,
          }),
        )
        .timeout(const Duration(seconds: 15));
    return ValidarReferenciaModel.fromJson(_procesarRespuesta(resp) as Map<String, dynamic>);
  }

  Future<TransaccionModel> pagarServicio({
    required String token,
    required String confirmationToken,
    required Map<String, dynamic> payload,
  }) async {
    final base = await ApiConfig.getBaseUrl();
    final resp = await http
        .post(
          Uri.parse('$base/transacciones/pagar'),
          headers: await _headers(token: token, confirmationToken: confirmationToken),
          body: jsonEncode(payload),
        )
        .timeout(const Duration(seconds: 20));
    return TransaccionModel.fromJson(_procesarRespuesta(resp) as Map<String, dynamic>);
  }

  Future<List<TransaccionModel>> obtenerHistorial(String token, {String? desde, String? hasta}) async {
    final base = await ApiConfig.getBaseUrl();
    final params = <String, String>{};
    if (desde != null && desde.isNotEmpty) params['desde'] = desde;
    if (hasta != null && hasta.isNotEmpty) params['hasta'] = hasta;
    final uri = Uri.parse('$base/transacciones/mis-transacciones').replace(queryParameters: params.isEmpty ? null : params);
    final resp = await http.get(uri, headers: await _headers(token: token)).timeout(const Duration(seconds: 15));
    final list = _procesarRespuesta(resp) as List;
    return list.map((e) => TransaccionModel.fromJson(e as Map<String, dynamic>)).toList();
  }

  Future<TransaccionModel> obtenerDetalleFolio(String token, String folio) async {
    final base = await ApiConfig.getBaseUrl();
    final resp = await http
        .get(Uri.parse('$base/transacciones/mis-transacciones/$folio'), headers: await _headers(token: token))
        .timeout(const Duration(seconds: 15));
    return TransaccionModel.fromJson(_procesarRespuesta(resp) as Map<String, dynamic>);
  }
}
