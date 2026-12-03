import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../core/validators.dart';
import '../models/models.dart';
import '../providers/auth_provider.dart';
import '../widgets/service_logo.dart';

class HistoryScreen extends StatefulWidget {
  const HistoryScreen({super.key});

  @override
  State<HistoryScreen> createState() => _HistoryScreenState();
}

class _HistoryScreenState extends State<HistoryScreen> {
  List<TransaccionModel> _items = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _cargar();
  }

  Future<void> _cargar() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final auth = context.read<AuthProvider>();
      final list = await auth.apiService.obtenerHistorial(auth.token ?? '');
      if (mounted) setState(() => _items = list);
    } catch (e) {
      if (mounted) setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _mostrarDetalle(TransaccionModel tx) async {
    TransaccionModel detail = tx;
    try {
      final auth = context.read<AuthProvider>();
      detail = await auth.apiService.obtenerDetalleFolio(auth.token ?? '', tx.folio);
    } catch (_) {}

    if (!mounted) return;
    await showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(20))),
      builder: (_) => Padding(
        padding: const EdgeInsets.all(20),
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Row(
                children: [
                  ServiceLogo(logoUrl: detail.logoProveedor, nombre: detail.nombreProducto ?? detail.idServicio),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(detail.nombreProducto ?? detail.idProducto, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
                        const SizedBox(height: 4),
                        StatusBadge(estatus: detail.estatus),
                      ],
                    ),
                  ),
                ],
              ),
              const Divider(height: 24),
              _fila('Folio', detail.folio),
              _fila('Servicio', detail.idServicio),
              _fila('Referencia', detail.referencia),
              _fila('Importe', Validators.formatearMoneda(detail.monto)),
              _fila('Fecha', detail.fechaHora ?? '—'),
              _fila('Cuenta', detail.numeroCuenta),
              _fila('Saldo Anterior', Validators.formatearMoneda(detail.saldoAnterior)),
              _fila('Saldo Posterior', Validators.formatearMoneda(detail.saldoPosterior)),
              if (detail.folioProveedor != null) _fila('Folio Proveedor', detail.folioProveedor!),
              if (detail.autorizacionProveedor != null) _fila('Autorización', detail.autorizacionProveedor!),
              if (detail.mensaje != null) _fila('Mensaje', detail.mensaje!),
              if (detail.motivoFalla != null) _fila('Observación', detail.motivoFalla!),
              const SizedBox(height: 12),
              FilledButton(onPressed: () => Navigator.pop(context), child: const Text('Cerrar')),
            ],
          ),
        ),
      ),
    );
  }

  Widget _fila(String k, String v) => Padding(
        padding: const EdgeInsets.symmetric(vertical: 5),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Text(k, style: const TextStyle(color: Color(0xFF5F7188))),
            Flexible(child: Text(v, textAlign: TextAlign.right, style: const TextStyle(fontWeight: FontWeight.w600))),
          ],
        ),
      );

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Historial de Pagos'),
        actions: [IconButton(icon: const Icon(Icons.refresh), onPressed: _loading ? null : _cargar)],
      ),
      body: RefreshIndicator(
        onRefresh: _cargar,
        child: _loading
            ? const Center(child: CircularProgressIndicator())
            : _error != null
                ? Center(child: Padding(padding: const EdgeInsets.all(20), child: Text(_error!, style: const TextStyle(color: Color(0xFFB42318)))))
                : _items.isEmpty
                    ? const Center(child: Text('Aún no tienes transacciones registradas.'))
                    : ListView.builder(
                        padding: const EdgeInsets.all(14),
                        itemCount: _items.length,
                        itemBuilder: (_, idx) {
                          final tx = _items[idx];
                          return Card(
                            margin: const EdgeInsets.only(bottom: 10),
                            child: ListTile(
                              onTap: () => _mostrarDetalle(tx),
                              leading: ServiceLogo(logoUrl: tx.logoProveedor, nombre: tx.nombreProducto ?? tx.idServicio),
                              title: Text(tx.nombreProducto ?? tx.idProducto, style: const TextStyle(fontWeight: FontWeight.bold)),
                              subtitle: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text('${tx.fechaHora ?? '—'} • Ref: ${tx.referencia}', style: const TextStyle(fontSize: 12)),
                                  const SizedBox(height: 4),
                                  StatusBadge(estatus: tx.estatus),
                                ],
                              ),
                              trailing: Text(
                                Validators.formatearMoneda(tx.monto),
                                style: const TextStyle(fontWeight: FontWeight.bold, color: Color(0xFF0F4C81), fontSize: 15),
                              ),
                            ),
                          );
                        },
                      ),
      ),
    );
  }
}
