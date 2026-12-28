import { useState } from 'react';
import { ArrowUpRight, Search, Trash2 } from 'lucide-react';
import type { HistoryEntry } from '../types/calculator';
import { MathText } from './MathText';

interface HistoryViewProps {
  history: HistoryEntry[];
  onSelectEntry: (entry: HistoryEntry) => void;
  onClearHistory: () => void;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
}

export function HistoryView({ history, onSelectEntry, onClearHistory, feedback }: HistoryViewProps) {
  const [search, setSearch] = useState('');
  const q = search.trim().toLowerCase();
  const filtered = q
    ? history.filter((h) => h.expr.toLowerCase().includes(q) || h.result.toLowerCase().includes(q))
    : history;

  return (
    <div className="flex flex-col h-full min-h-0 bg-[var(--bg)]">
      <div className="p-4 bg-[var(--surface)] border-b border-[var(--border)] shrink-0">
        <div className="max-w-4xl mx-auto flex flex-col gap-3">
          <div className="flex items-center justify-between">
            <div>
              <h2 className="text-lg font-bold text-[var(--text)]">Calculation History</h2>
              <p className="text-xs text-[var(--text-muted)]">{history.length} saved locally</p>
            </div>
            {history.length > 0 && (
              <button
                type="button"
                onClick={() => { feedback('del'); onClearHistory(); }}
                className="h-8 px-3 rounded-lg bg-[var(--danger-soft)] text-[var(--danger)] text-xs font-semibold inline-flex items-center gap-1.5"
              >
                <Trash2 className="w-3.5 h-3.5" />
                Clear
              </button>
            )}
          </div>
          <div className="relative">
            <Search className="w-4 h-4 text-[var(--text-muted)] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
            <input
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search past calculations…"
              className="w-full h-9 pl-9 pr-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-sm text-[var(--text)] placeholder:text-[var(--text-muted)] outline-none focus:border-[var(--primary)]"
            />
          </div>
        </div>
      </div>

      <div className="flex-1 overflow-y-auto thin-scroll p-4">
        <div className="max-w-4xl mx-auto flex flex-col gap-2">
          {filtered.length === 0 ? (
            <div className="py-16 text-center text-sm text-[var(--text-muted)] border border-dashed border-[var(--border-strong)] rounded-2xl">
              {history.length === 0
                ? 'Press = in the calculator to save results here automatically.'
                : 'No matching history entries.'}
            </div>
          ) : (
            filtered.map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => { feedback('tap'); onSelectEntry(item); }}
                className="w-full text-left p-3.5 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] hover:border-[var(--primary)]/50 transition-colors flex items-center justify-between gap-4"
              >
                <div className="min-w-0 flex-1">
                  <div className="text-sm text-[var(--text-secondary)] overflow-x-auto no-scrollbar">
                    <MathText expr={item.expr} />
                  </div>
                  <div className="mt-1 flex items-center gap-2 text-xs text-[var(--text-muted)]">
                    <span>{new Date(item.ts).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</span>
                    <span aria-hidden="true">·</span>
                    <span>{new Date(item.ts).toLocaleDateString()}</span>
                  </div>
                </div>
                <div className="flex items-center gap-2 shrink-0">
                  <span className="font-mono-num text-lg font-bold text-[var(--text)]">{item.result}</span>
                  <ArrowUpRight className="w-4 h-4 text-[var(--text-muted)]" />
                </div>
              </button>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
