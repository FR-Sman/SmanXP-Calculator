import { useState } from 'react';
import { Search } from 'lucide-react';
import { SCIENTIFIC_CONSTANTS, STANDARD_GRAVITY } from '../../lib/defaultData';
import type { GravityPreference } from '../../types/calculator';
import { fmtNum } from '../../lib/mathEngine';

interface ConstantsToolProps {
  gravity: GravityPreference;
  onChangeGravity: (pref: GravityPreference) => void;
  onInsertConstant: (token: string, label: string) => void;
  onToast: (msg: string) => void;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
}

export function ConstantsTool({
  gravity,
  onChangeGravity,
  onInsertConstant,
  onToast,
  feedback,
}: ConstantsToolProps) {
  const [search, setSearch] = useState('');
  const [cat, setCat] = useState<'All' | 'Physics' | 'Math' | 'Chemistry'>('All');
  const [customG, setCustomG] = useState(String(gravity.value));

  const q = search.trim().toLowerCase();
  const filtered = SCIENTIFIC_CONSTANTS.filter((c) => {
    if (cat !== 'All' && c.category !== cat) return false;
    if (!q) return true;
    return c.symbol.toLowerCase().includes(q) || c.label.toLowerCase().includes(q) || c.unit.toLowerCase().includes(q);
  });

  const activeG = gravity.mode === 'original' ? STANDARD_GRAVITY : gravity.value;

  return (
    <div className="flex flex-col gap-4 max-w-4xl">
      {/* Standard Gravity Calibration */}
      <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col sm:flex-row sm:items-end justify-between gap-3">
        <div>
          <div className="text-sm font-bold text-[var(--text)]">Standard Gravity (g)</div>
          <p className="text-xs text-[var(--text-muted)] mt-0.5">
            Currently using <span className="font-mono-num font-semibold text-[var(--primary)]">{fmtNum(activeG, 6)} m/s²</span>
          </p>
        </div>
        <div className="flex items-center gap-2 flex-wrap">
          <button
            type="button"
            onClick={() => {
              feedback('tap');
              onChangeGravity({ mode: 'original', value: STANDARD_GRAVITY });
              setCustomG(String(STANDARD_GRAVITY));
              onToast('Gravity reset to 9.80665 m/s²');
            }}
            className={`h-9 px-3 rounded-lg text-xs font-semibold border ${
              gravity.mode === 'original'
                ? 'bg-[var(--primary)] text-[var(--on-primary)] border-transparent'
                : 'bg-[var(--surface)] text-[var(--text-secondary)] border-[var(--border)]'
            }`}
          >
            9.80665
          </button>
          <input
            type="number"
            step="any"
            value={customG}
            onChange={(e) => setCustomG(e.target.value)}
            className="w-24 h-9 px-2.5 rounded-lg bg-[var(--surface)] border border-[var(--border-strong)] font-mono-num text-sm outline-none focus:border-[var(--primary)]"
          />
          <button
            type="button"
            onClick={() => {
              const n = Number(customG);
              if (!Number.isFinite(n) || n <= 0) {
                onToast('Enter a positive gravity value');
                return;
              }
              feedback('eq');
              onChangeGravity({ mode: 'custom', value: n });
              onToast(`Custom g = ${fmtNum(n, 6)} applied`);
            }}
            className="h-9 px-3 rounded-lg bg-[var(--surface-elevated)] hover:bg-[var(--surface-pressed)] text-xs font-semibold text-[var(--text)]"
          >
            Apply Custom
          </button>
        </div>
      </div>

      {/* Filter & Search */}
      <div className="flex flex-col sm:flex-row gap-2">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-[var(--text-muted)] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search constants…"
            className="w-full h-9 pl-9 pr-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-sm outline-none focus:border-[var(--primary)]"
          />
        </div>
        <div className="flex items-center gap-1 p-1 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] self-start">
          {(['All', 'Physics', 'Math', 'Chemistry'] as const).map((c) => (
            <button
              key={c}
              type="button"
              onClick={() => { feedback('tap'); setCat(c); }}
              className={`h-7 px-3 rounded-lg text-xs font-semibold ${
                cat === c ? 'bg-[var(--primary)] text-[var(--on-primary)]' : 'text-[var(--text-secondary)]'
              }`}
            >
              {c}
            </button>
          ))}
        </div>
      </div>

      {/* Constants Grid */}
      <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-2.5">
        {filtered.map((c) => (
          <button
            key={c.id}
            type="button"
            onClick={() => { feedback('tap'); onInsertConstant(c.insert, c.label); }}
            className="text-left p-3.5 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] hover:border-[var(--primary)]/50 transition-colors flex flex-col gap-1"
          >
            <div className="flex items-center justify-between gap-2">
              <span className="font-mono-num text-base font-bold text-[var(--primary)]">{c.symbol}</span>
              <span className="text-[11px] text-[var(--text-muted)]">{c.category}</span>
            </div>
            <div className="text-xs font-semibold text-[var(--text)]">{c.label}</div>
            <div className="font-mono-num text-xs text-[var(--text-secondary)] mt-0.5">
              {c.insert === 'g' ? fmtNum(activeG, 6) : c.displayValue}{' '}
              <span className="text-[var(--text-muted)]">{c.unit}</span>
            </div>
          </button>
        ))}
      </div>
    </div>
  );
}
