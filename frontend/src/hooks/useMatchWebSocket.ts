import { useEffect, useRef, useState } from 'react';
import { buildWsUrl } from '../lib/api';
import { BallEvent, ChatMessageItem, InningsSummaryItem, LeaderboardEntry } from '../types/match';

export type WsStatus = 'connecting' | 'connected' | 'reconnecting' | 'offline';

interface UseMatchWebSocketOptions {
  matchId: string;
  initialSeq: number;
  enabled: boolean;
  onBall: (ball: BallEvent) => void;
  onCommentary: (seq: number, text: string, provider: string) => void;
  onChat: (msg: ChatMessageItem) => void;
  onLeaderboard: (
    leaderboard: LeaderboardEntry[],
    scoredOver?: { innings: number; over: number; actualRuns: number; actualBucket: string }
  ) => void;
  onInningsSummary: (summary: InningsSummaryItem) => void;
}

/**
 * Resilient native WebSocket hook tracking `lastSeqRef`.
 * On every disconnect, automatically reconnects to `/ws?matchId=<id>&since=<lastSeq>`
 * so the Spring Boot hub replays every missed delivery in order before live balls resume.
 */
export function useMatchWebSocket(options: UseMatchWebSocketOptions) {
  const { matchId, initialSeq, enabled } = options;
  const [status, setStatus] = useState<WsStatus>('connecting');
  const [lastSeq, setLastSeq] = useState<number>(initialSeq);

  const lastSeqRef = useRef<number>(initialSeq);
  const callbacksRef = useRef(options);
  callbacksRef.current = options;

  useEffect(() => {
    if (initialSeq > lastSeqRef.current) {
      lastSeqRef.current = initialSeq;
      setLastSeq(initialSeq);
    }
  }, [initialSeq]);

  useEffect(() => {
    if (!enabled) return;

    let ws: WebSocket | null = null;
    let reconnectTimer: number | null = null;
    let attempt = 0;
    let disposed = false;

    const connect = () => {
      if (disposed) return;
      setStatus(attempt === 0 ? 'connecting' : 'reconnecting');

      const url = buildWsUrl(matchId, lastSeqRef.current);
      ws = new WebSocket(url);

      ws.onopen = () => {
        attempt = 0;
        setStatus('connected');
      };

      ws.onmessage = (event) => {
        try {
          const msg = JSON.parse(event.data as string);
          if (msg.type === 'ball' && typeof msg.seq === 'number') {
            // Client-side monotonic deduplication matching server high-water-mark
            if (msg.seq <= lastSeqRef.current) return;
            lastSeqRef.current = msg.seq;
            setLastSeq(msg.seq);
            callbacksRef.current.onBall(msg as BallEvent);
          } else if (msg.type === 'commentary' && typeof msg.seq === 'number') {
            callbacksRef.current.onCommentary(msg.seq, msg.text, msg.provider || 'gemini');
          } else if (msg.type === 'chat' && msg.message) {
            callbacksRef.current.onChat(msg.message as ChatMessageItem);
          } else if (msg.type === 'leaderboard' && Array.isArray(msg.leaderboard)) {
            callbacksRef.current.onLeaderboard(msg.leaderboard, msg.scoredOver);
          } else if (msg.type === 'innings_summary' && typeof msg.summary === 'string') {
            callbacksRef.current.onInningsSummary({
              innings: msg.innings,
              summary: msg.summary,
              highlights: Array.isArray(msg.highlights) ? msg.highlights : [],
            });
          }
        } catch {
          // Ignore non-JSON frames
        }
      };

      ws.onclose = () => {
        if (disposed) return;
        setStatus(navigator.onLine ? 'reconnecting' : 'offline');
        attempt += 1;
        const backoffMs = Math.min(8000, 600 * Math.pow(1.6, attempt));
        reconnectTimer = window.setTimeout(connect, backoffMs);
      };

      ws.onerror = () => {
        ws?.close();
      };
    };

    const handleOnline = () => {
      if (!disposed && (!ws || ws.readyState === WebSocket.CLOSED)) {
        if (reconnectTimer) window.clearTimeout(reconnectTimer);
        connect();
      }
    };

    const handleOffline = () => {
      setStatus('offline');
    };

    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);
    connect();

    return () => {
      disposed = true;
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
      if (reconnectTimer) window.clearTimeout(reconnectTimer);
      ws?.close();
    };
  }, [matchId, enabled]);

  return { status, lastSeq };
}
