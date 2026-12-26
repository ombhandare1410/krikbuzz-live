import { Sparkles } from 'lucide-react';
import { BallEvent } from '../types/match';

interface Props {
  balls: BallEvent[];
  limit?: number;
}

function getBallBadge(b: BallEvent): { text: string; cls: string } {
  if (b.wicket) return { text: 'W', cls: 'bg-rose-500 text-white border-rose-400' };
  if (b.extraType === 'WIDE') return { text: b.runs > 1 ? `${b.runs}Wd` : 'Wd', cls: 'bg-sky-500/20 text-sky-300 border-sky-500/40' };
  if (b.extraType === 'NO_BALL') return { text: b.runs > 1 ? `${b.runs}Nb` : 'Nb', cls: 'bg-sky-500/20 text-sky-300 border-sky-500/40' };
  if (b.extraType === 'BYE') return { text: `${b.runs}B`, cls: 'bg-slate-700 text-slate-200 border-slate-600' };
  if (b.extraType === 'LEG_BYE') return { text: `${b.runs}Lb`, cls: 'bg-slate-700 text-slate-200 border-slate-600' };
  if (b.batsmanRuns === 6) return { text: '6', cls: 'bg-pitch-400 text-stadium-950 border-pitch-400' };
  if (b.batsmanRuns === 4) return { text: '4', cls: 'bg-amber-400 text-stadium-950 border-amber-400' };
  return { text: String(b.runs), cls: 'bg-stadium-800 text-slate-200 border-slate-700' };
}

export function CommentaryFeed({ balls, limit }: Props) {
  const ordered = [...balls].reverse();
  const visible = limit ? ordered.slice(0, limit) : ordered;

  if (visible.length === 0) {
    return (
      <div className="rounded-lg border border-slate-800 bg-stadium-900 p-8 text-center">
        <p className="text-sm font-medium text-slate-300">Waiting for the next delivery...</p>
        <p className="mt-1 text-xs text-slate-500">
          Ball-by-ball updates and AI commentary stream here automatically.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-2.5" aria-label="Ball by ball commentary">
      {visible.map((b) => {
        const badge = getBallBadge(b);
        return (
          <article
            key={b.seq}
            className={`rounded-lg border p-3.5 transition-colors ${
              b.wicket
                ? 'border-rose-500/40 bg-rose-950/20'
                : b.batsmanRuns >= 4
                ? 'border-amber-500/30 bg-stadium-900'
                : 'border-slate-800 bg-stadium-900'
            }`}
          >
            <div className="flex items-start gap-3">
              <div className="flex flex-col items-center gap-1 pt-0.5">
                <span className="font-mono text-xs font-bold text-slate-300 tabular-nums">
                  {b.over - 1}.{b.ball}
                </span>
                <span
                  className={`inline-flex h-7 min-w-[30px] items-center justify-center rounded border px-1.5 font-mono text-xs font-extrabold ${badge.cls}`}
                >
                  {badge.text}
                </span>
              </div>

              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                  <span className="font-semibold text-white">
                    {b.bowlerName} <span className="font-normal text-slate-400">to</span> {b.batterName}
                  </span>
                  <span className="font-mono text-[11px] text-slate-400 tabular-nums">
                    {b.teamRuns}/{b.teamWickets} · seq #{b.seq}
                  </span>
                </div>

                {b.commentary ? (
                  <p className="mt-1.5 text-sm leading-relaxed text-slate-200">{b.commentary}</p>
                ) : (
                  <p className="mt-1.5 inline-flex items-center gap-1.5 text-xs italic text-slate-500">
                    <Sparkles className="h-3 w-3 text-pitch-400 animate-pulse" />
                    Generating AI commentary...
                  </p>
                )}
              </div>
            </div>
          </article>
        );
      })}
    </div>
  );
}
