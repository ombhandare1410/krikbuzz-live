import { Bell, BellOff, Wifi, WifiOff, RefreshCw, Sparkles } from 'lucide-react';
import { MatchDetails } from '../types/match';
import { WsStatus } from '../hooks/useMatchWebSocket';

interface Props {
  match: MatchDetails;
  wsStatus: WsStatus;
  lastSeq: number;
  wicketAlertsEnabled: boolean;
  onToggleWicketAlerts: () => void;
}

export function ScoreboardHeader({
  match,
  wsStatus,
  lastSeq,
  wicketAlertsEnabled,
  onToggleWicketAlerts,
}: Props) {
  const sb = match.scoreboard;

  const statusBadge = () => {
    if (wsStatus === 'connected') {
      return (
        <span className="inline-flex items-center gap-1.5 rounded border border-pitch-400/30 bg-pitch-400/10 px-2 py-0.5 text-[11px] font-bold uppercase tracking-wider text-pitch-400">
          <span className="h-1.5 w-1.5 rounded-full bg-pitch-400 animate-live-beacon" />
          Live · seq #{lastSeq}
        </span>
      );
    }
    if (wsStatus === 'reconnecting' || wsStatus === 'connecting') {
      return (
        <span className="inline-flex items-center gap-1.5 rounded border border-amber-400/30 bg-amber-400/10 px-2 py-0.5 text-[11px] font-bold uppercase tracking-wider text-amber-300">
          <RefreshCw className="h-3 w-3 animate-spin" />
          {wsStatus === 'connecting' ? 'Connecting' : 'Reconnecting & Replaying'}
        </span>
      );
    }
    return (
      <span className="inline-flex items-center gap-1.5 rounded border border-rose-500/30 bg-rose-500/10 px-2 py-0.5 text-[11px] font-bold uppercase tracking-wider text-rose-300">
        <WifiOff className="h-3 w-3" />
        Offline (Cached Scorecard)
      </span>
    );
  };

  return (
    <section
      aria-label="Live Match Scoreboard"
      className="rounded-lg border border-slate-800 bg-stadium-900 overflow-hidden"
    >
      {/* Top Match Meta Strip */}
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-800/90 bg-stadium-950/60 px-4 py-2.5">
        <div className="flex flex-wrap items-center gap-2 text-xs text-slate-400">
          <span className="font-bold text-slate-200">{match.format}</span>
          <span>•</span>
          <span>{match.venue}</span>
          <span>•</span>
          <span className="font-mono text-[11px] text-slate-500">
            Cycle #{match.currentCycle} · Innings {sb.innings}
          </span>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onToggleWicketAlerts}
            aria-pressed={wicketAlertsEnabled}
            title="Toggle browser push notifications on wickets"
            className={`inline-flex items-center gap-1 rounded border px-2 py-0.5 text-[11px] font-semibold transition-colors ${
              wicketAlertsEnabled
                ? 'border-rose-500/40 bg-rose-500/15 text-rose-300'
                : 'border-slate-700 bg-stadium-800 text-slate-400 hover:text-slate-200'
            }`}
          >
            {wicketAlertsEnabled ? <Bell className="h-3 w-3" /> : <BellOff className="h-3 w-3" />}
            Wicket Alerts
          </button>
          {statusBadge()}
        </div>
      </div>

      {/* Main Scoreboard Body */}
      <div className="p-4 sm:p-5">
        <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
          <div>
            <div className="flex items-center gap-2.5">
              <span className="inline-flex h-8 w-11 items-center justify-center rounded border border-slate-700 bg-stadium-800 font-mono text-xs font-extrabold tracking-wider text-white">
                {sb.battingCode}
              </span>
              <div>
                <h1 className="text-base sm:text-lg font-bold tracking-tight text-white">
                  {sb.battingTeam}
                </h1>
                <p className="text-xs text-slate-400">vs {sb.bowlingTeam}</p>
              </div>
            </div>

            <div className="mt-3 flex flex-wrap items-baseline gap-3">
              <span className="font-mono text-4xl sm:text-5xl font-black tracking-tight text-white tabular-nums">
                {sb.runs}/{sb.wickets}
              </span>
              <span className="font-mono text-base sm:text-lg font-semibold text-slate-300 tabular-nums">
                ({sb.overs} / {sb.maxOvers} ov)
              </span>
            </div>
          </div>

          {/* Key Rate Metrics */}
          <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5 md:min-w-[300px]">
            <div className="rounded border border-slate-800 bg-stadium-950/70 px-3 py-2">
              <div className="text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                Current RR
              </div>
              <div className="mt-0.5 font-mono text-lg font-bold text-pitch-400 tabular-nums">
                {sb.runRate.toFixed(2)}
              </div>
            </div>

            <div className="rounded border border-slate-800 bg-stadium-950/70 px-3 py-2">
              <div className="text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                Partnership
              </div>
              <div className="mt-0.5 font-mono text-lg font-bold text-white tabular-nums">
                {sb.partnership.runs}
                <span className="text-xs font-normal text-slate-400"> ({sb.partnership.balls}b)</span>
              </div>
            </div>

            {sb.target !== null ? (
              <div className="col-span-2 sm:col-span-1 rounded border border-amber-500/30 bg-amber-500/10 px-3 py-2">
                <div className="text-[10px] font-semibold uppercase tracking-wider text-amber-300">
                  Target {sb.target}
                </div>
                <div className="mt-0.5 font-mono text-sm font-bold text-amber-200 tabular-nums">
                  Need {sb.runsNeeded} ({sb.ballsRemaining}b)
                  {sb.requiredRunRate !== null && (
                    <span className="block text-[11px] font-normal text-amber-300/90">
                      RRR {sb.requiredRunRate.toFixed(2)}
                    </span>
                  )}
                </div>
              </div>
            ) : (
              <div className="col-span-2 sm:col-span-1 rounded border border-slate-800 bg-stadium-950/70 px-3 py-2">
                <div className="text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                  Extras
                </div>
                <div className="mt-0.5 font-mono text-lg font-bold text-slate-200 tabular-nums">
                  {sb.extras}
                </div>
              </div>
            )}
          </div>
        </div>

        {/* Crease Strip: Batters & Current Bowler */}
        <div className="mt-4 grid grid-cols-1 sm:grid-cols-3 gap-2 border-t border-slate-800/80 pt-3 text-xs">
          <div className="flex items-center justify-between rounded bg-stadium-950/50 px-3 py-2 border border-slate-800/70">
            <span className="text-slate-400">On Strike</span>
            <span className="font-semibold text-white">
              {sb.striker || '—'} <span className="text-pitch-400">*</span>
            </span>
          </div>
          <div className="flex items-center justify-between rounded bg-stadium-950/50 px-3 py-2 border border-slate-800/70">
            <span className="text-slate-400">Non-Striker</span>
            <span className="font-medium text-slate-200">{sb.nonStriker || '—'}</span>
          </div>
          <div className="flex items-center justify-between rounded bg-stadium-950/50 px-3 py-2 border border-slate-800/70">
            <span className="text-slate-400">Bowling</span>
            <span className="font-semibold text-amber-300">{sb.bowler || '—'}</span>
          </div>
        </div>

        {/* Result or G2 AI Innings Summary Banner */}
        {match.resultText && (
          <div className="mt-3 rounded border border-pitch-400/40 bg-pitch-400/10 px-3 py-2 text-xs font-bold text-pitch-400">
            {match.resultText}
          </div>
        )}

        {match.inningsSummaries && match.inningsSummaries.length > 0 && (
          <div className="mt-3 rounded border border-slate-700/80 bg-stadium-950/80 p-3">
            <div className="flex items-center gap-1.5 text-[11px] font-bold uppercase tracking-wider text-amber-400">
              <Sparkles className="h-3.5 w-3.5" />
              AI Innings {match.inningsSummaries[match.inningsSummaries.length - 1].innings} Summary
            </div>
            <p className="mt-1 text-xs text-slate-200">
              {match.inningsSummaries[match.inningsSummaries.length - 1].summary}
            </p>
            <ul className="mt-2 grid grid-cols-1 sm:grid-cols-3 gap-1.5">
              {match.inningsSummaries[match.inningsSummaries.length - 1].highlights.map((h, i) => (
                <li
                  key={i}
                  className="rounded border border-slate-800 bg-stadium-900 px-2.5 py-1.5 text-[11px] text-slate-300"
                >
                  {h}
                </li>
              ))}
            </ul>
          </div>
        )}

        <div className="sr-only" aria-live="polite">
          {sb.battingTeam} {sb.runs} for {sb.wickets} in {sb.overs} overs. WebSocket status {wsStatus}.
          <Wifi className="inline h-3 w-3" />
        </div>
      </div>
    </section>
  );
}
