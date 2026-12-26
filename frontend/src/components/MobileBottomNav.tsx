import { Link, useLocation } from 'react-router-dom';
import { Home, Radio, Trophy, Shield, User as UserIcon } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export function MobileBottomNav() {
  const { user } = useAuth();
  const location = useLocation();

  const itemClass = (active: boolean) =>
    `flex flex-1 flex-col items-center justify-center gap-0.5 py-2 text-[10px] font-semibold transition-colors ${
      active ? 'text-pitch-400' : 'text-slate-400 hover:text-slate-200'
    }`;

  return (
    <nav
      aria-label="Mobile bottom navigation"
      className="fixed bottom-0 inset-x-0 z-40 flex border-t border-slate-800 bg-stadium-950/95 backdrop-blur md:hidden"
    >
      <Link to="/" className={itemClass(location.pathname === '/')}>
        <Home className="h-4 w-4" />
        Home
      </Link>
      <Link to="/match/demo" className={itemClass(location.pathname.startsWith('/match/'))}>
        <Radio className="h-4 w-4" />
        Live
      </Link>
      <Link to="/leaderboard" className={itemClass(location.pathname === '/leaderboard')}>
        <Trophy className="h-4 w-4" />
        Leaders
      </Link>
      {user?.role === 'ADMIN' ? (
        <Link to="/admin" className={itemClass(location.pathname === '/admin')}>
          <Shield className="h-4 w-4" />
          Admin
        </Link>
      ) : (
        <Link to={user ? '/match/demo' : '/login'} className={itemClass(location.pathname === '/login' || location.pathname === '/signup')}>
          <UserIcon className="h-4 w-4" />
          {user ? user.name.split(' ')[0] : 'Sign in'}
        </Link>
      )}
    </nav>
  );
}
