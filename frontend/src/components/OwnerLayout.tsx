import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export function OwnerLayout() {
  const { slug, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/owner/login');
  };

  const navClass = ({ isActive }: { isActive: boolean }) =>
    `min-h-[44px] inline-flex items-center px-3 rounded-lg text-sm font-medium transition ${
      isActive ? 'bg-stone-900 text-white' : 'text-stone-700 hover:bg-stone-200'
    }`;

  return (
    <div className="min-h-screen bg-stone-50">
      <header className="sticky top-0 z-30 border-b border-stone-200 bg-white">
        <div className="mx-auto flex max-w-4xl flex-wrap items-center justify-between gap-2 px-4 py-2.5">
          <div className="flex items-center gap-3">
            <span className="text-lg font-bold tracking-tight text-stone-900">LiveMenu</span>
            {slug && (
              <a
                href={`/m/${slug}`}
                target="_blank"
                rel="noreferrer"
                className="rounded-full bg-emerald-50 px-2.5 py-1 text-xs font-medium text-emerald-800 hover:bg-emerald-100"
              >
                View Live Menu
              </a>
            )}
          </div>
          <nav className="flex items-center gap-1" aria-label="Owner navigation">
            <NavLink to="/owner/today" className={navClass}>
              Today
            </NavLink>
            <NavLink to="/owner/menu" className={navClass}>
              Menu
            </NavLink>
            <NavLink to="/owner/profile" className={navClass}>
              Profile & QR
            </NavLink>
            <button
              type="button"
              onClick={handleLogout}
              className="min-h-[44px] rounded-lg px-3 text-sm font-medium text-stone-600 hover:bg-stone-100"
            >
              Logout
            </button>
          </nav>
        </div>
      </header>
      <main className="mx-auto max-w-4xl px-4 py-5">
        <Outlet />
      </main>
    </div>
  );
}
