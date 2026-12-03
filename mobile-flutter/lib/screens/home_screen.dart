import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../models/models.dart';
import '../providers/auth_provider.dart';
import 'catalog_screen.dart';
import 'history_screen.dart';
import 'payment_screen.dart';
import 'profile_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  int _index = 0;
  ProductoModel? _productoSeleccionado;

  void _abrirPago(ProductoModel producto) {
    setState(() {
      _productoSeleccionado = producto;
      _index = 1;
    });
  }

  void _irAHistorial() {
    setState(() => _index = 2);
  }

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();
    final pages = [
      CatalogScreen(onSelectProduct: _abrirPago),
      PaymentScreen(
        key: ValueKey(_productoSeleccionado?.id ?? 'manual'),
        productoInicial: _productoSeleccionado,
        onPaymentCompleted: _irAHistorial,
      ),
      const HistoryScreen(),
      const ProfileScreen(),
    ];

    return Listener(
      onPointerDown: (_) => auth.registrarActividad(),
      child: Scaffold(
        body: Column(
          children: [
            if (auth.showInactivityWarning)
              Material(
                color: const Color(0xFFFFF6E5),
                child: SafeArea(
                  bottom: false,
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                    child: Row(
                      children: [
                        const Icon(Icons.timer, color: Color(0xFFB56500)),
                        const SizedBox(width: 8),
                        Expanded(
                          child: Text(
                            'Tu sesión expirará por inactividad en ${auth.secondsLeft}s.',
                            style: const TextStyle(color: Color(0xFFB56500), fontWeight: FontWeight.w600, fontSize: 12),
                          ),
                        ),
                        TextButton(
                          onPressed: () => auth.extenderSesion(),
                          child: const Text('Continuar'),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            Expanded(child: pages[_index]),
          ],
        ),
        bottomNavigationBar: NavigationBar(
          selectedIndex: _index,
          onDestinationSelected: (i) {
            auth.registrarActividad();
            setState(() => _index = i);
          },
          destinations: const [
            NavigationDestination(icon: Icon(Icons.grid_view_outlined), selectedIcon: Icon(Icons.grid_view), label: 'Catálogo'),
            NavigationDestination(icon: Icon(Icons.payment_outlined), selectedIcon: Icon(Icons.payment), label: 'Pagar'),
            NavigationDestination(icon: Icon(Icons.history_outlined), selectedIcon: Icon(Icons.history), label: 'Historial'),
            NavigationDestination(icon: Icon(Icons.person_outline), selectedIcon: Icon(Icons.person), label: 'Mi Cuenta'),
          ],
        ),
      ),
    );
  }
}
