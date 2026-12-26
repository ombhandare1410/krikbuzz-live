import { Activity, Flame, Zap } from 'lucide-react';
import { MatchPulseData } from '../types/match';

interface Props {
  pulse: MatchPulseData;
  battingCode: string;
}

export function MatchPulse({ pulse, battingCode }: Props) {
  const maxOverRuns = Math.max(12, ...pulse.overTimeline.map((o) => o.runs));

  const labelTone =
    pulse.momentumLabel === 'Surging' || pulse.momentumLabel === 'Batting Edge'
      ? 'text-pitch-400 bg-pitch-400/10 border-pitch-400/30'
      : pulse.momentumLabel === 'Wicket Storm' || pulse.momentumLabel === 'Bowling Pressure'
      ? 'text-rose-400 bg-rose-500/10 border-rose-500/30'
      : 'text-amber-400 bg-amber-500/10 border-amber-500/30';

  return (
    <section
      aria-label="Match Pulse Momentum"
      className="rounded-lg border border-slate-800 bg-stadium-900 p-4"
    >
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-800/80 pb-3">
        <div className="flex items-center gap-2">
          <Activity className="h-4 w-4 text-pitch-400" />
          <h2 className="text-xs font-bold uppercase tracking-widest text-slate-100">
            Match Pulse
          </h2>
          <span className="text-[11px] text-slate-500">12-ball real telemetry</span>
        </div>
        <div className="flex items-center gap-2">
          <span className={`inline-flex items-center gap-1 rounded border px-2 py-0.5 text-[11px] font-bold ${labelTone}`}>
            <Flame className="h-3 w-3" />
            {pulse.momentumLabel}
          </span>
          <span className="font-mono text-sm font-bold text-white tabular-nums">
            {pulse.momentumScore}
            <span className="text-xs text-slate-500">/100</span>
          </span>
        </div>
      </div>

      {/* Momentum Bar */}
      <div className="mt-3">
        <div className="mb-1 flex justify-between text-[11px] text-slate-400">
          <span>Bowling Grip</span>
          <span className="font-semibold text-slate-200">{battingCode} Momentum</span>
        </div>
        <div
          role="progressbar"
          aria-valuenow={pulse.momentumScore}
          aria-valuemin={0}
          aria-valuemax={100}
          aria-label="Batting momentum score"
          className="h-2 w-full overflow-hidden rounded-full bg-stadium-800"
        >
          <div
            className="h-full rounded-full transition-all duration-500"
            style={{
              width: `${pulse.momentumScore}%`,
              backgroundColor:
                pulse.momentumScore >= 58
                  ? '#a3e635'
                  : pulse.momentumScore <= 38
                  ? '#f43f5e'
                  : '#f59e0b',
            }}
          />
        </div>
      </div>

      {/* Telemetry Strip */}
      <div className="mt-3 grid grid-cols-3 gap-2 text-center">
        <div className="rounded border border-slate-800/80 bg-stadium-950/60 px-2 py-2">
          <div className="text-[10px] uppercase tracking-wider text-slate-400">Last 12 Balls</div>
          <div className="mt-0.5 font-mono text-sm font-bold text-white tabular-nums">
            {pulse.recentRuns}/{pulse.recentWickets}
          </div>
        </div>
        <div className="rounded border border-slate-800/80 bg-stadium-950/60 px-2 py-2">
          <div className="text-[10px] uppercase tracking-wider text-slate-400">Recent RR</div>
          <div className="mt-0.5 font-mono text-sm font-bold text-pitch-400 tabular-nums">
            {pulse.recentRunRate.toFixed(2)}
          </div>
        </div>
        <div className="rounded border border-slate-800/80 bg-stadium-950/60 px-2 py-2">
          <div className="text-[10px] uppercase tracking-wider text-slate-400">Boundaries</div>
          <div className="mt-0.5 font-mono text-sm font-bold text-amber-400 tabular-nums">
            {pulse.recentBoundaries}
          </div>
        </div>
      </div>

      {/* Over-by-over Performance Chart */}
      {pulse.overTimeline.length > 0 && (
        <div className="mt-4">
          <div className="mb-1.5 flex items-center justify-between text-[11px] text-slate-400">
            <span>Recent Overs</span>
            <span className="inline-flex items-center gap-1 text-slate-500">
              <Zap className="h-3 w-3 text-rose-400" /> Red dot = wicket
            </span>
          </div>
          <div className="flex h-24 items-end gap-2 rounded border border-slate-800/70 bg-stadium-950/70 px-3 pt-4 pb-2">
            {pulse.overTimeline.map((ov) => {
              const heightPct = Math.max(12, Math.round((ov.runs / maxOverRuns) * 100));
              return (
                <div
                  key={`${ov.innings}-${ov.over}`}
                  className="flex h-full flex-1 flex-col items-center justify-end"
                >
                  <div className="mb-1 flex items-center gap-0.5">
                    <span className="font-mono text-[10px] font-bold text-slate-300 tabular-nums">
                      {ov.runs}
                    </span>
                    {ov.wickets > 0 && (
                      <span
                        title={`${ov.wickets} wicket(s)`}
                        className="h-1.5 w-1.5 rounded-full bg-rose-500"
                      />
                    )}
                  </div>
                  <div
                    className={`w-full max-w-[28px] rounded-t transition-all duration-300 ${
                      ov.wickets > 0
                        ? 'bg-rose-500/80'
                        : ov.runs >= 11
                        ? 'bg-pitch-400'
                        : ov.runs >= 6
                        ? 'bg-amber-400/85'
                        : 'bg-slate-600'
                    }`}
                    style={{ height: `${heightPct}%` }}
                  />
                  <span className="mt-1 font-mono text-[10px] text-slate-500">O{ov.over}</span>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Recent Balls Ribbon */}
      {pulse.recentBalls.length > 0 && (
        <div className="mt-3 flex flex-wrap items-center gap-1.5" aria-label="Recent deliveries">
          {pulse.recentBalls.map((rb) => {
            const pillClass = rb.wicket
              ? 'bg-rose-500 text-white border-rose-400'
              : rb.label === '6'
              ? 'bg-pitch-400 text-stadium-950 border-pitch-400'
              : rb.label === '4'
              ? 'bg-amber-400 text-stadium-950 border-amber-400'
              : rb.extraType !== 'NONE'
              ? 'bg-sky-500/20 text-sky-300 border-sky-500/40'
              : 'bg-stadium-800 text-slate-200 border-slate-700';

            return (
              <span
                key={rb.seq}
                title={`Over ${rb.overBall} (seq #${rb.seq})`}
                className={`inline-flex h-7 min-w-[28px] items-center justify-center rounded border px-1.5 font-mono text-xs font-bold tabular-nums ${pillClass}`}
              >
                {rb.label}
              </span>
            );
          })}
        </div>
      )}
    </section>
  );
}
