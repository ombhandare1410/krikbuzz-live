import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Radio, Activity, Sparkles, Trophy, MessageSquare, Wifi, ArrowRight } from 'lucide-react';
import { apiFetch } from '../lib/api';
import { LeaderboardEntry, MatchDetails } from '../types/match';
import { MatchPulse } from '../components/MatchPulse';
import { LeaderboardTable } from '../components/LeaderboardTable';

export function LandingPage() {
  const [match, setMatch] = useState<MatchDetails | null>(null);
  const [leaders, setLeaders] = useState<LeaderboardEntry[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([
      apiFetch<{ matches: MatchDetails[] }>('/api/matches').catch(() => ({ matches: [] })),
      apiFetch<{ leaderboard: LeaderboardEntry[] }>('/api/matches/demo/leaderboard').catch(() => ({
        leaderboard: [],
      })),
    ])
      .then(([mRes, lRes]) => {
        const demo = mRes.matches.find((m) => m.id === 'demo') || mRes.matches[0] || null;
        setMatch(demo);
        setLeaders(lRes.leaderboard || []);
      })
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="mx-auto max-w-7xl px-4 pb-24 pt-8 sm:pt-12 space-y-12">
      {/* Hero Section */}
      <section className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-center">
        <div className="lg:col-span-7 space-y-5">
          <div className="inline-flex items-center gap-2 rounded-full border border-pitch-400/30 bg-pitch-400/10 px-3 py-1 text-xs font-bold text-pitch-400">
            <span className="h-2 w-2 rounded-full bg-pitch-400 animate-live-beacon" />
            Always-Live Match Centre · Sub-Second WebSockets
          </div>

          <h1 className="text-3xl sm:text-5xl font-black tracking-tight text-white leading-[1.08]">
            Every Ball. Every Fan.{' '}
            <span className="text-pitch-400">Every Moment.</span>
          </h1>

          <p className="max-w-xl text-sm sm:text-base text-slate-300 leading-relaxed">
            Built for how India follows cricket on mobile: instant WebSocket score delivery, race-safe
            reconnect replay so you never miss a delivery on spotty networks, over-by-over predictions,
            AI-moderated fan chat, and fact-grounded Gemini commentary.
          </p>

          <div className="flex flex-wrap items-center gap-3 pt-1">
            <Link
              to="/match/demo"
              className="inline-flex items-center gap-2 rounded-md bg-pitch-400 px-5 py-2.5 text-sm font-extrabold text-stadium-950 hover:bg-pitch-500 transition-colors"
            >
              <Radio className="h-4 w-4" />
              Watch Live Match
              <ArrowRight className="h-4 w-4" />
            </Link>
            <Link
              to="/leaderboard"
              className="inline-flex items-center gap-2 rounded-md border border-slate-700 bg-stadium-900 px-5 py-2.5 text-sm font-semibold text-slate-200 hover:border-slate-500 hover:text-white transition-colors"
            >
              <Trophy className="h-4 w-4 text-amber-400" />
              Prediction Leaderboard
            </Link>
          </div>
        </div>

        {/* Live Match Hero Card */}
        <div className="lg:col-span-5">
          <div className="rounded-lg border border-slate-800 bg-stadium-900 overflow-hidden">
            <div className="flex items-center justify-between border-b border-slate-800 bg-stadium-950/70 px-4 py-2.5">
              <span className="inline-flex items-center gap-1.5 text-[11px] font-bold uppercase tracking-wider text-pitch-400">
                <span className="h-2 w-2 rounded-full bg-pitch-400 animate-live-beacon" />
                Live Now · Demo Match
              </span>
              <span className="font-mono text-[11px] text-slate-400">
                {match ? `${match.format} · seq #${match.lastSeq}` : 'Connecting...'}
              </span>
            </div>

            {loading ? (
              <div className="p-6 text-center text-xs text-slate-400">Loading live match telemetry...</div>
            ) : match ? (
              <div className="p-5 space-y-4">
                <div>
                  <h2 className="text-base font-bold text-white">{match.title}</h2>
                  <p className="text-xs text-slate-400">{match.venue}</p>
                </div>

                <div className="flex items-baseline justify-between rounded-md border border-slate-800 bg-stadium-950/70 p-4">
                  <div>
                    <div className="text-xs font-semibold text-slate-400">
                      {match.scoreboard.battingTeam} · Inn {match.currentInnings}
                    </div>
                    <div className="mt-1 font-mono text-3xl font-black text-white tabular-nums">
                      {match.scoreboard.runs}/{match.scoreboard.wickets}
                    </div>
                  </div>
                  <div className="text-right font-mono">
                    <div className="text-sm font-bold text-slate-200 tabular-nums">
                      {match.scoreboard.overs} / {match.maxOvers} ov
                    </div>
                    <div className="text-xs text-pitch-400 tabular-nums">
                      RR {match.scoreboard.runRate.toFixed(2)}
                    </div>
                  </div>
                </div>

                <Link
                  to="/match/demo"
                  className="flex w-full items-center justify-center gap-2 rounded-md border border-pitch-400/40 bg-pitch-400/15 py-2.5 text-xs font-extrabold uppercase tracking-wider text-pitch-400 hover:bg-pitch-400 hover:text-stadium-950 transition-colors"
                >
                  Open Live Match Centre
                  <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </div>
            ) : (
              <div className="p-6 text-center space-y-2">
                <p className="text-xs text-slate-300">Start the Spring Boot API to stream the live demo match.</p>
                <Link to="/match/demo" className="inline-block text-xs font-bold text-pitch-400 underline">
                  Go to Match Centre →
                </Link>
              </div>
            )}
          </div>
        </div>
      </section>

      {/* Core Platform Capabilities */}
      <section aria-label="Platform features" className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {[
          {
            icon: Wifi,
            title: 'Zero-Gap Reconnect Replay',
            desc: 'Lose network on a train? Reconnect with ?since=seq and catch up on every missed ball in exact order before live events resume.',
          },
          {
            icon: Sparkles,
            title: 'Fact-Grounded Gemini AI',
            desc: 'Async 1-line commentary on every ball plus Ask the Match backed strictly by MySQL facts—never inventing numbers.',
          },
          {
            icon: Trophy,
            title: 'Over-by-Over Predictions',
            desc: 'Predict 0–5, 6–10, or 11+ before each over locks. Earn 10 points for exact hits and track live rankings.',
          },
          {
            icon: MessageSquare,
            title: 'AI-Moderated Fan Chat',
            desc: 'Real-time stadium chat protected by 5 msgs / 10s sliding-window rate limiting and HTTP 422 abuse moderation.',
          },
        ].map((f) => (
          <div key={f.title} className="rounded-lg border border-slate-800 bg-stadium-900 p-4">
            <f.icon className="h-5 w-5 text-pitch-400" />
            <h3 className="mt-3 text-sm font-bold text-white">{f.title}</h3>
            <p className="mt-1.5 text-xs leading-relaxed text-slate-400">{f.desc}</p>
          </div>
        ))}
      </section>

      {/* Match Pulse & Leaderboard Live Preview */}
      <section className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        <div className="lg:col-span-7 space-y-2">
          <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-slate-300">
            <Activity className="h-4 w-4 text-pitch-400" />
            Signature Feature — Live Match Pulse
          </div>
          {match ? (
            <MatchPulse pulse={match.pulse} battingCode={match.scoreboard.battingCode} />
          ) : (
            <div className="rounded-lg border border-slate-800 bg-stadium-900 p-6 text-xs text-slate-400">
              Match Pulse updates live as deliveries stream from the backend.
            </div>
          )}
        </div>

        <div className="lg:col-span-5 space-y-2">
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold uppercase tracking-wider text-slate-300">
              Top Predictors
            </span>
            <Link to="/leaderboard" className="text-xs font-semibold text-pitch-400 hover:underline">
              View all →
            </Link>
          </div>
          <LeaderboardTable entries={leaders} compact />
        </div>
      </section>

      {/* Footer */}
      <footer className="border-t border-slate-800/80 pt-6 flex flex-wrap items-center justify-between gap-2 text-xs text-slate-500">
        <span>Krikbuzz Live · Real-Time Cricket Match Centre (Spring Boot + MySQL + React)</span>
        <span>Native WebSockets · PWA Offline Scorecard · Gemini AI</span>
      </footer>
    </div>
  );
}
