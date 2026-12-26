import { Link, useLocation } from 'react-router-dom';
import { Radio, Trophy, Shield, LogOut, User as UserIcon } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export function Navbar() {
  const { user, logout } = useAuth();
  const location = useLocation();

  const navLinkClass = (path: string) =>
    `inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 text-sm font-medium transition-colors focus:outline-none focus-visible:ring-2 focus-visible:ring-pitch-400 ${
      location.pathname === path || (path === '/match/demo' && location.pathname.startsWith('/match/'))
        ? 'bg-stadium-800 text-pitch-400 border border-stadium-700'
        : 'text-slate-300 hover:bg-stadium-800/60 hover:text-white'
    }`;

  return (
    <header className="sticky top-0 z-40 border-b border-slate-800/90 bg-stadium-950/95 backdrop-blur">
      <div className="mx-auto flex h-14 max-w-7xl items-center justify-between px-4">
        <Link
          to="/"
          className="flex items-center gap-2.5 rounded focus:outline-none focus-visible:ring-2 focus-visible:ring-pitch-400"
        >
          <span className="flex h-8 w-8 items-center justify-center rounded-md bg-pitch-400 text-sm font-black tracking-tighter text-stadium-950">
            KB
          </span>
          <span className="flex items-center gap-1.5">
            <span className="text-base font-extrabold tracking-tight text-white">KRIKBUZZ</span>
            <span className="inline-flex items-center gap-1 rounded bg-pitch-400/15 px-1.5 py-0.5 text-[10px] font-bold uppercase tracking-wider text-pitch-400">
              <span className="h-1.5 w-1.5 rounded-full bg-pitch-400 animate-live-beacon" />
              LIVE
            </span>
          </span>
        </Link>

        <nav aria-label="Primary navigation" className="hidden md:flex items-center gap-1">
          <Link to="/match/demo" className={navLinkClass('/match/demo')}>
            <Radio className="h-3.5 w-3.5 text-pitch-400" />
            Match Centre
          </Link>
          <Link to="/leaderboard" className={navLinkClass('/leaderboard')}>
            <Trophy className="h-3.5 w-3.5 text-amber-400" />
            Leaderboard
          </Link>
          {user?.role === 'ADMIN' && (
            <Link to="/admin" className={navLinkClass('/admin')}>
              <Shield className="h-3.5 w-3.5 text-rose-400" />
              Admin
            </Link>
          )}
        </nav>

        <div className="flex items-center gap-2">
          {user ? (
            <>
              <div className="hidden sm:flex items-center gap-1.5 rounded-md border border-slate-800 bg-stadium-900 px-2.5 py-1 text-xs text-slate-300">
                <UserIcon className="h-3.5 w-3.5 text-pitch-400" />
                <span className="max-w-[140px] truncate font-medium text-white">{user.name}</span>
                {user.role === 'ADMIN' && (
                  <span className="rounded bg-rose-500/20 px-1.5 py-0.5 text-[10px] font-bold text-rose-400">
                    ADMIN
                  </span>
                )}
              </div>
              <button
                type="button"
                onClick={logout}
                aria-label="Log out"
                className="inline-flex items-center gap-1.5 rounded-md border border-slate-800 bg-stadium-900 px-2.5 py-1.5 text-xs font-medium text-slate-300 hover:border-slate-700 hover:text-white transition-colors focus:outline-none focus-visible:ring-2 focus-visible:ring-pitch-400"
              >
                <LogOut className="h-3.5 w-3.5" />
                <span className="hidden sm:inline">Logout</span>
              </button>
            </>
          ) : (
            <>
              <Link
                to="/login"
                className="rounded-md px-3 py-1.5 text-xs font-semibold text-slate-300 hover:text-white transition-colors"
              >
                Log in
              </Link>
              <Link
                to="/signup"
                className="rounded-md bg-pitch-400 px-3 py-1.5 text-xs font-bold text-stadium-950 hover:bg-pitch-500 transition-colors"
              >
                Sign up
              </Link>
            </>
          )}
        </div>
      </div>
    </header>
  );
}
