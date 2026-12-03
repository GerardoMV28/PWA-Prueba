import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../core/validators.dart';
import '../models/models.dart';
import '../providers/auth_provider.dart';
import '../widgets/service_logo.dart';

class CatalogScreen extends StatefulWidget {
  final void Function(ProductoModel) onSelectProduct;

  const CatalogScreen({super.key, required this.onSelectProduct});

  @override
  State<CatalogScreen> createState() => _CatalogScreenState();
}

class _CatalogScreenState extends State<CatalogScreen> {
  List<ProductoModel> _productos = [];
  bool _loading = true;
  String? _error;
  String _busqueda = '';
  String _categoria = 'TODAS';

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
      final list = await auth.apiService.obtenerProductos(auth.token ?? '');
      if (mounted) setState(() => _productos = list);
    } catch (e) {
      if (mounted) setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final categorias = ['TODAS', ..._productos.map((p) => p.categoria).toSet()];
    final filtrados = _productos.where((p) {
      final matchCat = _categoria == 'TODAS' || p.categoria == _categoria;
      final q = _busqueda.toLowerCase();
      final matchQ = q.isEmpty ||
          p.nombre.toLowerCase().contains(q) ||
          p.categoria.toLowerCase().contains(q) ||
          (p.descripcion ?? '').toLowerCase().contains(q);
      return matchCat && matchQ;
    }).toList();

    return Scaffold(
      appBar: AppBar(
        title: const Text('Catálogo GestoPago'),
        actions: [
          IconButton(icon: const Icon(Icons.refresh), onPressed: _loading ? null : _cargar),
        ],
      ),
      body: RefreshIndicator(
        onRefresh: _cargar,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            TextField(
              maxLength: 60,
              decoration: const InputDecoration(
                hintText: 'Buscar servicio, proveedor o categoría...',
                prefixIcon: Icon(Icons.search),
                border: OutlineInputBorder(),
                counterText: '',
              ),
              onChanged: (v) {
                if (Validators.validarBusqueda(v) == null) {
                  setState(() => _busqueda = v);
                }
              },
            ),
            const SizedBox(height: 12),
            SizedBox(
              height: 40,
              child: ListView.separated(
                scrollDirection: Axis.horizontal,
                itemCount: categorias.length,
                separatorBuilder: (_, __) => const SizedBox(width: 8),
                itemBuilder: (_, idx) {
                  final cat = categorias[idx];
                  return ChoiceChip(
                    label: Text(cat),
                    selected: _categoria == cat,
                    onSelected: (_) => setState(() => _categoria = cat),
                  );
                },
              ),
            ),
            const SizedBox(height: 16),
            if (_error != null)
              Card(
                color: const Color(0xFFFDECEC),
                child: Padding(
                  padding: const EdgeInsets.all(14),
                  child: Text(_error!, style: const TextStyle(color: Color(0xFFB42318))),
                ),
              )
            else if (_loading)
              const Padding(
                padding: EdgeInsets.all(40),
                child: Center(child: CircularProgressIndicator()),
              )
            else if (filtrados.isEmpty)
              const Padding(
                padding: EdgeInsets.all(40),
                child: Center(child: Text('No hay productos disponibles para mostrar.')),
              )
            else
              ...filtrados.map(
                (prod) => Card(
                  margin: const EdgeInsets.only(bottom: 12),
                  child: ListTile(
                    contentPadding: const EdgeInsets.all(12),
                    leading: ServiceLogo(logoUrl: prod.logoUrl, nombre: prod.nombre),
                    title: Text(prod.nombre, style: const TextStyle(fontWeight: FontWeight.bold)),
                    subtitle: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text('${prod.categoria} • ID: ${prod.id}', style: const TextStyle(fontSize: 12)),
                        if (prod.descripcion != null && prod.descripcion!.isNotEmpty)
                          Text(prod.descripcion!, maxLines: 2, overflow: TextOverflow.ellipsis),
                        const SizedBox(height: 4),
                        Text(
                          prod.precio != null && prod.precio! > 0
                              ? Validators.formatearMoneda(prod.precio)
                              : 'Monto libre',
                          style: const TextStyle(fontWeight: FontWeight.bold, color: Color(0xFF0F4C81)),
                        ),
                      ],
                    ),
                    trailing: FilledButton(
                      onPressed: () => widget.onSelectProduct(prod),
                      child: const Text('Pagar'),
                    ),
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }
}
