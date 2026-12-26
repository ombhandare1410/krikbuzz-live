import { useState } from 'react';
import { MatchScorecardResponse } from '../types/match';

interface Props {
  scorecard: MatchScorecardResponse | null;
  loading: boolean;
}

export function ScorecardPanel({ scorecard, loading }: Props) {
  const [selectedInningsIdx, setSelectedInningsIdx] = useState<number>(0);

  if (loading && !scorecard) {
    return (
      <div className="rounded-lg border border-slate-800 bg-stadium-900 p-6 text-center text-sm text-slate-400">
        Loading scorecard...
      </div>
    );
  }

  if (!scorecard || scorecard.innings.length === 0) {
    return (
      <div className="rounded-lg border border-slate-800 bg-stadium-900 p-8 text-center text-sm text-slate-400">
        Scorecard will populate as soon as the first ball is bowled.
      </div>
    );
  }

  const safeIdx = Math.min(selectedInningsIdx, scorecard.innings.length - 1);
  const inn = scorecard.innings[safeIdx];

  return (
    <div className="space-y-4">
      {scorecard.innings.length > 1 && (
        <div className="flex gap-2" role="tablist" aria-label="Innings selector">
          {scorecard.innings.map((item, idx) => (
            <button
              key={item.inningsNumber}
              type="button"
              role="tab"
              aria-selected={safeIdx === idx}
              onClick={() => setSelectedInningsIdx(idx)}
              className={`rounded-md border px-3 py-1.5 text-xs font-bold transition-colors ${
                safeIdx === idx
                  ? 'border-pitch-400 bg-pitch-400/15 text-pitch-400'
                  : 'border-slate-800 bg-stadium-900 text-slate-400 hover:text-white'
              }`}
            >
              Innings {item.inningsNumber}: {item.battingCode} ({item.totalRuns}/{item.wickets})
            </button>
          ))}
        </div>
      )}

      {/* Batting Table */}
      <div className="overflow-hidden rounded-lg border border-slate-800 bg-stadium-900">
        <div className="flex items-center justify-between border-b border-slate-800 bg-stadium-950/60 px-4 py-2.5">
          <h3 className="text-xs font-bold uppercase tracking-wider text-slate-200">
            {inn.battingTeam} — Batting
          </h3>
          <span className="font-mono text-xs font-bold text-pitch-400 tabular-nums">
            {inn.totalRuns}/{inn.wickets} ({inn.overs} ov · RR {inn.runRate.toFixed(2)})
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-slate-800/80 text-[11px] uppercase tracking-wider text-slate-400">
              <tr>
                <th className="px-4 py-2.5">Batter</th>
                <th className="px-2 py-2.5 text-right">R</th>
                <th className="px-2 py-2.5 text-right">B</th>
                <th className="px-2 py-2.5 text-right">4s</th>
                <th className="px-2 py-2.5 text-right">6s</th>
                <th className="px-4 py-2.5 text-right">SR</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60">
              {inn.batters.length === 0 ? (
                <tr>
                  <td colSpan={6} className="px-4 py-6 text-center text-slate-500">
                    No batters recorded yet.
                  </td>
                </tr>
              ) : (
                inn.batters.map((b) => (
                  <tr key={b.name} className="hover:bg-stadium-800/40">
                    <td className="px-4 py-2.5">
                      <div className="font-semibold text-white">
                        {b.name} {!b.isOut && <span className="text-pitch-400">*</span>}
                      </div>
                      <div className="text-[11px] text-slate-400">
                        {b.isOut ? b.dismissal : 'not out'}
                      </div>
                    </td>
                    <td className="px-2 py-2.5 text-right font-mono font-bold text-white tabular-nums">
                      {b.runs}
                    </td>
                    <td className="px-2 py-2.5 text-right font-mono text-slate-300 tabular-nums">
                      {b.balls}
                    </td>
                    <td className="px-2 py-2.5 text-right font-mono text-amber-300 tabular-nums">
                      {b.fours}
                    </td>
                    <td className="px-2 py-2.5 text-right font-mono text-pitch-400 tabular-nums">
                      {b.sixes}
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono text-slate-300 tabular-nums">
                      {b.strikeRate.toFixed(1)}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-slate-800 bg-stadium-950/50 px-4 py-2 text-xs text-slate-400">
          <span>
            Extras: <strong className="text-white">{inn.extras.total}</strong> (Wd {inn.extras.wides}, Nb {inn.extras.noBalls}, B {inn.extras.byes}, Lb {inn.extras.legByes})
          </span>
          <span>
            Partnership: <strong className="text-white">{inn.currentPartnership.runs}</strong> ({inn.currentPartnership.balls}b)
          </span>
        </div>
      </div>

      {/* Bowling Table */}
      <div className="overflow-hidden rounded-lg border border-slate-800 bg-stadium-900">
        <div className="border-b border-slate-800 bg-stadium-950/60 px-4 py-2.5">
          <h3 className="text-xs font-bold uppercase tracking-wider text-slate-200">Bowling</h3>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-slate-800/80 text-[11px] uppercase tracking-wider text-slate-400">
              <tr>
                <th className="px-4 py-2.5">Bowler</th>
                <th className="px-2 py-2.5 text-right">O</th>
                <th className="px-2 py-2.5 text-right">R</th>
                <th className="px-2 py-2.5 text-right">W</th>
                <th className="px-2 py-2.5 text-right">Wd/Nb</th>
                <th className="px-4 py-2.5 text-right">Econ</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60">
              {inn.bowlers.length === 0 ? (
                <tr>
                  <td colSpan={6} className="px-4 py-6 text-center text-slate-500">
                    No bowlers recorded yet.
                  </td>
                </tr>
              ) : (
                inn.bowlers.map((bw) => (
                  <tr key={bw.name} className="hover:bg-stadium-800/40">
                    <td className="px-4 py-2.5 font-semibold text-white">{bw.name}</td>
                    <td className="px-2 py-2.5 text-right font-mono text-slate-300 tabular-nums">{bw.overs}</td>
                    <td className="px-2 py-2.5 text-right font-mono text-slate-300 tabular-nums">{bw.runsConceded}</td>
                    <td className="px-2 py-2.5 text-right font-mono font-bold text-rose-400 tabular-nums">{bw.wickets}</td>
                    <td className="px-2 py-2.5 text-right font-mono text-slate-400 tabular-nums">
                      {bw.wides}/{bw.noBalls}
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono text-pitch-400 tabular-nums">
                      {bw.economy.toFixed(2)}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
