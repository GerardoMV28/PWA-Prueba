import React from 'react';
import { CheckCircle2, Clock, XCircle } from 'lucide-react';

export function StatusBadge({ estatus }) {
  if (estatus === 'COMPLETADA') {
    return (
      <span className="badge badge-success">
        <CheckCircle2 size={14} /> COMPLETADA
      </span>
    );
  }
  if (estatus === 'RECHAZADA' || estatus === 'REVERTIDA') {
    return (
      <span className="badge badge-danger">
        <XCircle size={14} /> {estatus}
      </span>
    );
  }
  return (
    <span className="badge badge-warn">
      <Clock size={14} /> {estatus || 'PENDIENTE'}
    </span>
  );
}
