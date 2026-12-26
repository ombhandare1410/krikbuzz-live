import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Lock, CheckCircle2, Target, AlertCircle } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../context/AuthContext';
import { LeaderboardEntry, MatchDetails, PredictionItem } from '../types/match';
import { LeaderboardTable } from './LeaderboardTable';

interface Props {
  match: MatchDetails;
  myPredictions: PredictionItem[];
  leaderboard: LeaderboardEntry[];
  onPredictionCreated: (pred: PredictionItem) => void;
}

const BUCKETS: Array<{ value: '0-5' | '6-10' | '11+'; title: string; subtitle: string }> = [
  { value: '0-5', title: '0 – 5 Runs', subtitle: 'Tight over / wicket threat' },
  { value: '6-10', title: '6 – 10 Runs', subtitle: 'Steady rotation + a boundary' },
  { value: '11+', title: '11+ Runs', subtitle: 'Big hitting / expensive over' },
];

export function PredictionsPanel({
  match,
  myPredictions,
  leaderboard,
  onPredictionCreated,
}: Props) {
  const { user } = useAuth();
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{ type: 'ok' | 'err'; text: string } | null>(null);

  const nextOver = match.scoreboard.nextPredictableOver;
  const innings = match.currentInnings;

  const existingForNextOver = nextOver
    ? myPredictions.find(
        (p) =>
          p.cycleNumber === match.currentCycle &&
          p.innings === innings &&
          p.over === nextOver
      )
    : null;

  const handlePredict = async (bucket: '0-5' | '6-10' | '11+') => {
    if (!nextOver || !user || submitting) return;
    setSubmitting(true);
    setFeedback(null);
    try {
      const res = await apiFetch<{ prediction: PredictionItem }>(
        `/api/matches/${match.id}/predictions`,
        {
          method: 'POST',
          body: JSON.stringify({ innings, over: nextOver, bucket }),
        }
      );
      onPredictionCreated(res.prediction);
      setFeedback({
        type: 'ok',
        text: `Locked in "${bucket}" for Innings ${innings}, Over ${nextOver}!`,
      });
    } catch (err) {
      const msg = err instanceof ApiError ? err.message : 'Could not submit prediction.';
      setFeedback({ type: 'err', text: msg });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
      <div className="lg:col-span-7 space-y-4">
        {/* Prediction Card */}
        <section className="rounded-lg border border-slate-800 bg-stadium-900 p-4 sm:p-5">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-800 pb-3">
            <div className="flex items-center gap-2">
              <Target className="h-4 w-4 text-pitch-400" />
              <h2 className="text-sm font-bold text-white">Predict Next Over Runs</h2>
            </div>
            {nextOver ? (
              <span className="inline-flex items-center gap-1 rounded border border-pitch-400/30 bg-pitch-400/10 px-2 py-0.5 font-mono text-[11px] font-bold text-pitch-400">
                OPEN · Inn {innings} · Over {nextOver}
              </span>
            ) : (
              <span className="inline-flex items-center gap-1 rounded border border-slate-700 bg-stadium-800 px-2 py-0.5 font-mono text-[11px] font-bold text-slate-400">
                <Lock className="h-3 w-3" /> Final over in progress
              </span>
            )}
          </div>

          <p className="mt-3 text-xs text-slate-400">
            Exact bucket earns <strong className="text-pitch-400">10 pts</strong>, adjacent bucket earns{' '}
            <strong className="text-amber-300">3 pts</strong>. Predictions lock automatically on the first delivery of the over.
          </p>

          {!user ? (
            <div className="mt-4 rounded-md border border-slate-800 bg-stadium-950/70 p-4 text-center">
              <p className="text-xs text-slate-300">Sign in to submit over predictions and climb the live leaderboard.</p>
              <div className="mt-3 flex justify-center gap-2">
                <Link
                  to="/login"
                  className="rounded-md bg-pitch-400 px-3.5 py-1.5 text-xs font-bold text-stadium-950 hover:bg-pitch-500"
                >
                  Log in
                </Link>
                <Link
                  to="/signup"
                  className="rounded-md border border-slate-700 px-3.5 py-1.5 text-xs font-semibold text-slate-200 hover:border-slate-500"
                >
                  Create account
                </Link>
              </div>
            </div>
          ) : !nextOver ? (
            <div className="mt-4 rounded-md border border-slate-800 bg-stadium-950/70 p-4 text-xs text-slate-400">
              All overs in Innings {innings} have started. Predictions reopen automatically for the next innings!
            </div>
          ) : existingForNextOver ? (
            <div className="mt-4 flex items-center gap-2.5 rounded-md border border-pitch-400/30 bg-pitch-400/10 p-3.5 text-xs text-pitch-300">
              <CheckCircle2 className="h-4 w-4 shrink-0 text-pitch-400" />
              <span>
                Your pick for <strong>Innings {innings}, Over {nextOver}</strong> is locked in:{' '}
                <strong className="font-mono text-white">{existingForNextOver.bucket}</strong>. Scoring updates automatically when the over ends.
              </span>
            </div>
          ) : (
            <div className="mt-4 grid grid-cols-1 sm:grid-cols-3 gap-2.5">
              {BUCKETS.map((b) => (
                <button
                  key={b.value}
                  type="button"
                  disabled={submitting}
                  onClick={() => void handlePredict(b.value)}
                  className="flex flex-col items-start rounded-md border border-slate-700 bg-stadium-950/70 p-3.5 text-left transition-all hover:border-pitch-400 hover:bg-stadium-800 disabled:opacity-50 focus:outline-none focus-visible:ring-2 focus-visible:ring-pitch-400"
                >
                  <span className="font-mono text-base font-extrabold text-white">{b.title}</span>
                  <span className="mt-1 text-[11px] text-slate-400">{b.subtitle}</span>
                </button>
              ))}
            </div>
          )}

          {feedback && (
            <div
              role="status"
              className={`mt-3 flex items-center gap-2 rounded border px-3 py-2 text-xs ${
                feedback.type === 'ok'
                  ? 'border-pitch-400/30 bg-pitch-400/10 text-pitch-300'
                  : 'border-rose-500/40 bg-rose-500/10 text-rose-300'
              }`}
            >
              {feedback.type === 'ok' ? <CheckCircle2 className="h-3.5 w-3.5" /> : <AlertCircle className="h-3.5 w-3.5" />}
              {feedback.text}
            </div>
          )}
        </section>

        {/* Personal Prediction History */}
        {user && (
          <section className="rounded-lg border border-slate-800 bg-stadium-900 p-4">
            <h3 className="text-xs font-bold uppercase tracking-wider text-slate-300">
              Your Prediction History
            </h3>
            {myPredictions.length === 0 ? (
              <p className="mt-3 text-xs text-slate-500">No predictions submitted for this match yet.</p>
            ) : (
              <div className="mt-3 divide-y divide-slate-800/70">
                {myPredictions.slice(0, 10).map((p) => (
                  <div key={p.id} className="flex items-center justify-between py-2 text-xs">
                    <div className="text-slate-300">
                      <span className="font-mono font-semibold text-white">
                        Inn {p.innings} · O{p.over}
                      </span>{' '}
                      · Picked <span className="font-mono text-amber-300">{p.bucket}</span>
                    </div>
                    <div className="font-mono">
                      {p.scored ? (
                        <span
                          className={`font-bold ${
                            p.points === 10
                              ? 'text-pitch-400'
                              : p.points === 3
                              ? 'text-amber-300'
                              : 'text-slate-500'
                          }`}
                        >
                          Actual {p.actualRuns} · +{p.points} pts
                        </span>
                      ) : (
                        <span className="text-slate-500">Pending</span>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>
        )}
      </div>

      {/* Embedded Live Leaderboard */}
      <div className="lg:col-span-5">
        <div className="mb-2 flex items-center justify-between">
          <h3 className="text-xs font-bold uppercase tracking-wider text-slate-300">
            Live Match Leaderboard
          </h3>
          <Link to="/leaderboard" className="text-xs font-semibold text-pitch-400 hover:underline">
            Full table →
          </Link>
        </div>
        <LeaderboardTable entries={leaderboard} currentUserId={user?.id} compact />
      </div>
    </div>
  );
}
