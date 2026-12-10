import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AppShell } from './components/AppShell';
import { LoginPage } from './features/auth/LoginPage';
import { PosPage } from './features/order/PosPage';
import { OrdersPage } from './features/order/OrdersPage';
import { QrDisplayPage } from './features/order/QrDisplayPage';
import { LedgerPage } from './features/ledger/LedgerPage';
import { CatalogPage } from './features/catalog/CatalogPage';
import { IngredientsPage } from './features/ingredient/IngredientsPage';
import { DashboardPage } from './features/report/DashboardPage';
import { ProfitAnalyticsPage } from './features/report/ProfitAnalyticsPage';
import { authStorage } from './lib/authStorage';

function RequireAdmin({ children }: { children: React.ReactNode }) {
  const token = authStorage.getToken();
  const user = authStorage.getUser();
  if (!token || user?.role !== 'ADMIN') {
    return <Navigate to="/login" replace />;
  }
  return <>{children}</>;
}

export function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route
          path="/qr-display"
          element={
            <RequireAdmin>
              <QrDisplayPage />
            </RequireAdmin>
          }
        />
        <Route
          element={
            <RequireAdmin>
              <AppShell />
            </RequireAdmin>
          }
        >
          <Route index element={<Navigate to="/pos" replace />} />
          <Route path="/pos" element={<PosPage />} />
          <Route path="/orders" element={<OrdersPage />} />
          <Route path="/ledger" element={<LedgerPage />} />
          <Route path="/catalog" element={<CatalogPage />} />
          <Route path="/ingredients" element={<IngredientsPage />} />
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/analytics" element={<ProfitAnalyticsPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/pos" replace />} />
      </Routes>
    </BrowserRouter>
  );
}
