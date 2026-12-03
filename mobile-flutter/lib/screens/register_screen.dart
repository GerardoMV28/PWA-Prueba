import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:intl/intl.dart';
import 'package:provider/provider.dart';
import '../core/curp_helper.dart';
import '../core/validators.dart';
import '../models/models.dart';
import '../providers/auth_provider.dart';

class RegisterScreen extends StatefulWidget {
  const RegisterScreen({super.key});

  @override
  State<RegisterScreen> createState() => _RegisterScreenState();
}

class _RegisterScreenState extends State<RegisterScreen> {
  final _formKey = GlobalKey<FormState>();

  final _username = TextEditingController();
  final _correo = TextEditingController();
  final _password = TextEditingController();
  final _confirmPassword = TextEditingController();

  final _nombre = TextEditingController();
  final _segundoNombre = TextEditingController();
  final _apPat = TextEditingController();
  final _apMat = TextEditingController();
  final _curp = TextEditingController();
  final _rfc = TextEditingController();
  final _nacionalidad = TextEditingController(text: 'Mexicana');
  final _telMovil = TextEditingController();
  final _telAlt = TextEditingController();
  final _ocupacion = TextEditingController(text: 'Ingeniería en Sistemas / TI');
  final _empresa = TextEditingController();
  final _ingreso = TextEditingController();

  final _calle = TextEditingController();
  final _numExt = TextEditingController();
  final _numInt = TextEditingController();
  final _colonia = TextEditingController();
  final _municipio = TextEditingController();
  final _estado = TextEditingController(text: 'Ciudad de México');
  final _cp = TextEditingController();
  final _pais = TextEditingController(text: 'México');
  final _totpCtrl = TextEditingController();

  String _sexo = 'MASCULINO';
  int _idGenero = 1;
  final String _estadoCivil = 'Soltero(a)';
  String _entidadNacimiento = '09';
  final String _claveEntidad = '09';
  int _idMontoOperacion = 1;
  DateTime? _fechaNacimiento;
  bool _submitting = false;
  String? _error;
  String? _autoMsg;
  AuthResponseModel? _setup2Fa;

