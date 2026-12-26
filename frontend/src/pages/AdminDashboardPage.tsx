import { useCallback, useEffect, useState } from 'react';
import { Shield, Play, Pause, Zap, Users, Database, Activity, Sparkles, RefreshCw } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { AdminOverviewResponse } from '../types/match';

export function AdminDashboardPage() {
  const [data, setData] = useState<AdminOverviewResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [busyAction, setBusyAction] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadOverview = useCallback(async () => {
    try {
      const res = await apiFetch<AdminOverviewResponse>('/api/admin/overview');
      setData(res);
      setError(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to load admin overview.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadOverview();
    const timer = window.setInterval(() => void loadOverview(), 3000);
    return () => window.clearInterval(timer);
  }, [loadOverview]);

  const triggerSimulate = async (action: 'ball' | 'pause' | 'resume') => {
    setBusyAction(action);
    try {
      await apiFetch('/api/matches/demo/simulate', {
        method: 'POST',
        body: JSON.stringify({ action }),
      });
      await loadOverview();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Action failed.');
    } finally {
      setBusyAction(null);
    }
  };

  if (loading && !data) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-10 text-sm text-slate-400">
        Loading Admin Control Room...
      </main>
    );
  }

  return (
    <main className="mx-auto max-w-6xl px-4 pt-6 pb-24 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <Shield className="h-5 w-5 text-rose-400" />
            <h1 className="text-2xl font-black tracking-tight text-white">Match Referee Admin Panel</h1>
          </div>
          <p className="mt-1 text-xs text-slate-400">
            Protected by Spring Security server-side ADMIN role enforcement.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            disabled={busyAction !== null}
            onClick={() => void triggerSimulate('ball')}
            className="inline-flex items-center gap-1.5 rounded-md bg-pitch-400 px-3.5 py-2 text-xs font-extrabold text-stadium-950 hover:bg-pitch-500 disabled:opacity-50"
          >
            <Zap className="h-3.5 w-3.5" />
            {busyAction === 'ball' ? 'Bowling...' : 'Simulate 1 Ball'}
          </button>

          {data?.simulator.running ? (
            <button
              type="button"
              disabled={busyAction !== null}
              onClick={() => void triggerSimulate('pause')}
              className="inline-flex items-center gap-1.5 rounded-md border border-amber-500/40 bg-amber-500/15 px-3.5 py-2 text-xs font-bold text-amber-300 hover:bg-amber-500/25 disabled:opacity-50"
            >
              <Pause className="h-3.5 w-3.5" />
              Pause Simulator
            </button>
          ) : (
            <button
              type="button"
              disabled={busyAction !== null}
              onClick={() => void triggerSimulate('resume')}
              className="inline-flex items-center gap-1.5 rounded-md border border-pitch-400/40 bg-pitch-400/15 px-3.5 py-2 text-xs font-bold text-pitch-400 hover:bg-pitch-400/25 disabled:opacity-50"
            >
              <Play className="h-3.5 w-3.5" />
              Resume Simulator
            </button>
          )}

          <button
            type="button"
            onClick={() => void loadOverview()}
            className="inline-flex items-center gap-1 rounded-md border border-slate-700 bg-stadium-900 px-3 py-2 text-xs text-slate-300 hover:text-white"
          >
            <RefreshCw className="h-3.5 w-3.5" />
          </button>
        </div>
      </div>

      {error && (
        <div role="alert" className="rounded border border-rose-500/40 bg-rose-500/10 p-3 text-xs text-rose-300">
          {error}
        </div>
      )}

      {data && (
        <>
          {/* KPI Cards */}
          <section className="grid grid-cols-2 lg:grid-cols-4 gap-3">
            <div className="rounded-lg border border-slate-800 bg-stadium-900 p-4">
              <div className="flex items-center justify-between text-xs text-slate-400">
                <span>Simulator</span>
                <Activity className="h-4 w-4 text-pitch-400" />
              </div>
              <div className="mt-2 font-mono text-lg font-extrabold text-white">
                {data.simulator.running ? 'RUNNING' : 'PAUSED'}
              </div>
              <div className="mt-0.5 text-[11px] text-slate-500">
                Every {(data.simulator.intervalMs / 1000).toFixed(1)}s · seq #{data.demoMatch.lastSeq}
              </div>
            </div>

            <div className="rounded-lg border border-slate-800 bg-stadium-900 p-4">
              <div className="flex items-center justify-between text-xs text-slate-400">
                <span>Connected Fans (WS)</span>
                <Users className="h-4 w-4 text-sky-400" />
              </div>
              <div className="mt-2 font-mono text-lg font-extrabold text-white tabular-nums">
                {data.realtime.connectedFans}
              </div>
              <div className="mt-0.5 text-[11px] text-slate-500">
                Demo room: {data.realtime.demoConnectedFans} active
              </div>
            </div>

            <div className="rounded-lg border border-slate-800 bg-stadium-900 p-4">
              <div className="flex items-center justify-between text-xs text-slate-400">
                <span>Persisted Records</span>
                <Database className="h-4 w-4 text-amber-400" />
              </div>
              <div className="mt-2 font-mono text-lg font-extrabold text-white tabular-nums">
                {data.counts.totalBalls} balls
              </div>
              <div className="mt-0.5 text-[11px] text-slate-500">
                {data.counts.totalUsers} users · {data.counts.totalPredictions} preds · {data.counts.totalChatMessages} chats
              </div>
            </div>

            <div className="rounded-lg border border-slate-800 bg-stadium-900 p-4">
              <div className="flex items-center justify-between text-xs text-slate-400">
                <span>Gemini AI Status</span>
                <Sparkles className="h-4 w-4 text-pitch-400" />
              </div>
              <div className="mt-2 font-mono text-lg font-extrabold text-white">
                {data.ai.geminiConfigured ? 'LIVE API' : 'FALLBACK'}
              </div>
              <div className="mt-0.5 text-[11px] text-slate-500">
                {data.demoMatch.scoreboard.battingCode} {data.demoMatch.scoreboard.runs}/{data.demoMatch.scoreboard.wickets} ({data.demoMatch.scoreboard.overs})
              </div>
            </div>
          </section>

          {/* Recent Events Table */}
          <section className="overflow-hidden rounded-lg border border-slate-800 bg-stadium-900">
            <div className="border-b border-slate-800 bg-stadium-950/60 px-4 py-2.5">
              <h2 className="text-xs font-bold uppercase tracking-wider text-slate-200">
                Recent Persisted Ball Events (demo)
              </h2>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-slate-800 text-[11px] uppercase tracking-wider text-slate-400">
                  <tr>
                    <th className="px-4 py-2.5">Seq</th>
                    <th className="px-3 py-2.5">Inn / Ball</th>
                    <th className="px-3 py-2.5">Matchup</th>
                    <th className="px-3 py-2.5">Outcome</th>
                    <th className="px-4 py-2.5">AI Commentary</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60">
                  {data.recentEvents.map((ev) => (
                    <tr key={ev.seq} className="hover:bg-stadium-800/40">
                      <td className="px-4 py-2.5 font-mono font-bold text-pitch-400">#{ev.seq}</td>
                      <td className="px-3 py-2.5 font-mono text-slate-300">
                        I{ev.innings} · {ev.overBall}
                      </td>
                      <td className="px-3 py-2.5 text-slate-200">
                        {ev.bowlerName} → {ev.batterName}
                      </td>
                      <td className="px-3 py-2.5 font-mono font-bold">
                        {ev.wicket ? (
                          <span className="text-rose-400">WICKET</span>
                        ) : ev.extraType !== 'NONE' ? (
                          <span className="text-sky-300">
                            {ev.runs} ({ev.extraType})
                          </span>
                        ) : (
                          <span className="text-white">{ev.runs} run(s)</span>
                        )}
                      </td>
                      <td className="px-4 py-2.5 text-slate-400 max-w-md truncate">
                        {ev.commentary || 'Pending async AI...'}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>
        </>
      )}
    </main>
  );
}
