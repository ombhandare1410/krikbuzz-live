import React, { useState } from 'react';
import { Sparkles, Send, Mic, MicOff, Database } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';

interface Props {
  matchId: string;
}

interface QaTurn {
  id: number;
  question: string;
  answer: string;
  provider: string;
  snapshotSeq: number;
}

const SUGGESTIONS = [
  'Who is the top scorer?',
  'How many runs has India scored?',
  'What is the current run rate?',
  'How many wickets have fallen?',
  'What happened on the last ball?',
  'How many runs did the last over produce?',
  'Who is the current bowler?',
];

export function AskMatchPanel({ matchId }: Props) {
  const [question, setQuestion] = useState('');
  const [loading, setLoading] = useState(false);
  const [listening, setListening] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [history, setHistory] = useState<QaTurn[]>([]);

  const submitQuestion = async (q: string) => {
    const trimmed = q.trim();
    if (!trimmed || loading) return;

    setLoading(true);
    setError(null);
    try {
      const res = await apiFetch<{ answer: string; provider: string; snapshotSeq: number }>(
        `/api/matches/${matchId}/ask`,
        {
          method: 'POST',
          body: JSON.stringify({ question: trimmed }),
        }
      );
      setHistory((prev) => [
        {
          id: Date.now(),
          question: trimmed,
          answer: res.answer,
          provider: res.provider,
          snapshotSeq: res.snapshotSeq,
        },
        ...prev,
      ]);
      setQuestion('');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to answer right now.');
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    void submitQuestion(question);
  };

  // Bonus Feature: Voice "Ask the Match" using browser Web Speech API
  const handleVoiceAsk = () => {
    const SpeechRecognitionCtor =
      (window as unknown as Record<string, unknown>).SpeechRecognition ||
      (window as unknown as Record<string, unknown>).webkitSpeechRecognition;

    if (!SpeechRecognitionCtor) {
      setError('Voice input is not supported in this browser. Try Chrome or Edge.');
      return;
    }

    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    const recognition = new (SpeechRecognitionCtor as any)();
    recognition.lang = 'en-IN';
    recognition.interimResults = false;
    recognition.maxAlternatives = 1;

    setListening(true);
    setError(null);

    recognition.onresult = (event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => {
      const spoken = event.results[0]?.[0]?.transcript || '';
      setListening(false);
      if (spoken) {
        setQuestion(spoken);
        void submitQuestion(spoken);
      }
    };
    recognition.onerror = () => {
      setListening(false);
      setError('Could not capture voice input. Please try again or type your question.');
    };
    recognition.onend = () => {
      setListening(false);
    };

    recognition.start();
  };

  return (
    <section
      aria-label="Ask the Match AI Analyst"
      className="rounded-lg border border-slate-800 bg-stadium-900 p-4 sm:p-5 space-y-4"
    >
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-800 pb-3">
        <div className="flex items-center gap-2">
          <Sparkles className="h-4 w-4 text-pitch-400" />
          <h2 className="text-sm font-bold text-white">Ask the Match</h2>
        </div>
        <span className="inline-flex items-center gap-1 rounded border border-slate-700 bg-stadium-950 px-2 py-0.5 text-[11px] text-slate-400">
          <Database className="h-3 w-3 text-pitch-400" />
          100% MySQL Fact-Grounded · Zero Hallucination
        </span>
      </div>

      {/* Quick Prompts */}
      <div className="flex flex-wrap gap-1.5">
        {SUGGESTIONS.map((s) => (
          <button
            key={s}
            type="button"
            disabled={loading}
            onClick={() => void submitQuestion(s)}
            className="rounded-full border border-slate-700 bg-stadium-950/70 px-3 py-1 text-xs text-slate-300 hover:border-pitch-400 hover:text-pitch-400 transition-colors disabled:opacity-50"
          >
            {s}
          </button>
        ))}
      </div>

      {/* Question Input + Voice Button */}
      <form onSubmit={handleSubmit} className="flex gap-2">
        <label htmlFor="ask-match-input" className="sr-only">
          Ask a question about the live match
        </label>
        <input
          id="ask-match-input"
          type="text"
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          maxLength={300}
          placeholder="Ask anything about live stats, batters, bowlers, or overs..."
          className="flex-1 rounded-md border border-slate-700 bg-stadium-950 px-3 py-2 text-sm text-white placeholder-slate-500 focus:border-pitch-400 focus:outline-none"
        />
        <button
          type="button"
          onClick={handleVoiceAsk}
          aria-label="Voice Ask the Match"
          title="Ask using your voice"
          className={`inline-flex items-center justify-center rounded-md border px-3 py-2 transition-colors ${
            listening
              ? 'border-rose-400 bg-rose-500/20 text-rose-300 animate-pulse'
              : 'border-slate-700 bg-stadium-800 text-slate-300 hover:text-white'
          }`}
        >
          {listening ? <MicOff className="h-4 w-4" /> : <Mic className="h-4 w-4" />}
        </button>
        <button
          type="submit"
          disabled={loading || question.trim().length < 2}
          className="inline-flex items-center gap-1.5 rounded-md bg-pitch-400 px-4 py-2 text-xs font-bold text-stadium-950 hover:bg-pitch-500 disabled:opacity-50 transition-colors"
        >
          <Send className="h-3.5 w-3.5" />
          {loading ? 'Checking DB...' : 'Ask'}
        </button>
      </form>

      {error && (
        <div role="alert" className="rounded border border-rose-500/40 bg-rose-500/10 px-3 py-2 text-xs text-rose-300">
          {error}
        </div>
      )}

      {/* Q&A History */}
      <div className="space-y-3">
        {history.length === 0 ? (
          <p className="py-4 text-center text-xs text-slate-500">
            Try asking a live stat question above—or test the guardrail by asking for weather or ball speed!
          </p>
        ) : (
          history.map((item) => (
            <div key={item.id} className="rounded-md border border-slate-800 bg-stadium-950/70 p-3.5 space-y-2">
              <div className="text-xs font-semibold text-slate-400">Q: {item.question}</div>
              <p className="text-sm text-white leading-relaxed">{item.answer}</p>
              <div className="flex items-center gap-2 text-[10px] font-mono text-slate-500">
                <span>Source: {item.provider}</span>
                <span>•</span>
                <span>Grounded at seq #{item.snapshotSeq}</span>
              </div>
            </div>
          ))
        )}
      </div>
    </section>
  );
}
