import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../core/api_config.dart';
import '../core/validators.dart';
import '../providers/auth_provider.dart';

class ProfileScreen extends StatefulWidget {
  const ProfileScreen({super.key});

  @override
  State<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends State<ProfileScreen> {
  final _urlCtrl = TextEditingController();

  @override
  void initState() {
    super.initState();
    ApiConfig.getBaseUrl().then((v) {
      if (mounted) _urlCtrl.text = v;
    });
  }

  @override
  void dispose() {
    _urlCtrl.dispose();
    super.dispose();
  }

  Widget _dato(String label, String? val) => Padding(
        padding: const EdgeInsets.symmetric(vertical: 6),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Text(label, style: const TextStyle(color: Color(0xFF5F7188))),
            Flexible(child: Text(val ?? '—', textAlign: TextAlign.right, style: const TextStyle(fontWeight: FontWeight.bold))),
          ],
        ),
      );

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();
    final user = auth.user;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Mi Cuenta'),
        actions: [
          IconButton(icon: const Icon(Icons.refresh), onPressed: () => auth.refrescarPerfil()),
          IconButton(icon: const Icon(Icons.logout), onPressed: () => auth.logout(), tooltip: 'Cerrar sesión'),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Text('Datos del Titular y Cuenta', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
                  const Divider(),
                  _dato('Nombre', user?.nombreCompleto),
                  _dato('Usuario', user?.username),
                  _dato('Correo', user?.correoElectronico),
                  _dato('CURP', user?.curp),
                  _dato('RFC', user?.rfc),
                  _dato('Teléfono', user?.telefonoMovil),
                  _dato('Número de Cuenta', user?.numeroCuenta),
                  _dato('Estatus', user?.estatusCuenta),
                  _dato('Saldo Disponible', Validators.formatearMoneda(user?.saldoDisponible)),
                ],
              ),
            ),
          ),
          const SizedBox(height: 14),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Text('Servidor Backend (Render / Local)', style: TextStyle(fontWeight: FontWeight.bold)),
                  const SizedBox(height: 10),
                  TextField(
                    controller: _urlCtrl,
                    decoration: const InputDecoration(
                      labelText: 'URL Base de la API',
                      hintText: 'https://tu-backend.onrender.com',
                      border: OutlineInputBorder(),
                    ),
                  ),
                  const SizedBox(height: 10),
                  FilledButton(
                    onPressed: () async {
                      await ApiConfig.setBaseUrl(_urlCtrl.text);
                      if (context.mounted) {
                        ScaffoldMessenger.of(context).showSnackBar(
                          const SnackBar(content: Text('URL del servidor actualizada.')),
                        );
                      }
                    },
                    child: const Text('Guardar URL'),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 14),
          OutlinedButton.icon(
            onPressed: () => auth.logout(),
            icon: const Icon(Icons.logout, color: Color(0xFFB42318)),
            label: const Text('Cerrar Sesión', style: TextStyle(color: Color(0xFFB42318))),
          ),
        ],
      ),
    );
  }
}
