import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../core/validators.dart';
import '../models/models.dart';
import '../providers/auth_provider.dart';
import '../widgets/service_logo.dart';

class PaymentScreen extends StatefulWidget {
  final ProductoModel? productoInicial;
  final VoidCallback onPaymentCompleted;

  const PaymentScreen({
    super.key,
    this.productoInicial,
    required this.onPaymentCompleted,
  });

  @override
  State<PaymentScreen> createState() => _PaymentScreenState();
}

class _PaymentScreenState extends State<PaymentScreen> {
  int _step = 1;
  late final TextEditingController _servicioCtrl;
  late final TextEditingController _productoCtrl;
  final _referenciaCtrl = TextEditingController();
  late final TextEditingController _montoCtrl;
  final _totpCtrl = TextEditingController();

  String _nombreProducto = '';
  String? _logoProveedor;
  bool _validando = false;
  ValidarReferenciaModel? _validacion;
  bool _confirmado = false;
  bool _pagando = false;
  String? _error;
  TransaccionModel? _resultado;

  @override
  void initState() {
    super.initState();
    final p = widget.productoInicial;
    _servicioCtrl = TextEditingController(text: p?.idServicio ?? '');
    _productoCtrl = TextEditingController(text: p?.id ?? '');
    _montoCtrl = TextEditingController(text: (p?.precio != null && p!.precio! > 0) ? p.precio!.toStringAsFixed(2) : '');
    _nombreProducto = p?.nombre ?? '';
    _logoProveedor = p?.logoUrl;
  }

  @override
  void dispose() {
    _servicioCtrl.dispose();
    _productoCtrl.dispose();
    _referenciaCtrl.dispose();
    _montoCtrl.dispose();
    _totpCtrl.dispose();
    super.dispose();
  }

