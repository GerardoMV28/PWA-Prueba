import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';
import '../models/models.dart';
import '../services/api_service.dart';

class AuthProvider extends ChangeNotifier {
  static const _tokenKey = 'gestopago_jwt';
  static const _refreshKey = 'gestopago_refresh_jwt';
  static const _userKey = 'gestopago_user';
  static const int inactivityLimitSeconds = 300; // 5 minutos
  static const int warningThresholdSeconds = 60;

  final ApiService apiService = ApiService();

  String? _token;
  String? _refreshToken;
  UserProfile? _user;
  bool _loading = true;
  int _secondsLeft = inactivityLimitSeconds;
  DateTime _lastActivity = DateTime.now();
  Timer? _inactivityTimer;

  String? get token => _token;
  UserProfile? get user => _user;
  bool get loading => _loading;
  bool get isAuthenticated => _token != null && _user != null;
  int get secondsLeft => _secondsLeft;
  bool get showInactivityWarning => isAuthenticated && _secondsLeft <= warningThresholdSeconds && _secondsLeft > 0;

  AuthProvider() {
    _cargarSesion();
  }

  @override
  void dispose() {
    _inactivityTimer?.cancel();
    super.dispose();
  }

  void registrarActividad() {
    if (!isAuthenticated) return;
    if (_secondsLeft > warningThresholdSeconds) {
      _lastActivity = DateTime.now();
    }
  }

  void _iniciarMonitorInactividad() {
    _inactivityTimer?.cancel();
    _lastActivity = DateTime.now();
    _secondsLeft = inactivityLimitSeconds;
    _inactivityTimer = Timer.periodic(const Duration(seconds: 1), (_) {
      final elapsed = DateTime.now().difference(_lastActivity).inSeconds;
      _secondsLeft = (inactivityLimitSeconds - elapsed).clamp(0, inactivityLimitSeconds);
      notifyListeners();
      if (_secondsLeft == 0) {
        logout();
      }
    });
  }

  Future<void> _cargarSesion() async {
    final prefs = await SharedPreferences.getInstance();
    _token = prefs.getString(_tokenKey);
    _refreshToken = prefs.getString(_refreshKey);
    final rawUser = prefs.getString(_userKey);
    if (rawUser != null) {
      try {
        _user = UserProfile.fromJson(jsonDecode(rawUser) as Map<String, dynamic>);
      } catch (_) {
        _user = null;
      }
    }
    if (_token != null) {
      await refrescarPerfil();
      if (isAuthenticated) _iniciarMonitorInactividad();
    }
    _loading = false;
    notifyListeners();
  }

  Future<void> _guardarSesion(AuthResponseModel resp) async {
    final prefs = await SharedPreferences.getInstance();
    _token = resp.accessToken;
    _refreshToken = resp.refreshToken ?? _refreshToken;
    _user = resp.usuario;
    if (_token != null) await prefs.setString(_tokenKey, _token!);
    if (_refreshToken != null) await prefs.setString(_refreshKey, _refreshToken!);
    if (_user != null) await prefs.setString(_userKey, jsonEncode(_user!.toJson()));
    _iniciarMonitorInactividad();
    notifyListeners();
  }

  Future<AuthResponseModel> loginStep1(String identificador, String password) {
    return apiService.login(identificador, password);
  }

  Future<AuthResponseModel> registerStep1(Map<String, dynamic> payload) {
    return apiService.register(payload);
  }

  Future<void> verify2Fa(String challengeToken, String totpCode) async {
    final resp = await apiService.verify2Fa(challengeToken, totpCode);
    await _guardarSesion(resp);
  }

  Future<void> extenderSesion() async {
    _lastActivity = DateTime.now();
    _secondsLeft = inactivityLimitSeconds;
    if (_refreshToken != null) {
      try {
        final resp = await apiService.refreshToken(_refreshToken!);
        await _guardarSesion(resp);
        return;
      } catch (_) {
        await _limpiarLocal();
        return;
      }
    }
    notifyListeners();
  }

  Future<void> refrescarPerfil() async {
    if (_token == null) return;
    try {
      final perfil = await apiService.obtenerPerfil(_token!);
      _user = perfil;
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(_userKey, jsonEncode(perfil.toJson()));
      notifyListeners();
    } catch (_) {
      if (_refreshToken != null) {
        try {
          final rotated = await apiService.refreshToken(_refreshToken!);
          await _guardarSesion(rotated);
          return;
        } catch (_) {}
      }
      await _limpiarLocal();
    }
  }

  Future<void> logout() async {
    _inactivityTimer?.cancel();
    if (_token != null) {
      try {
        await apiService.logout(_token!);
      } catch (_) {}
    }
    await _limpiarLocal();
  }

  Future<void> _limpiarLocal() async {
    _inactivityTimer?.cancel();
    final prefs = await SharedPreferences.getInstance();
    await prefs.remove(_tokenKey);
    await prefs.remove(_refreshKey);
    await prefs.remove(_userKey);
    _token = null;
    _refreshToken = null;
    _user = null;
    notifyListeners();
  }
}
