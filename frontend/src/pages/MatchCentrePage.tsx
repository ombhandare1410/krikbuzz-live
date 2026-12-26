import { useCallback, useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import {
  Activity,
  ListOrdered,
  Table2,
  Target,
  MessageSquare,
  Sparkles,
  RefreshCw,
} from 'lucide-react';
import { apiFetch } from '../lib/api';
import { useAuth } from '../context/AuthContext';
import { useMatchWebSocket } from '../hooks/useMatchWebSocket';
import {
  BallEvent,
  ChatMessageItem,
  InningsSummaryItem,
  LeaderboardEntry,
  MatchDetails,
  MatchScorecardResponse,
  PredictionItem,
} from '../types/match';
import { ScoreboardHeader } from '../components/ScoreboardHeader';
import { MatchPulse } from '../components/MatchPulse';
import { CommentaryFeed } from '../components/CommentaryFeed';
import { ScorecardPanel } from '../components/ScorecardPanel';
import { PredictionsPanel } from '../components/PredictionsPanel';
import { FanChatPanel } from '../components/FanChatPanel';
import { AskMatchPanel } from '../components/AskMatchPanel';

type TabKey = 'overview' | 'commentary' | 'scorecard' | 'predictions' | 'chat' | 'ask';

const TABS: Array<{ key: TabKey; label: string; icon: typeof Activity }> = [
  { key: 'overview', label: 'Overview', icon: Activity },
  { key: 'commentary', label: 'Commentary', icon: ListOrdered },
  { key: 'scorecard', label: 'Scorecard', icon: Table2 },
  { key: 'predictions', label: 'Predictions', icon: Target },
  { key: 'chat', label: 'Fan Chat', icon: MessageSquare },
  { key: 'ask', label: 'Ask the Match', icon: Sparkles },
];

export function MatchCentrePage() {
  const { id } = useParams<{ id: string }>();
  const matchId = id || 'demo';
  const { user } = useAuth();

  const [activeTab, setActiveTab] = useState<TabKey>('overview');
  const [match, setMatch] = useState<MatchDetails | null>(() => {
    try {
      const cached = localStorage.getItem(`krikbuzz_v2_cache_match_${matchId}`);
      return cached ? (JSON.parse(cached) as MatchDetails) : null;
    } catch {
      return null;
    }
  });
  const [scorecard, setScorecard] = useState<MatchScorecardResponse | null>(() => {
    try {
      const cached = localStorage.getItem(`krikbuzz_v2_cache_scorecard_${matchId}`);
      return cached ? (JSON.parse(cached) as MatchScorecardResponse) : null;
    } catch {
      return null;
    }
  });
  const [balls, setBalls] = useState<BallEvent[]>([]);
  const [chatMessages, setChatMessages] = useState<ChatMessageItem[]>([]);
  const [leaderboard, setLeaderboard] = useState<LeaderboardEntry[]>([]);
  const [myPredictions, setMyPredictions] = useState<PredictionItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [wsEnabled, setWsEnabled] = useState(false);
  const [wicketAlertsEnabled, setWicketAlertsEnabled] = useState(false);

  const refreshMatchAndScorecard = useCallback(async () => {
    try {
      const [mRes, scRes] = await Promise.all([
        apiFetch<MatchDetails>(`/api/matches/${matchId}`),
        apiFetch<MatchScorecardResponse>(`/api/matches/${matchId}/scorecard`),
      ]);
      setMatch(mRes);
      setScorecard(scRes);
      localStorage.setItem(`krikbuzz_v2_cache_match_${matchId}`, JSON.stringify(mRes));
      localStorage.setItem(`krikbuzz_v2_cache_scorecard_${matchId}`, JSON.stringify(scRes));
    } catch {
      // Keep cached offline scorecard if network is down
    }
  }, [matchId]);

  const refreshMyPredictions = useCallback(async () => {
    if (!user) return;
    try {
      const res = await apiFetch<{ predictions: PredictionItem[] }>(
        `/api/matches/${matchId}/predictions/me`
      );
      setMyPredictions(res.predictions || []);
    } catch {
      // Ignore if unauthenticated
    }
  }, [matchId, user]);

  // Initial Hydration
  const loadInitialData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [mRes, scRes, ballsRes, chatRes, lbRes] = await Promise.all([
        apiFetch<MatchDetails>(`/api/matches/${matchId}`),
        apiFetch<MatchScorecardResponse>(`/api/matches/${matchId}/scorecard`),
        apiFetch<{ balls: BallEvent[] }>(`/api/matches/${matchId}/balls?since=0&limit=120`),
        apiFetch<{ messages: ChatMessageItem[] }>(`/api/matches/${matchId}/chat`),
        apiFetch<{ leaderboard: LeaderboardEntry[] }>(`/api/matches/${matchId}/leaderboard`),
      ]);

      setMatch(mRes);
      setScorecard(scRes);
      setBalls(ballsRes.balls || []);
      setChatMessages(chatRes.messages || []);
      setLeaderboard(lbRes.leaderboard || []);

      localStorage.setItem(`krikbuzz_v2_cache_match_${matchId}`, JSON.stringify(mRes));
      localStorage.setItem(`krikbuzz_v2_cache_scorecard_${matchId}`, JSON.stringify(scRes));
      setWsEnabled(true);
    } catch (err) {
      if (!match) {
        setError(err instanceof Error ? err.message : 'Unable to load match data.');
      }
    } finally {
      setLoading(false);
    }
  }, [matchId]);

  useEffect(() => {
    void loadInitialData();
  }, [loadInitialData]);

  useEffect(() => {
    void refreshMyPredictions();
  }, [refreshMyPredictions]);

  const handleToggleWicketAlerts = async () => {
    if (wicketAlertsEnabled) {
      setWicketAlertsEnabled(false);
      return;
    }
    if (!('Notification' in window)) {
      return;
    }
    if (Notification.permission === 'granted') {
      setWicketAlertsEnabled(true);
    } else if (Notification.permission !== 'denied') {
      const perm = await Notification.requestPermission();
      if (perm === 'granted') setWicketAlertsEnabled(true);
    }
  };

  // Native WebSocket connection with automatic `?since=<lastSeq>` reconnect replay
  const initialSeq = balls.length > 0 ? balls[balls.length - 1].seq : (match?.lastSeq ?? 0);

  const { status: wsStatus, lastSeq } = useMatchWebSocket({
    matchId,
    initialSeq,
    enabled: wsEnabled,
    onBall: (ball) => {
      setBalls((prev) => {
        if (prev.some((item) => item.seq === ball.seq)) return prev;
        const next = [...prev, ball];
        return next.length > 200 ? next.slice(-200) : next;
      });

      // Immediately update live scoreboard numbers before background scorecard sync completes
      setMatch((prev) =>
        prev
          ? {
              ...prev,
              lastSeq: Math.max(prev.lastSeq, ball.seq),
              currentCycle: ball.cycleNumber,
              currentInnings: ball.innings,
              scoreboard: {
                ...prev.scoreboard,
                innings: ball.innings,
                battingTeam: ball.battingTeam,
                bowlingTeam: ball.bowlingTeam,
                runs: ball.teamRuns,
                wickets: ball.teamWickets,
                overs: ball.oversDisplay,
                legalBalls: ball.teamLegalBalls,
                runRate: ball.runRate,
                striker: ball.batterName,
                nonStriker: ball.nonStrikerName,
                bowler: ball.bowlerName,
              },
            }
          : prev
      );

      // Bonus: Browser Notification on Wicket!
      if (ball.wicket && wicketAlertsEnabled && 'Notification' in window && Notification.permission === 'granted') {
        new Notification(`WICKET! ${ball.dismissedName || ball.batterName} OUT`, {
          body: `${ball.wicketType || 'Out'} off ${ball.bowlerName} · ${ball.battingTeam} ${ball.teamRuns}/${ball.teamWickets} (${ball.oversDisplay})`,
          icon: '/icon.svg',
        });
      }

      // Sync derived Match Pulse, scorecard, and next predictable over
      void refreshMatchAndScorecard();
    },
    onCommentary: (seq, text) => {
      setBalls((prev) =>
        prev.map((b) => (b.seq === seq ? { ...b, commentary: text } : b))
      );
    },
    onChat: (msg) => {
      setChatMessages((prev) => (prev.some((m) => m.id === msg.id) ? prev : [...prev, msg]));
    },
    onLeaderboard: (updatedLeaderboard) => {
      setLeaderboard(updatedLeaderboard);
      void refreshMyPredictions();
    },
    onInningsSummary: (summary: InningsSummaryItem) => {
      setMatch((prev) => {
        if (!prev) return prev;
        const filtered = prev.inningsSummaries.filter((s) => s.innings !== summary.innings);
        return { ...prev, inningsSummaries: [...filtered, summary] };
      });
    },
  });

  if (loading && !match) {
    return (
      <main className="mx-auto max-w-7xl px-4 py-12">
        <div className="animate-pulse space-y-4">
          <div className="h-44 rounded-lg bg-stadium-900 border border-slate-800" />
          <div className="h-12 rounded-lg bg-stadium-900 border border-slate-800" />
          <div className="h-64 rounded-lg bg-stadium-900 border border-slate-800" />
        </div>
      </main>
    );
  }

  if (error && !match) {
    return (
      <main className="mx-auto max-w-xl px-4 py-16 text-center space-y-4">
        <div className="rounded-lg border border-rose-500/40 bg-rose-500/10 p-6">
          <h1 className="text-base font-bold text-rose-200">Unable to connect to Match Centre</h1>
          <p className="mt-1 text-xs text-rose-300/90">{error}</p>
          <button
            type="button"
            onClick={() => void loadInitialData()}
            className="mt-4 inline-flex items-center gap-1.5 rounded-md bg-pitch-400 px-4 py-2 text-xs font-bold text-stadium-950 hover:bg-pitch-500"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Retry
          </button>
        </div>
      </main>
    );
  }

  if (!match) return null;

  return (
    <main className="mx-auto max-w-7xl px-4 pt-4 pb-24 space-y-4">
      <ScoreboardHeader
        match={match}
        wsStatus={wsStatus}
        lastSeq={lastSeq}
        wicketAlertsEnabled={wicketAlertsEnabled}
        onToggleWicketAlerts={() => void handleToggleWicketAlerts()}
      />

      {/* Match Navigation Tabs */}
      <div
        role="tablist"
        aria-label="Match centre sections"
        className="flex gap-1.5 overflow-x-auto border-b border-slate-800 pb-2"
      >
        {TABS.map((t) => {
          const active = activeTab === t.key;
          return (
            <button
              key={t.key}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => setActiveTab(t.key)}
              className={`inline-flex shrink-0 items-center gap-1.5 rounded-md px-3.5 py-2 text-xs font-bold transition-colors focus:outline-none focus-visible:ring-2 focus-visible:ring-pitch-400 ${
                active
                  ? 'bg-pitch-400 text-stadium-950'
                  : 'border border-slate-800 bg-stadium-900 text-slate-300 hover:border-slate-700 hover:text-white'
              }`}
            >
              <t.icon className="h-3.5 w-3.5" />
              {t.label}
            </button>
          );
        })}
      </div>

      {/* Tab Content */}
      {activeTab === 'overview' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
          <div className="lg:col-span-7 space-y-4">
            <MatchPulse pulse={match.pulse} battingCode={match.scoreboard.battingCode} />
            <div>
              <div className="mb-2 flex items-center justify-between">
                <h2 className="text-xs font-bold uppercase tracking-wider text-slate-300">
                  Latest Balls & AI Commentary
                </h2>
                <button
                  type="button"
                  onClick={() => setActiveTab('commentary')}
                  className="text-xs font-semibold text-pitch-400 hover:underline"
                >
                  Full feed →
                </button>
              </div>
              <CommentaryFeed balls={balls} limit={8} />
            </div>
          </div>

          <div className="lg:col-span-5 space-y-4">
            <AskMatchPanel matchId={matchId} />
          </div>
        </div>
      )}

      {activeTab === 'commentary' && <CommentaryFeed balls={balls} />}

      {activeTab === 'scorecard' && <ScorecardPanel scorecard={scorecard} loading={loading} />}

      {activeTab === 'predictions' && (
        <PredictionsPanel
          match={match}
          myPredictions={myPredictions}
          leaderboard={leaderboard}
          onPredictionCreated={(p) => setMyPredictions((prev) => [p, ...prev])}
        />
      )}

      {activeTab === 'chat' && (
        <FanChatPanel
          matchId={matchId}
          messages={chatMessages}
          onLocalMessage={(msg) =>
            setChatMessages((prev) => (prev.some((m) => m.id === msg.id) ? prev : [...prev, msg]))
          }
        />
      )}

      {activeTab === 'ask' && <AskMatchPanel matchId={matchId} />}
    </main>
  );
}
