import React, { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { Send, ShieldAlert, Clock, MessageSquare } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../context/AuthContext';
import { ChatMessageItem } from '../types/match';

interface Props {
  matchId: string;
  messages: ChatMessageItem[];
  onLocalMessage: (msg: ChatMessageItem) => void;
}

export function FanChatPanel({ matchId, messages, onLocalMessage }: Props) {
  const { user } = useAuth();
  const [text, setText] = useState('');
  const [sending, setSending] = useState(false);
  const [errorBanner, setErrorBanner] = useState<{ kind: 'moderation' | 'ratelimit' | 'error'; msg: string } | null>(null);
  const endRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages.length]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = text.trim();
    if (!trimmed || !user || sending) return;

    setSending(true);
    setErrorBanner(null);

    try {
      const res = await apiFetch<{ message: ChatMessageItem }>(`/api/matches/${matchId}/chat`, {
        method: 'POST',
        body: JSON.stringify({ text: trimmed }),
      });
      onLocalMessage(res.message);
      setText('');
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.status === 422) {
          setErrorBanner({
            kind: 'moderation',
            msg: `Blocked by AI Moderation (HTTP 422): ${err.message}`,
          });
        } else if (err.status === 429) {
          setErrorBanner({
            kind: 'ratelimit',
            msg: 'Slow down! Rate limit reached (max 5 messages per 10 seconds).',
          });
        } else {
          setErrorBanner({ kind: 'error', msg: err.message });
        }
      } else {
        setErrorBanner({ kind: 'error', msg: 'Failed to send message.' });
      }
    } finally {
      setSending(false);
    }
  };

  return (
    <section
      aria-label="Live Fan Chat"
      className="flex h-[520px] flex-col rounded-lg border border-slate-800 bg-stadium-900 overflow-hidden"
    >
      <div className="flex items-center justify-between border-b border-slate-800 bg-stadium-950/60 px-4 py-2.5">
        <div className="flex items-center gap-2">
          <MessageSquare className="h-4 w-4 text-pitch-400" />
          <h2 className="text-xs font-bold uppercase tracking-wider text-slate-200">
            Live Fan Chat
          </h2>
        </div>
        <span className="text-[11px] text-slate-500">AI Moderated · 5 msgs / 10s</span>
      </div>

      {/* Messages List */}
      <div className="flex-1 overflow-y-auto p-4 space-y-2.5">
        {messages.length === 0 ? (
          <div className="flex h-full flex-col items-center justify-center text-center text-slate-500">
            <MessageSquare className="h-6 w-6 opacity-50" />
            <p className="mt-2 text-xs">No messages yet. Start the stadium banter!</p>
          </div>
        ) : (
          messages.map((m) => {
            const mine = user?.id === m.userId;
            return (
              <div
                key={m.id}
                className={`rounded-md border px-3 py-2 text-xs ${
                  mine
                    ? 'ml-8 border-pitch-400/30 bg-pitch-400/10'
                    : 'mr-8 border-slate-800 bg-stadium-950/70'
                }`}
              >
                <div className="flex items-center justify-between gap-2">
                  <span className={`font-bold ${mine ? 'text-pitch-400' : 'text-slate-200'}`}>
                    {m.userName}
                  </span>
                  <span className="font-mono text-[10px] text-slate-500">
                    {new Date(m.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' })}
                  </span>
                </div>
                <p className="mt-1 text-slate-200 break-words">{m.text}</p>
              </div>
            );
          })
        )}
        <div ref={endRef} />
      </div>

      {/* Moderation / Rate Limit Feedback */}
      {errorBanner && (
        <div
          role="alert"
          className={`mx-3 mb-2 flex items-center gap-2 rounded border px-3 py-2 text-xs ${
            errorBanner.kind === 'moderation'
              ? 'border-rose-500/40 bg-rose-500/15 text-rose-200'
              : 'border-amber-500/40 bg-amber-500/15 text-amber-200'
          }`}
        >
          {errorBanner.kind === 'moderation' ? (
            <ShieldAlert className="h-4 w-4 shrink-0 text-rose-400" />
          ) : (
            <Clock className="h-4 w-4 shrink-0 text-amber-400" />
          )}
          <span>{errorBanner.msg}</span>
        </div>
      )}

      {/* Composer */}
      <div className="border-t border-slate-800 bg-stadium-950/80 p-3">
        {user ? (
          <form onSubmit={handleSubmit} className="flex gap-2">
            <label htmlFor="fan-chat-input" className="sr-only">
              Write a fan chat message
            </label>
            <input
              id="fan-chat-input"
              type="text"
              value={text}
              onChange={(e) => setText(e.target.value)}
              maxLength={400}
              placeholder="Cheer your team or react to the ball..."
              className="flex-1 rounded-md border border-slate-700 bg-stadium-900 px-3 py-2 text-sm text-white placeholder-slate-500 focus:border-pitch-400 focus:outline-none"
            />
            <button
              type="submit"
              disabled={sending || !text.trim()}
              className="inline-flex items-center gap-1.5 rounded-md bg-pitch-400 px-4 py-2 text-xs font-bold text-stadium-950 hover:bg-pitch-500 disabled:opacity-50 transition-colors"
            >
              <Send className="h-3.5 w-3.5" />
              Send
            </button>
          </form>
        ) : (
          <div className="flex items-center justify-between text-xs text-slate-400">
            <span>Log in to join the live fan chat.</span>
            <Link
              to="/login"
              className="rounded bg-pitch-400 px-3 py-1.5 font-bold text-stadium-950 hover:bg-pitch-500"
            >
              Log in
            </Link>
          </div>
        )}
      </div>
    </section>
  );
}
