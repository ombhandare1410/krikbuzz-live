import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Trophy, RefreshCw, Radio } from 'lucide-react';
import { apiFetch } from '../lib/api';
import { useAuth } from '../context/AuthContext';
import { LeaderboardEntry } from '../types/match';
import { LeaderboardTable } from '../components/LeaderboardTable';

export function LeaderboardPage() {
  const { user } = useAuth();
  const [entries, setEntries] = useState<LeaderboardEntry[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const fetchBoard = async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await apiFetch<{ leaderboard: LeaderboardEntry[] }>('/api/matches/demo/leaderboard');
      setEntries(res.leaderboard || []);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load leaderboard.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void fetchBoard();
    const timer = window.setInterval(() => void fetchBoard(), 8000);
    return () => window.clearInterval(timer);
  }, []);

  return (
    <main className="mx-auto max-w-5xl px-4 pt-6 pb-24 space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <Trophy className="h-5 w-5 text-amber-400" />
            <h1 className="text-2xl font-black tracking-tight text-white">Live Prediction Leaderboard</h1>
          </div>
          <p className="mt-1 text-xs text-slate-400">
            Calculated strictly from persisted MySQL prediction scores (10 pts exact · 3 pts adjacent).
          </p>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => void fetchBoard()}
            className="inline-flex items-center gap-1.5 rounded-md border border-slate-700 bg-stadium-900 px-3 py-1.5 text-xs font-semibold text-slate-300 hover:text-white"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
          <Link
            to="/match/demo"
            className="inline-flex items-center gap-1.5 rounded-md bg-pitch-400 px-3.5 py-1.5 text-xs font-extrabold text-stadium-950 hover:bg-pitch-500"
          >
            <Radio className="h-3.5 w-3.5" />
            Predict Live
          </Link>
        </div>
      </div>

      {error ? (
        <div role="alert" className="rounded-lg border border-rose-500/40 bg-rose-500/10 p-4 text-xs text-rose-300">
          {error}
        </div>
      ) : (
        <LeaderboardTable entries={entries} currentUserId={user?.id} />
      )}
    </main>
  );
}