  Future<void> _validarReferencia() async {
    setState(() {
      _error = null;
      _validacion = null;
    });

    if (_servicioCtrl.text.trim().isEmpty || _productoCtrl.text.trim().isEmpty) {
      setState(() => _error = 'Selecciona un producto del catálogo o captura ID de servicio y producto.');
      return;
    }

    final errLocal = Validators.validarReferencia(_referenciaCtrl.text, widget.productoInicial?.tipoReferencia);
    if (errLocal != null) {
      setState(() => _error = errLocal);
      return;
    }

    setState(() => _validando = true);
    try {
      final auth = context.read<AuthProvider>();
      final resp = await auth.apiService.validarReferencia(
        token: auth.token ?? '',
        idServicio: _servicioCtrl.text.trim(),
        idProducto: _productoCtrl.text.trim(),
        referencia: _referenciaCtrl.text.trim(),
      );
      setState(() {
        _validacion = resp;
        if (resp.nombreProducto != null) _nombreProducto = resp.nombreProducto!;
        if (resp.logoProveedor != null) _logoProveedor = resp.logoProveedor;
        if (resp.montoFijo && resp.montoSugerido != null) {
          _montoCtrl.text = resp.montoSugerido!.toStringAsFixed(2);
        }
        if (!resp.valida) {
          _error = resp.mensaje;
        }
      });
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _validando = false);
    }
  }

  void _continuarAConfirmacion() {
    setState(() => _error = null);
    if (_validacion?.valida != true) {
      setState(() => _error = 'Debes validar la referencia correctamente antes de continuar.');
      return;
    }
    final errMonto = Validators.validarMontoDecimal(_montoCtrl.text, 'El monto');
    if (errMonto != null) {
      setState(() => _error = errMonto);
      return;
    }
    final monto = double.parse(_montoCtrl.text.trim());
    final user = context.read<AuthProvider>().user;
    if (user != null && monto > user.saldoDisponible) {
      setState(() => _error = 'Saldo insuficiente (${Validators.formatearMoneda(user.saldoDisponible)}).');
      return;
    }
    if (user?.montoOperacionMax != null && monto > user!.montoOperacionMax!) {
      setState(() => _error = 'El monto supera tu límite de operación (${Validators.formatearMoneda(user.montoOperacionMax)}).');
      return;
    }
    setState(() => _step = 2);
  }

  Future<void> _ejecutarPago() async {
    if (!_confirmado) {
      setState(() => _error = 'Confirma explícitamente la operación antes de pagar.');
      return;
    }
    final errOtp = Validators.validarOtp6(_totpCtrl.text);
    if (errOtp != null) {
      setState(() => _error = errOtp);
      return;
    }
    setState(() {
      _pagando = true;
      _error = null;
    });
    try {
      final auth = context.read<AuthProvider>();
      final user = auth.user!;
      final confToken = await auth.apiService.confirmPago2Fa(auth.token ?? '', _totpCtrl.text.trim());
      final idempKey = 'MOB-${user.clienteId}-${DateTime.now().millisecondsSinceEpoch}';
      final resp = await auth.apiService.pagarServicio(
        token: auth.token ?? '',
        confirmationToken: confToken,
        payload: {
          'numeroCuenta': user.numeroCuenta,
          'clienteId': user.clienteId,
          'idServicio': _servicioCtrl.text.trim(),
          'idProducto': _productoCtrl.text.trim(),
          'monto': double.parse(_montoCtrl.text.trim()),
          'referencia': _referenciaCtrl.text.trim(),
          'idempotencyKey': idempKey,
          'logoProveedor': _logoProveedor,
        },
      );
      await auth.refrescarPerfil();
      if (mounted) {
        setState(() {
          _resultado = resp;
          _totpCtrl.clear();
          _step = 3;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _pagando = false);
    }
  }

  Widget _row(String label, String value) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 6),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(label, style: const TextStyle(color: Color(0xFF5F7188))),
          Flexible(child: Text(value, textAlign: TextAlign.right, style: const TextStyle(fontWeight: FontWeight.bold))),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final user = context.watch<AuthProvider>().user;

    return Scaffold(
      appBar: AppBar(title: const Text('Pago de Servicios')),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Row(
              children: [
                Expanded(child: Chip(label: const Text('1. Referencia'), backgroundColor: _step == 1 ? const Color(0xFF0F4C81) : const Color(0xFFE7F8F0), labelStyle: TextStyle(color: _step == 1 ? Colors.white : const Color(0xFF0F7A4B)))),
                const SizedBox(width: 6),
                Expanded(child: Chip(label: const Text('2. 2FA'), backgroundColor: _step == 2 ? const Color(0xFF0F4C81) : (_step > 2 ? const Color(0xFFE7F8F0) : null), labelStyle: TextStyle(color: _step == 2 ? Colors.white : null))),
                const SizedBox(width: 6),
                Expanded(child: Chip(label: const Text('3. Recibo'), backgroundColor: _step == 3 ? const Color(0xFF0F4C81) : null, labelStyle: TextStyle(color: _step == 3 ? Colors.white : null))),
              ],
            ),
            const SizedBox(height: 14),
            if (_error != null)
              Container(
                margin: const EdgeInsets.only(bottom: 12),
                padding: const EdgeInsets.all(12),
                decoration: BoxDecoration(color: const Color(0xFFFDECEC), borderRadius: BorderRadius.circular(10)),
                child: Text(_error!, style: const TextStyle(color: Color(0xFFB42318))),
              ),
            if (_step == 1)
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(16),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      if (widget.productoInicial != null) ...[
                        Row(
                          children: [
                            ServiceLogo(logoUrl: _logoProveedor, nombre: _nombreProducto),
                            const SizedBox(width: 12),
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(_nombreProducto, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
                                  Text('${_servicioCtrl.text} • ${_productoCtrl.text}', style: const TextStyle(color: Color(0xFF5F7188))),
                                ],
                              ),
                            ),
                          ],
                        ),
                        const Divider(height: 24),
                      ] else ...[
                        TextField(controller: _servicioCtrl, decoration: const InputDecoration(labelText: 'ID Servicio *', border: OutlineInputBorder())),
                        const SizedBox(height: 12),
                        TextField(controller: _productoCtrl, decoration: const InputDecoration(labelText: 'ID Producto *', border: OutlineInputBorder())),
                        const SizedBox(height: 12),
                      ],
                      TextField(
                        controller: _referenciaCtrl,
                        onChanged: (_) => setState(() => _validacion = null),
                        decoration: InputDecoration(
                          labelText: 'Referencia de Pago *',
                          helperText: widget.productoInicial?.formatoReferencia ?? 'Si cambia referencia o monto, debes revalidar',
                          border: const OutlineInputBorder(),
                        ),
                      ),
                      const SizedBox(height: 12),
                      TextField(
                        controller: _montoCtrl,
                        enabled: _validacion?.montoFijo != true,
                        onChanged: (_) => setState(() => _validacion = null),
                        keyboardType: const TextInputType.numberWithOptions(decimal: true),
                        decoration: const InputDecoration(labelText: 'Monto (MXN) *', border: OutlineInputBorder()),
                      ),
                      const SizedBox(height: 16),
                      OutlinedButton.icon(
                        onPressed: _validando ? null : _validarReferencia,
                        icon: const Icon(Icons.verified_user_outlined),
                        label: Text(_validando ? 'Validando...' : 'Validar Referencia'),
                      ),
                      const SizedBox(height: 10),
                      FilledButton(
                        onPressed: _validacion?.valida == true ? _continuarAConfirmacion : null,
                        child: const Text('Continuar a Confirmación 2FA'),
                      ),
                      if (_validacion != null) ...[
                        const SizedBox(height: 12),
                        Container(
                          padding: const EdgeInsets.all(12),
                          decoration: BoxDecoration(
                            color: _validacion!.valida ? const Color(0xFFE7F8F0) : const Color(0xFFFDECEC),
                            borderRadius: BorderRadius.circular(10),
                          ),
                          child: Text(
                            _validacion!.mensaje,
                            style: TextStyle(color: _validacion!.valida ? const Color(0xFF0F7A4B) : const Color(0xFFB42318)),
                          ),
                        ),
                      ],
                    ],
                  ),
                ),
              ),
            if (_step == 2)
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(16),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      const Text('Resumen y Confirmación Google Authenticator', style: TextStyle(fontSize: 17, fontWeight: FontWeight.bold)),
                      const Divider(),
                      _row('Servicio / Producto', _nombreProducto.isNotEmpty ? _nombreProducto : _productoCtrl.text),
                      _row('Referencia Validada', _referenciaCtrl.text),
                      _row('Cuenta Origen', user?.numeroCuenta ?? '—'),
                      _row('Saldo Disponible', Validators.formatearMoneda(user?.saldoDisponible)),
                      _row('Importe Total', Validators.formatearMoneda(double.tryParse(_montoCtrl.text))),
                      const SizedBox(height: 12),
                      TextField(
                        controller: _totpCtrl,
                        keyboardType: TextInputType.number,
                        maxLength: 6,
                        textAlign: TextAlign.center,
                        style: const TextStyle(fontSize: 20, letterSpacing: 6, fontWeight: FontWeight.bold),
                        decoration: const InputDecoration(
                          labelText: 'Código Google Authenticator (6 dígitos) *',
                          hintText: '000000',
                          border: OutlineInputBorder(),
                          counterText: '',
                        ),
                      ),
                      CheckboxListTile(
                        contentPadding: EdgeInsets.zero,
                        value: _confirmado,
                        onChanged: (v) => setState(() => _confirmado = v ?? false),
                        title: const Text('Confirmo que los datos son correctos y autorizo el pago.', style: TextStyle(fontSize: 13)),
                      ),
                      Row(
                        children: [
                          Expanded(child: OutlinedButton(onPressed: _pagando ? null : () => setState(() => _step = 1), child: const Text('Regresar'))),
                          const SizedBox(width: 10),
                          Expanded(
                            child: FilledButton(
                              onPressed: (_confirmado && !_pagando) ? _ejecutarPago : null,
                              child: Text(_pagando ? 'Autorizando...' : 'Confirmar Pago'),
                            ),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
              ),
            if (_step == 3 && _resultado != null)
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(18),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      Center(child: StatusBadge(estatus: _resultado!.estatus)),
                      const SizedBox(height: 10),
                      Text(
                        _resultado!.estatus == 'COMPLETADA'
                            ? 'Pago Aplicado Exitosamente'
                            : _resultado!.estatus == 'RECHAZADA'
                                ? 'Pago Rechazado — Saldo Reversado'
                                : 'Operación Por Confirmar / Pendiente',
                        textAlign: TextAlign.center,
                        style: const TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
                      ),
                      const Divider(height: 24),
                      _row('Folio', _resultado!.folio),
                      if (_resultado!.folioProveedor != null) _row('Folio Proveedor', _resultado!.folioProveedor!),
                      if (_resultado!.autorizacionProveedor != null) _row('Autorización', _resultado!.autorizacionProveedor!),
                      _row('Producto', _resultado!.nombreProducto ?? _resultado!.idProducto),
                      _row('Referencia', _resultado!.referencia),
                      _row('Importe', Validators.formatearMoneda(_resultado!.monto)),
                      _row('Saldo Posterior', Validators.formatearMoneda(_resultado!.saldoPosterior)),
                      if (_resultado!.mensaje != null || _resultado!.motivoFalla != null)
                        _row('Detalle', _resultado!.mensaje ?? _resultado!.motivoFalla ?? ''),
                      const SizedBox(height: 16),
                      FilledButton(onPressed: widget.onPaymentCompleted, child: const Text('Ir al Historial')),
                    ],
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }
}
