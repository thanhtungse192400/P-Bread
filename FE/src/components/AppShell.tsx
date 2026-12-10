import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  BarChart3,
  Croissant,
  LayoutDashboard,
  LogOut,
  MonitorSmartphone,
  Package,
  Receipt,
  ShoppingBag,
  UtensilsCrossed,
  Wallet,
} from 'lucide-react';
import { authStorage } from '../lib/authStorage';
import './AppShell.css';

const DESKTOP_NAV = [
  { to: '/pos', label: 'Bán hàng', icon: ShoppingBag },
  { to: '/orders', label: 'Biên lai', icon: Receipt },
  { to: '/ledger', label: 'Thu/Chi & Quỹ', icon: Wallet },
  { to: '/catalog', label: 'Thực đơn', icon: UtensilsCrossed },
  { to: '/ingredients', label: 'Nguyên liệu', icon: Package },
  { to: '/dashboard', label: 'Tổng kết', icon: LayoutDashboard },
  { to: '/analytics', label: 'Biểu đồ Lãi', icon: BarChart3 },
];

// Mobile bottom nav strictly <= 5 items; Biên lai is accessible via top bar on mobile.
const MOBILE_NAV = [
  { to: '/pos', label: 'Bán hàng', icon: ShoppingBag },
  { to: '/catalog', label: 'Thực đơn', icon: UtensilsCrossed },
  { to: '/ingredients', label: 'Nguyên liệu', icon: Package },
  { to: '/ledger', label: 'Thu/Chi', icon: Wallet },
  { to: '/dashboard', label: 'Tổng kết', icon: LayoutDashboard },
];

export function AppShell() {
  const navigate = useNavigate();
  const user = authStorage.getUser();

  const handleLogout = () => {
    authStorage.clear();
    navigate('/login', { replace: true });
  };

  return (
    <div className="app-shell">
      {/* Desktop Sidebar */}
      <aside className="app-sidebar">
        <div className="app-brand">
          <div className="app-brand-icon">
            <Croissant aria-hidden="true" />
          </div>
          <div>
            <div className="app-brand-title">P-Bread POS</div>
            <div className="app-brand-user">{user?.fullName ?? 'Admin'}</div>
          </div>
        </div>

        <nav className="app-nav" aria-label="Điều hướng chính">
          {DESKTOP_NAV.map(({ to, label, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              className={({ isActive }) =>
                `app-nav-link ${isActive ? 'app-nav-link--active' : ''}`
              }
            >
              <Icon className="app-nav-icon" aria-hidden="true" />
              <span>{label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="app-sidebar-footer">
          <button
            type="button"
            onClick={() => window.open('/qr-display', 'pbread_qr_screen', 'noopener')}
            className="app-qr-btn"
          >
            <MonitorSmartphone className="app-nav-icon" aria-hidden="true" />
            <span>Màn hình QR (iPad)</span>
          </button>
          <button
            type="button"
            onClick={handleLogout}
            className="app-logout-btn"
          >
            <LogOut className="app-nav-icon" aria-hidden="true" />
            <span>Đăng xuất</span>
          </button>
        </div>
      </aside>

      {/* Mobile Top Header */}
      <header className="app-mobile-header">
        <div className="app-mobile-brand">
          <div className="app-mobile-brand-icon">
            <Croissant aria-hidden="true" />
          </div>
          <span className="app-mobile-brand-name">P-Bread</span>
        </div>
        <div className="app-mobile-actions">
          <NavLink
            to="/orders"
            className={({ isActive }) =>
              `app-mobile-action ${isActive ? 'app-mobile-action--active' : ''}`
            }
          >
            <Receipt aria-hidden="true" />
            <span>Biên lai</span>
          </NavLink>
          <button
            type="button"
            onClick={handleLogout}
            aria-label="Đăng xuất"
            className="app-mobile-action"
          >
            <LogOut aria-hidden="true" />
          </button>
        </div>
      </header>

      {/* Main Content */}
      <main className="app-main">
        <div className="app-content">
          <Outlet />
        </div>
      </main>

      {/* Mobile Bottom Navigation */}
      <nav aria-label="Điều hướng di động" className="app-mobile-nav">
        {MOBILE_NAV.map(({ to, label, icon: Icon }) => (
          <NavLink
            key={to}
            to={to}
            className={({ isActive }) =>
              `app-mobile-nav-link ${isActive ? 'app-mobile-nav-link--active' : ''}`
            }
          >
            <Icon aria-hidden="true" />
            <span className="app-mobile-nav-label">{label}</span>
          </NavLink>
        ))}
      </nav>
    </div>
  );
}
