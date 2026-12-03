import React from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import { CreditCard, History, LayoutGrid, LogOut, User, Wallet } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { formatearMoneda } from '../utils/validators';

export function Navbar() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  return (
    <header className="navbar">
      <NavLink to="/catalogo" className="nav-brand">
        <Wallet size={24} />
        <span>GestoPago</span>
      </NavLink>

      <nav className="nav-links">
        <NavLink to="/catalogo" className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}>
          <LayoutGrid size={16} /> Catálogo
        </NavLink>
        <NavLink to="/pagar" className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}>
          <CreditCard size={16} /> Pagar Servicio
        </NavLink>
        <NavLink to="/historial" className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}>
          <History size={16} /> Historial
        </NavLink>
        <NavLink to="/perfil" className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}>
          <User size={16} /> Mi Cuenta
        </NavLink>
      </nav>

      <div className="nav-user">
        {user && (
          <span className="balance-pill">
            Saldo: {formatearMoneda(user.saldoDisponible)}
          </span>
        )}
        <button className="btn btn-ghost" onClick={handleLogout} title="Cerrar sesión">
          <LogOut size={16} /> Salir
        </button>
      </div>
    </header>
  );
}
