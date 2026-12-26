import { Trophy, Flame } from 'lucide-react';
import { LeaderboardEntry } from '../types/match';

interface Props {
  entries: LeaderboardEntry[];
  currentUserId?: string;
  compact?: boolean;
}

export function LeaderboardTable({ entries, currentUserId, compact = false }: Props) {
  const rows = compact ? entries.slice(0, 8) : entries;

  if (rows.length === 0) {
    return (
      <div className="rounded-lg border border-slate-800 bg-stadium-900 p-6 text-center">
        <Trophy className="mx-auto h-6 w-6 text-amber-400/70" />
        <p className="mt-2 text-sm font-medium text-slate-300">No scored predictions yet</p>
        <p className="mt-1 text-xs text-slate-500">
          Predict the next over to claim #1 on the live leaderboard when the over finishes.
        </p>
      </div>
    );
  }

  return (
    <div className="overflow-hidden rounded-lg border border-slate-800 bg-stadium-900">
      <div className="overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead className="border-b border-slate-800 bg-stadium-950/60 text-[11px] uppercase tracking-wider text-slate-400">
            <tr>
              <th className="px-4 py-2.5">Rank</th>
              <th className="px-3 py-2.5">Fan</th>
              <th className="px-2 py-2.5 text-right">Points</th>
              <th className="px-2 py-2.5 text-right">Exact</th>
              <th className="px-2 py-2.5 text-right">Acc</th>
              {!compact && <th className="px-4 py-2.5 text-right">Recent Form</th>}
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/60">
            {rows.map((row) => {
              const isMe = currentUserId && row.userId === currentUserId;
              return (
                <tr
                  key={row.userId}
                  className={isMe ? 'bg-pitch-400/10' : 'hover:bg-stadium-800/40'}
                >
                  <td className="px-4 py-2.5 font-mono font-bold tabular-nums">
                    <span
                      className={
                        row.rank === 1
                          ? 'text-amber-400'
                          : row.rank === 2
                          ? 'text-slate-200'
                          : row.rank === 3
                          ? 'text-amber-600'
                          : 'text-slate-400'
                      }
                    >
                      #{row.rank}
                    </span>
                  </td>
                  <td className="px-3 py-2.5">
                    <div className="flex items-center gap-1.5 font-semibold text-white">
                      <span>{row.name}</span>
                      {isMe && (
                        <span className="rounded bg-pitch-400/20 px-1.5 py-0.5 text-[10px] font-bold text-pitch-400">
                          YOU
                        </span>
                      )}
                      {row.streak >= 2 && (
                        <span
                          title={`${row.streak} exact streak`}
                          className="inline-flex items-center gap-0.5 text-[10px] font-bold text-amber-400"
                        >
                          <Flame className="h-3 w-3" />
                          {row.streak}
                        </span>
                      )}
                    </div>
                  </td>
                  <td className="px-2 py-2.5 text-right font-mono font-extrabold text-pitch-400 tabular-nums">
                    {row.totalPoints}
                  </td>
                  <td className="px-2 py-2.5 text-right font-mono text-slate-300 tabular-nums">
                    {row.correctPredictions}/{row.totalPredictions}
                  </td>
                  <td className="px-2 py-2.5 text-right font-mono text-slate-300 tabular-nums">
                    {row.accuracy.toFixed(0)}%
                  </td>
                  {!compact && (
                    <td className="px-4 py-2.5 text-right">
                      <div className="inline-flex items-center gap-1">
                        {row.recentPoints.map((pt, idx) => (
                          <span
                            key={idx}
                            className={`inline-flex h-5 min-w-[22px] items-center justify-center rounded px-1 font-mono text-[10px] font-bold ${
                              pt === 10
                                ? 'bg-pitch-400 text-stadium-950'
                                : pt === 3
                                ? 'bg-amber-400/20 text-amber-300'
                                : 'bg-stadium-800 text-slate-500'
                            }`}
                          >
                            +{pt}
                          </span>
                        ))}
                      </div>
                    </td>
                  )}
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}