  @override
  void dispose() {
    for (final c in [
      _username, _correo, _password, _confirmPassword, _nombre, _segundoNombre,
      _apPat, _apMat, _curp, _rfc, _nacionalidad, _telMovil, _telAlt,
      _ocupacion, _empresa, _ingreso, _calle, _numExt, _numInt, _colonia,
      _municipio, _estado, _cp, _pais, _totpCtrl,
    ]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _elegirFecha() async {
    final now = DateTime.now();
    final max18 = DateTime(now.year - 18, now.month, now.day);
    final picked = await showDatePicker(
      context: context,
      initialDate: _fechaNacimiento ?? DateTime(now.year - 22, now.month, now.day),
      firstDate: DateTime(now.year - 120),
      lastDate: max18,
    );
    if (picked != null) setState(() => _fechaNacimiento = picked);
  }

  void _precalcularCurpYRfc() {
    final calc = CurpHelper.calcularBase(
      nombre: _nombre.text,
      segundoNombre: _segundoNombre.text,
      apellidoPaterno: _apPat.text,
      apellidoMaterno: _apMat.text,
      fechaNacimiento: _fechaNacimiento,
      sexo: _sexo,
      entidadClave: _entidadNacimiento,
    );
    if (calc == null) {
      setState(() => _autoMsg = 'Ingresa nombre, apellido paterno y fecha de nacimiento para precalcular.');
      return;
    }
    setState(() {
      if (calc.curpBase16 != null) {
        _curp.text = _curp.text.length == 18 ? '${calc.curpBase16}${_curp.text.substring(16)}' : calc.curpBase16!;
      }
      _rfc.text = _rfc.text.length >= 12 ? '${calc.rfcBase10}${_rfc.text.substring(10)}' : calc.rfcBase10;
      _autoMsg = 'Se precalculó la base oficial de CURP (16) y RFC (10). Completa tu homoclave final.';
    });
  }

  void _onCurpChanged(String val) {
    final ext = CurpHelper.extraerDeCurp(val);
    if (ext != null) {
      setState(() {
        if (ext.fechaNacimiento != null) _fechaNacimiento = ext.fechaNacimiento;
        _sexo = ext.sexo;
        _idGenero = ext.idGenero;
        if (ext.entidadNacimiento != null) _entidadNacimiento = ext.entidadNacimiento!;
        if (_rfc.text.length < 10) _rfc.text = ext.rfcBase10;
        _autoMsg = 'Se autorrellenaron fecha de nacimiento, género, entidad y base RFC desde la CURP.';
      });
    }
  }

  Future<void> _registrar() async {
    setState(() => _error = null);
    final errEdad = Validators.validarEdad(_fechaNacimiento);
    if (!_formKey.currentState!.validate() || errEdad != null) {
      setState(() => _error = errEdad ?? 'Revisa los campos marcados en rojo.');
      return;
    }

    final payload = {
      'username': _username.text.trim(),
      'password': _password.text,
      'cliente': {
        'nombre': _nombre.text.trim(),
        'segundoNombre': _segundoNombre.text.trim().isEmpty ? null : _segundoNombre.text.trim(),
        'apellidoPaterno': _apPat.text.trim(),
        'apellidoMaterno': _apMat.text.trim().isEmpty ? null : _apMat.text.trim(),
        'fechaNacimiento': DateFormat('yyyy-MM-dd').format(_fechaNacimiento!),
        'entidadNacimiento': _entidadNacimiento,
        'claveEntidad': _claveEntidad,
        'curp': _curp.text.trim().toUpperCase(),
        'rfc': _rfc.text.trim().toUpperCase(),
        'idGenero': _idGenero,
        'sexo': _sexo,
        'idNacionalidad': 1,
        'nacionalidad': _nacionalidad.text.trim(),
        'idEstadoCivil': 1,
        'estadoCivil': _estadoCivil,
        'idProfesion': 1,
        'ocupacion': _ocupacion.text.trim(),
        'idMontoOperacion': _idMontoOperacion,
        'correoElectronico': _correo.text.trim().toLowerCase(),
        'telefonoMovil': _telMovil.text.trim(),
        'telefonoAlternativo': _telAlt.text.trim().isEmpty ? null : _telAlt.text.trim(),
        'empresa': _empresa.text.trim(),
        'ingresoMensual': double.parse(_ingreso.text.trim()),
        'domicilio': {
          'calle': _calle.text.trim(),
          'numeroExterior': _numExt.text.trim(),
          'numeroInterior': _numInt.text.trim().isEmpty ? null : _numInt.text.trim(),
          'colonia': _colonia.text.trim(),
          'municipio': _municipio.text.trim(),
          'estado': _estado.text.trim(),
          'codigoPostal': _cp.text.trim(),
          'pais': _pais.text.trim(),
        },
      },
    };

    setState(() => _submitting = true);
    try {
      final resp = await context.read<AuthProvider>().registerStep1(payload);
      setState(() => _setup2Fa = resp);
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  Future<void> _activar2Fa() async {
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
      await context.read<AuthProvider>().verify2Fa(_setup2Fa!.challengeToken ?? '', _totpCtrl.text.trim());
      if (mounted) Navigator.pop(context);
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  Widget _campo(
    TextEditingController c,
    String label,
    String? Function(String?)? validator, {
    bool obscure = false,
    TextInputType type = TextInputType.text,
    int? maxLength,
    String? hint,
    void Function(String)? onChanged,
  }) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 12),
      child: TextFormField(
        controller: c,
        obscureText: obscure,
        keyboardType: type,
        maxLength: maxLength,
        onChanged: onChanged,
        decoration: InputDecoration(labelText: label, hintText: hint, border: const OutlineInputBorder(), counterText: ''),
        validator: validator,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    if (_setup2Fa != null) {
      return Scaffold(
        appBar: AppBar(title: const Text('Activar Google Authenticator')),
        body: Padding(
          padding: const EdgeInsets.all(20),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              if (_error != null)
                Container(
                  margin: const EdgeInsets.only(bottom: 12),
                  padding: const EdgeInsets.all(12),
                  decoration: BoxDecoration(color: const Color(0xFFFDECEC), borderRadius: BorderRadius.circular(10)),
                  child: Text(_error!, style: const TextStyle(color: Color(0xFFB42318))),
                ),
              Text(_setup2Fa!.mensaje, style: const TextStyle(fontWeight: FontWeight.w600)),
              const SizedBox(height: 14),
              if (_setup2Fa!.totpSecret != null)
                Card(
                  child: Padding(
                    padding: const EdgeInsets.all(14),
                    child: Column(
                      children: [
                        const Text('Agrega esta clave en Google Authenticator:', style: TextStyle(fontWeight: FontWeight.bold)),
                        const SizedBox(height: 8),
                        SelectableText(_setup2Fa!.totpSecret!, style: const TextStyle(fontSize: 18, fontWeight: FontWeight.bold, letterSpacing: 1.5)),
                        TextButton.icon(
                          onPressed: () {
                            Clipboard.setData(ClipboardData(text: _setup2Fa!.totpSecret!));
                            ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Clave secreta copiada')));
                          },
                          icon: const Icon(Icons.copy),
                          label: const Text('Copiar clave Base32'),
                        ),
                      ],
                    ),
                  ),
                ),
              const SizedBox(height: 14),
              TextField(
                controller: _totpCtrl,
                keyboardType: TextInputType.number,
                maxLength: 6,
                textAlign: TextAlign.center,
                style: const TextStyle(fontSize: 22, letterSpacing: 6, fontWeight: FontWeight.bold),
                decoration: const InputDecoration(
                  labelText: 'Código de 6 dígitos',
                  hintText: '000000',
                  border: OutlineInputBorder(),
                  counterText: '',
                ),
              ),
              const SizedBox(height: 16),
              FilledButton(
                onPressed: _submitting ? null : _activar2Fa,
                child: Text(_submitting ? 'Activando...' : 'Confirmar 2FA y Entrar'),
              ),
            ],
          ),
        ),
      );
    }

    return Scaffold(
      appBar: AppBar(title: const Text('Apertura de Cuenta')),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(16),
        child: Form(
          key: _formKey,
          autovalidateMode: AutovalidateMode.onUserInteraction,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              if (_error != null)
                Container(
                  margin: const EdgeInsets.only(bottom: 12),
                  padding: const EdgeInsets.all(12),
                  decoration: BoxDecoration(color: const Color(0xFFFDECEC), borderRadius: BorderRadius.circular(10)),
                  child: Text(_error!, style: const TextStyle(color: Color(0xFFB42318))),
                ),
              if (_autoMsg != null)
                Container(
                  margin: const EdgeInsets.only(bottom: 12),
                  padding: const EdgeInsets.all(12),
                  decoration: BoxDecoration(color: const Color(0xFFE7F8F0), borderRadius: BorderRadius.circular(10)),
                  child: Text(_autoMsg!, style: const TextStyle(color: Color(0xFF0F7A4B))),
                ),
              const Text('1. Credenciales (Contraseña 12–100 chars)', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
              const SizedBox(height: 10),
              _campo(_username, 'Usuario *', Validators.validarUsuario, maxLength: 50, hint: 'usuario.ejemplo'),
              _campo(_correo, 'Correo Electrónico *', Validators.validarEmail, type: TextInputType.emailAddress, maxLength: 100, hint: 'correo@ejemplo.com'),
              _campo(_password, 'Contraseña fuerte (12–100 chars) *', Validators.validarPassword, obscure: true, maxLength: 100),
              _campo(_confirmPassword, 'Confirmar contraseña *', (v) => v != _password.text ? 'Las contraseñas no coinciden' : null, obscure: true, maxLength: 100),
              const Divider(height: 24),
              Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  const Text('2. Datos Personales (2–62)', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
                  TextButton.icon(onPressed: _precalcularCurpYRfc, icon: const Icon(Icons.auto_awesome, size: 16), label: const Text('Precalcular CURP')),
                ],
              ),
              _campo(_nombre, 'Primer Nombre *', (v) => Validators.validarNombre(v, 'El primer nombre'), maxLength: 62),
              _campo(_segundoNombre, 'Segundo Nombre (opcional)', (v) => Validators.validarNombre(v, 'El segundo nombre', obligatorio: false), maxLength: 62),
              _campo(_apPat, 'Apellido Paterno *', (v) => Validators.validarNombre(v, 'El apellido paterno'), maxLength: 62),
              _campo(_apMat, 'Apellido Materno (opcional)', (v) => Validators.validarNombre(v, 'El apellido materno', obligatorio: false), maxLength: 62),
              ListTile(
                contentPadding: EdgeInsets.zero,
                title: Text(_fechaNacimiento == null
                    ? 'Seleccionar Fecha de Nacimiento (+18 años) *'
                    : 'Fecha de Nacimiento: ${DateFormat('yyyy-MM-dd').format(_fechaNacimiento!)}'),
                trailing: const Icon(Icons.calendar_month),
                onTap: _elegirFecha,
              ),
              _campo(_curp, 'CURP (18 chars, autorrellena datos) *', Validators.validarCurp, maxLength: 18, onChanged: _onCurpChanged),
              _campo(_rfc, 'RFC (12 o 13 chars) *', Validators.validarRfc, maxLength: 13),
              DropdownButtonFormField<String>(
                initialValue: _sexo,
                decoration: const InputDecoration(labelText: 'Género *', border: OutlineInputBorder()),
                items: const ['MASCULINO', 'FEMENINO'].map((s) => DropdownMenuItem(value: s, child: Text(s))).toList(),
                onChanged: (v) => setState(() { _sexo = v ?? 'MASCULINO'; _idGenero = _sexo == 'FEMENINO' ? 2 : 1; }),
              ),
              const SizedBox(height: 12),
              _campo(_telMovil, 'Teléfono Celular (10 dígitos) *', (v) => Validators.validarTelefono(v), type: TextInputType.phone, maxLength: 10),
              _campo(_telAlt, 'Teléfono Alternativo (opcional)', (v) => Validators.validarTelefono(v, obligatorio: false), type: TextInputType.phone, maxLength: 10),
              const Divider(height: 24),
              const Text('3. Perfil Laboral y Límite de Operación', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
              const SizedBox(height: 10),
              DropdownButtonFormField<int>(
                initialValue: _idMontoOperacion,
                decoration: const InputDecoration(labelText: 'Monto de Operación (rangos de \$5,000) *', border: OutlineInputBorder()),
                items: List.generate(10, (i) => DropdownMenuItem(value: i + 1, child: Text('Hasta \$${(i + 1) * 5000} MXN'))),
                onChanged: (v) => setState(() => _idMontoOperacion = v ?? 1),
              ),
              const SizedBox(height: 12),
              _campo(_ocupacion, 'Profesión *', (v) => (v == null || v.trim().length < 2) ? 'Obligatorio' : null, maxLength: 100),
              _campo(_empresa, 'Empresa (3–100 chars) *', (v) => (v == null || v.trim().length < 3) ? 'Mínimo 3 caracteres' : null, maxLength: 100),
              _campo(_ingreso, 'Ingreso Mensual (MXN) *', (v) => Validators.validarMontoDecimal(v, 'El ingreso'), type: const TextInputType.numberWithOptions(decimal: true)),
              const Divider(height: 24),
              const Text('4. Domicilio', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
              const SizedBox(height: 10),
              _campo(_calle, 'Calle (3–100 chars) *', (v) => (v == null || v.trim().length < 3) ? 'Mínimo 3 caracteres' : null, maxLength: 100),
              _campo(_numExt, 'Número Exterior (1–10 chars) *', (v) => (v == null || v.trim().isEmpty) ? 'Obligatorio' : null, maxLength: 10),
              _campo(_numInt, 'Número Interior (opcional)', null, maxLength: 10),
              _campo(_colonia, 'Colonia (2–80 chars) *', (v) => (v == null || v.trim().length < 2) ? 'Mínimo 2 caracteres' : null, maxLength: 80),
              _campo(_municipio, 'Municipio *', (v) => (v == null || v.trim().length < 2) ? 'Obligatorio' : null, maxLength: 100),
              _campo(_estado, 'Estado *', (v) => (v == null || v.trim().length < 2) ? 'Obligatorio' : null, maxLength: 100),
              _campo(_cp, 'Código Postal (5 dígitos) *', Validators.validarCp, type: TextInputType.number, maxLength: 5),
              _campo(_pais, 'País *', (v) => (v == null || v.trim().length < 2) ? 'Obligatorio' : null, maxLength: 50),
              const SizedBox(height: 8),
              SizedBox(
                height: 50,
                child: FilledButton(
                  onPressed: _submitting ? null : _registrar,
                  child: Text(_submitting ? 'Registrando...' : 'Crear Cuenta y Configurar 2FA'),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
