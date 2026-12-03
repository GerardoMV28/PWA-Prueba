import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';
import '../core/api_config.dart';
import '../core/validators.dart';
import '../providers/auth_provider.dart';
import 'register_screen.dart';

class LoginScreen extends StatefulWidget {
  const LoginScreen({super.key});

  @override
  State<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends State<LoginScreen> {
  final _formKey = GlobalKey<FormState>();
  final _identificadorCtrl = TextEditingController();
  final _passwordCtrl = TextEditingController();
  final _totpCtrl = TextEditingController();

  int _step = 1;
  String? _challengeToken;
  String? _totpSecret;
  String? _info;
  bool _submitting = false;
  bool _obscure = true;
  String? _error;

  @override
  void dispose() {
    _identificadorCtrl.dispose();
    _passwordCtrl.dispose();
    _totpCtrl.dispose();
    super.dispose();
  }

  Future<void> _submitStep1() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _submitting = true;
      _error = null;
      _info = null;
    });
    try {
      final resp = await context.read<AuthProvider>().loginStep1(
            _identificadorCtrl.text.trim(),
            _passwordCtrl.text,
          );
      setState(() {
        _challengeToken = resp.challengeToken;
        _totpSecret = resp.totpSecret;
        _info = resp.mensaje;
        _step = 2;
      });
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  Future<void> _verify2Fa() async {
    final err = Validators.validarOtp6(_totpCtrl.text);
    if (err != null) {
      setState(() => _error = err);
      return;
    }
    setState(() {
      _submitting = true;
      _error = null;
    });
    try {
      await context.read<AuthProvider>().verify2Fa(_challengeToken ?? '', _totpCtrl.text.trim());
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  Future<void> _mostrarConfigServidor() async {
    final current = await ApiConfig.getBaseUrl();
    final ctrl = TextEditingController(text: current);
    if (!mounted) return;
    await showDialog<void>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('URL del Backend (Render / Local)'),
        content: TextField(
          controller: ctrl,
          decoration: const InputDecoration(
            labelText: 'URL Base',
            hintText: 'https://tu-backend.onrender.com',
            border: OutlineInputBorder(),
          ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text('Cancelar')),
          FilledButton(
            onPressed: () async {
              await ApiConfig.setBaseUrl(ctrl.text);
              if (ctx.mounted) Navigator.pop(ctx);
            },
            child: const Text('Guardar'),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: Container(
        decoration: const BoxDecoration(
          gradient: LinearGradient(
            colors: [Color(0xFF0A345A), Color(0xFF0F4C81), Color(0xFF1971B8)],
            begin: Alignment.topLeft,
            end: Alignment.bottomRight,
          ),
        ),
        child: SafeArea(
          child: Center(
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(20),
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 440),
                child: Card(
                  elevation: 8,
                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
                  child: Padding(
                    padding: const EdgeInsets.all(24),
                    child: Form(
                      key: _formKey,
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          const CircleAvatar(
                            radius: 30,
                            backgroundColor: Color(0xFFE6F0FA),
                            child: Icon(Icons.account_balance_wallet, size: 32, color: Color(0xFF0F4C81)),
                          ),
                          const SizedBox(height: 12),
                          const Text(
                            'GestoPago',
                            style: TextStyle(fontSize: 24, fontWeight: FontWeight.bold, color: Color(0xFF0A345A)),
                          ),
                          const Text(
                            'Acceso con Google Authenticator (2FA) • Sesión 5 min',
                            textAlign: TextAlign.center,
                            style: TextStyle(color: Color(0xFF5F7188)),
                          ),
                          const SizedBox(height: 18),
                          if (_error != null) ...[
                            Container(
                              width: double.infinity,
                              padding: const EdgeInsets.all(12),
                              decoration: BoxDecoration(color: const Color(0xFFFDECEC), borderRadius: BorderRadius.circular(10)),
                              child: Text(_error!, style: const TextStyle(color: Color(0xFFB42318))),
                            ),
                            const SizedBox(height: 12),
                          ],
                          if (_info != null && _error == null) ...[
                            Container(
                              width: double.infinity,
                              padding: const EdgeInsets.all(12),
                              decoration: BoxDecoration(color: const Color(0xFFE7F8F0), borderRadius: BorderRadius.circular(10)),
                              child: Text(_info!, style: const TextStyle(color: Color(0xFF0F7A4B))),
                            ),
                            const SizedBox(height: 12),
                          ],
                          if (_step == 1) ...[
                            TextFormField(
                              controller: _identificadorCtrl,
                              maxLength: 100,
                              decoration: const InputDecoration(
                                labelText: 'Correo electrónico o usuario',
                                hintText: 'correo@ejemplo.com',
                                prefixIcon: Icon(Icons.person_outline),
                                border: OutlineInputBorder(),
                                counterText: '',
                              ),
                              validator: (v) {
                                final t = (v ?? '').trim();
                                if (t.length < 3 || t.length > 100) return 'Ingresa correo o usuario válido.';
                                if (t.contains('@')) return Validators.validarEmail(t);
                                return null;
                              },
                            ),
                            const SizedBox(height: 14),
                            TextFormField(
                              controller: _passwordCtrl,
                              obscureText: _obscure,
                              maxLength: 100,
                              decoration: InputDecoration(
                                labelText: 'Contraseña (12 a 100 caracteres)',
                                prefixIcon: const Icon(Icons.lock_outline),
                                suffixIcon: IconButton(
                                  icon: Icon(_obscure ? Icons.visibility : Icons.visibility_off),
                                  onPressed: () => setState(() => _obscure = !_obscure),
                                ),
                                border: const OutlineInputBorder(),
                                counterText: '',
                              ),
                              validator: (v) => (v == null || v.length < 12 || v.length > 100)
                                  ? 'La contraseña debe tener entre 12 y 100 caracteres'
                                  : null,
                            ),
                            const SizedBox(height: 18),
                            SizedBox(
                              width: double.infinity,
                              height: 48,
                              child: FilledButton.icon(
                                onPressed: _submitting ? null : _submitStep1,
                                icon: const Icon(Icons.login),
                                label: Text(_submitting ? 'Validando...' : 'Continuar a Google Authenticator'),
                              ),
                            ),
                          ] else ...[
                            if (_totpSecret != null && _totpSecret!.isNotEmpty) ...[
                              Container(
                                width: double.infinity,
                                padding: const EdgeInsets.all(12),
                                margin: const EdgeInsets.only(bottom: 12),
                                decoration: BoxDecoration(
                                  color: const Color(0xFFF4F7FB),
                                  borderRadius: BorderRadius.circular(10),
                                  border: Border.all(color: const Color(0xFFDDE5EF)),
                                ),
                                child: Column(
                                  children: [
                                    const Text('Clave manual para Google Authenticator:', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 12)),
                                    const SizedBox(height: 6),
                                    SelectableText(_totpSecret!, style: const TextStyle(fontWeight: FontWeight.bold, letterSpacing: 1.5)),
                                    TextButton.icon(
                                      onPressed: () {
                                        Clipboard.setData(ClipboardData(text: _totpSecret!));
                                        ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Clave copiada')));
                                      },
                                      icon: const Icon(Icons.copy, size: 16),
                                      label: const Text('Copiar clave'),
                                    ),
                                  ],
                                ),
                              ),
                            ],
                            TextFormField(
                              controller: _totpCtrl,
                              keyboardType: TextInputType.number,
                              maxLength: 6,
                              textAlign: TextAlign.center,
                              style: const TextStyle(fontSize: 22, letterSpacing: 6, fontWeight: FontWeight.bold),
                              decoration: const InputDecoration(
                                labelText: 'Código Google Authenticator (6 dígitos)',
                                hintText: '000000',
                                border: OutlineInputBorder(),
                                counterText: '',
                              ),
                            ),
                            const SizedBox(height: 14),
                            Row(
                              children: [
                                OutlinedButton(
                                  onPressed: _submitting ? null : () => setState(() { _step = 1; _error = null; _totpCtrl.clear(); }),
                                  child: const Text('Regresar'),
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                  child: FilledButton.icon(
                                    onPressed: _submitting ? null : _verify2Fa,
                                    icon: const Icon(Icons.verified_user),
                                    label: Text(_submitting ? 'Verificando...' : 'Verificar e Ingresar'),
                                  ),
                                ),
                              ],
                            ),
                          ],
                          const SizedBox(height: 12),
                          TextButton(
                            onPressed: () => Navigator.push(
                              context,
                              MaterialPageRoute(builder: (_) => const RegisterScreen()),
                            ),
                            child: const Text('¿No tienes cuenta? Regístrate aquí'),
                          ),
                          OutlinedButton.icon(
                            onPressed: _mostrarConfigServidor,
                            icon: const Icon(Icons.settings, size: 18),
                            label: const Text('Configurar URL de Render / Local'),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
