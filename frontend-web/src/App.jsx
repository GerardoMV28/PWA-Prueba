import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { Navbar } from './components/Navbar';
import { InactivityBanner } from './components/InactivityBanner';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { CatalogPage } from './pages/CatalogPage';
import { PaymentPage } from './pages/PaymentPage';
import { HistoryPage } from './pages/HistoryPage';
import { ProfilePage } from './pages/ProfilePage';

function PrivateLayout({ children }) {
  const { isAuthenticated, loading } = useAuth();
  if (loading) {
    return <div className="main-container">Verificando sesión...</div>;
  }
  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }
  return (
    <div className="app-shell">
      <Navbar />
      <main className="main-container">
        <InactivityBanner />
        {children}
      </main>
      <footer className="footer">
        Plataforma de Pagos de Servicios GestoPago • Propietario: Gerardo Manzano
      </footer>
    </div>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/registro" element={<RegisterPage />} />
          <Route path="/catalogo" element={<PrivateLayout><CatalogPage /></PrivateLayout>} />
          <Route path="/pagar" element={<PrivateLayout><PaymentPage /></PrivateLayout>} />
          <Route path="/historial" element={<PrivateLayout><HistoryPage /></PrivateLayout>} />
          <Route path="/perfil" element={<PrivateLayout><ProfilePage /></PrivateLayout>} />
          <Route path="*" element={<Navigate to="/catalogo" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
