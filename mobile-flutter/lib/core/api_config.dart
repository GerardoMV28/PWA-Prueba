import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

class ApiConfig {
  static const String _urlKey = 'gestopago_api_url';
  static const String _envUrl = String.fromEnvironment('API_URL', defaultValue: '');

  static String get defaultUrl {
    if (_envUrl.isNotEmpty) {
      return _envUrl.replaceAll(RegExp(r'/$'), '');
    }
    if (kIsWeb) {
      return 'http://localhost:8081';
    }
    if (defaultTargetPlatform == TargetPlatform.android) {
      return 'http://10.0.2.2:8081';
    }
    return 'http://localhost:8081';
  }

  static Future<String> getBaseUrl() async {
    final prefs = await SharedPreferences.getInstance();
    final saved = prefs.getString(_urlKey);
    if (saved != null && saved.trim().isNotEmpty) {
      return saved.trim().replaceAll(RegExp(r'/$'), '');
    }
    return defaultUrl;
  }

  static Future<void> setBaseUrl(String url) async {
    final prefs = await SharedPreferences.getInstance();
    final cleaned = url.trim().replaceAll(RegExp(r'/$'), '');
    if (cleaned.isEmpty) {
      await prefs.remove(_urlKey);
    } else {
      await prefs.setString(_urlKey, cleaned);
    }
  }
}
