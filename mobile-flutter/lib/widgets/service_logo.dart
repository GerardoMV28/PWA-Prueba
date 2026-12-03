import 'package:flutter/material.dart';

class ServiceLogo extends StatelessWidget {
  final String? logoUrl;
  final String nombre;
  final double size;

  const ServiceLogo({
    super.key,
    this.logoUrl,
    required this.nombre,
    this.size = 48,
  });

  @override
  Widget build(BuildContext context) {
    final iniciales = nombre
        .trim()
        .split(RegExp(r'\s+'))
        .where((p) => p.isNotEmpty)
        .take(2)
        .map((p) => p[0].toUpperCase())
        .join();

    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        color: const Color(0xFFE6F0FA),
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: const Color(0xFFDDE5EF)),
      ),
      clipBehavior: Clip.antiAlias,
      child: (logoUrl != null && logoUrl!.isNotEmpty)
          ? Image.network(
              logoUrl!,
              fit: BoxFit.contain,
              errorBuilder: (_, __, ___) => Center(
                child: Text(
                  iniciales.isEmpty ? 'GP' : iniciales,
                  style: const TextStyle(fontWeight: FontWeight.bold, color: Color(0xFF0F4C81)),
                ),
              ),
            )
          : Center(
              child: Text(
                iniciales.isEmpty ? 'GP' : iniciales,
                style: const TextStyle(fontWeight: FontWeight.bold, color: Color(0xFF0F4C81)),
              ),
            ),
    );
  }
}

class StatusBadge extends StatelessWidget {
  final String estatus;

  const StatusBadge({super.key, required this.estatus});

  @override
  Widget build(BuildContext context) {
    Color bg;
    Color fg;
    IconData icon;

    if (estatus == 'COMPLETADA') {
      bg = const Color(0xFFE7F8F0);
      fg = const Color(0xFF0F7A4B);
      icon = Icons.check_circle_outline;
    } else if (estatus == 'RECHAZADA' || estatus == 'REVERTIDA') {
      bg = const Color(0xFFFDECEC);
      fg = const Color(0xFFB42318);
      icon = Icons.cancel_outlined;
    } else {
      bg = const Color(0xFFFFF6E5);
      fg = const Color(0xFFB56500);
      icon = Icons.schedule;
    }

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(color: bg, borderRadius: BorderRadius.circular(20)),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: 14, color: fg),
          const SizedBox(width: 4),
          Text(estatus, style: TextStyle(color: fg, fontSize: 11, fontWeight: FontWeight.bold)),
        ],
      ),
    );
  }
}
