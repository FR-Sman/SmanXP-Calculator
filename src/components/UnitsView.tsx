import React, { useState } from 'react';
import {
  ArrowRight,
  ChevronDown,
  ChevronRight,
  Plus,
  RotateCcw,
  Search,
  Star,
  Trash2,
} from 'lucide-react';
import type { UnitFolder, UnitItem } from '../types/calculator';
import { evaluateReal } from '../lib/mathEngine';
import { makeId } from '../lib/defaultData';

interface UnitsViewProps {
  unitFolders: UnitFolder[];
  setUnitFolders: React.Dispatch<React.SetStateAction<UnitFolder[]>>;
  onInsertToCalc: (numStr: string) => void;
  onResetDefaults: () => void;
  onToast: (msg: string) => void;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
  gravity: number;
}

function fmtUnit(val: number): string {
  if (!Number.isFinite(val)) return 'Err';
  if (val === 0) return '0';
  if (Math.abs(val) >= 1e9 || Math.abs(val) < 1e-4) {
    return val.toExponential(4).replace('e+', ' × 10^').replace('e', ' × 10^');
  }
  return String(Number(val.toPrecision(8)));
}

export function UnitsView({
  unitFolders,
  setUnitFolders,
  onInsertToCalc,
  onResetDefaults,
  onToast,
  feedback,
  gravity,
}: UnitsViewProps) {
  const [liveVal, setLiveVal] = useState('1');
  const [search, setSearch] = useState('');
  const [favOnly, setFavOnly] = useState(false);
  const [creating, setCreating] = useState(false);
  const [draft, setDraft] = useState({ from: '', to: '', expr: '', catId: 'u_custom' });

  const xVal = Number.isFinite(Number(liveVal)) ? Number(liveVal) : 0;
  const q = search.trim().toLowerCase();
  const evalCtx = { values: {}, answer: 0, degreeMode: true, gravity };

  const handleSaveCustom = () => {
    const { from, to, expr, catId } = draft;
    if (!from.trim() || !to.trim() || !expr.trim()) {
      onToast('Fill From, To, and Formula');
      return;
    }
    const test = evaluateReal(expr.trim(), evalCtx, { x: 1 });
    if (!Number.isFinite(test)) {
      onToast('Invalid formula (use x as input)');
      return;
    }
    const newItem: UnitItem = {
      id: makeId('uc'),
      from: from.trim(),
      to: to.trim(),
      expr: expr.trim(),
      fav: false,
    };
    setUnitFolders((prev) =>
      prev.map((f) =>
        f.id === catId ? { ...f, open: true, items: [newItem, ...f.items] } : f
      )
    );
    setCreating(false);
    setDraft({ from: '', to: '', expr: '', catId: 'u_custom' });
    onToast(`Saved ${newItem.from} → ${newItem.to}`);
  };

  return (
    <div className="flex flex-col h-full min-h-0 bg-[var(--bg)]">
      {/* Live Conversion Input Header */}
      <div className="p-4 bg-[var(--surface)] border-b border-[var(--border)] shrink-0">
        <div className="max-w-5xl mx-auto flex flex-col gap-3">
          <div className="flex items-center justify-between gap-2">
            <div>
              <h2 className="text-lg font-bold text-[var(--text)]">Unit Conversions</h2>
              <p className="text-xs text-[var(--text-muted)]">Change the value below to convert all units instantly</p>
            </div>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => { feedback('tap'); setCreating((c) => !c); }}
                className="h-8 px-3 rounded-lg bg-[var(--primary)] hover:bg-[var(--primary-hover)] text-[var(--on-primary)] text-xs font-semibold inline-flex items-center gap-1"
              >
                <Plus className="w-3.5 h-3.5" />
                Custom
              </button>
              <button
                type="button"
                onClick={() => { feedback('tap'); onResetDefaults(); }}
                className="h-8 px-2.5 rounded-lg bg-[var(--surface-card)] border border-[var(--border)] text-xs text-[var(--text-secondary)] hover:text-[var(--text)] inline-flex items-center gap-1"
                title="Reset default conversions"
              >
                <RotateCcw className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>

          <div className="grid sm:grid-cols-[1fr_1.4fr_auto] gap-2">
            <div className="flex items-center gap-2 px-3 h-10 rounded-xl bg-[var(--display-bg)] border border-[var(--border-strong)] focus-within:border-[var(--primary)]">
              <span className="text-xs font-semibold text-[var(--text-muted)]">Value</span>
              <input
                type="number"
                step="any"
                value={liveVal}
                onChange={(e) => setLiveVal(e.target.value)}
                className="flex-1 min-w-0 bg-transparent text-right font-mono-num text-base font-bold text-[var(--text)] outline-none"
              />
            </div>

            <div className="relative">
              <Search className="w-4 h-4 text-[var(--text-muted)] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
              <input
                type="search"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search km, inch, °C, eV, atm…"
                className="w-full h-10 pl-9 pr-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-sm text-[var(--text)] placeholder:text-[var(--text-muted)] outline-none focus:border-[var(--primary)]"
              />
            </div>

            <button
              type="button"
              onClick={() => { feedback('tap'); setFavOnly((v) => !v); }}
              className={`h-10 px-3 rounded-xl border inline-flex items-center justify-center gap-1.5 text-xs font-semibold transition-colors ${
                favOnly
                  ? 'bg-[var(--warning-soft)] border-[var(--warning)]/50 text-[var(--warning)]'
                  : 'bg-[var(--surface-card)] border-[var(--border-strong)] text-[var(--text-secondary)]'
              }`}
            >
              <Star className={`w-3.5 h-3.5 ${favOnly ? 'fill-current' : ''}`} />
              Pinned
            </button>
          </div>

          {creating && (
            <div className="p-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] grid sm:grid-cols-5 gap-2">
              <input
                placeholder="From (e.g. ft)"
                value={draft.from}
                onChange={(e) => setDraft((d) => ({ ...d, from: e.target.value }))}
                className="h-9 px-3 rounded-lg bg-[var(--surface)] border border-[var(--border)] text-sm outline-none focus:border-[var(--primary)]"
              />
              <input
                placeholder="To (e.g. cm)"
                value={draft.to}
                onChange={(e) => setDraft((d) => ({ ...d, to: e.target.value }))}
                className="h-9 px-3 rounded-lg bg-[var(--surface)] border border-[var(--border)] text-sm outline-none focus:border-[var(--primary)]"
              />
              <input
                placeholder="Formula (x * 30.48)"
                value={draft.expr}
                onChange={(e) => setDraft((d) => ({ ...d, expr: e.target.value }))}
                className="h-9 px-3 rounded-lg bg-[var(--surface)] border border-[var(--border)] text-sm font-mono-num outline-none focus:border-[var(--primary)]"
              />
              <select
                value={draft.catId}
                onChange={(e) => setDraft((d) => ({ ...d, catId: e.target.value }))}
                className="h-9 px-2 rounded-lg bg-[var(--surface)] border border-[var(--border)] text-sm outline-none"
              >
                {unitFolders.map((f) => (
                  <option key={f.id} value={f.id}>{f.name}</option>
                ))}
              </select>
              <button
                type="button"
                onClick={handleSaveCustom}
                className="h-9 rounded-lg bg-[var(--primary)] text-[var(--on-primary)] text-xs font-bold"
              >
                Save Unit
              </button>
            </div>
          )}
        </div>
      </div>

      {/* Category Accordions */}
      <div className="flex-1 overflow-y-auto thin-scroll p-4">
        <div className="max-w-5xl mx-auto flex flex-col gap-3">
          {unitFolders.map((folder) => {
            const items = folder.items.filter((it) => {
              if (favOnly && !it.fav) return false;
              if (!q) return true;
              return (
                folder.name.toLowerCase().includes(q) ||
                it.from.toLowerCase().includes(q) ||
                it.to.toLowerCase().includes(q)
              );
            });
            if ((q || favOnly) && items.length === 0) return null;
            const isOpen = q || favOnly ? true : Boolean(folder.open);

            return (
              <div key={folder.id} className="rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] overflow-hidden">
                <button
                  type="button"
                  onClick={() => {
                    feedback('tap');
                    setUnitFolders((prev) =>
                      prev.map((f) => (f.id === folder.id ? { ...f, open: !f.open } : f))
                    );
                  }}
                  className="w-full flex items-center justify-between px-4 py-3 hover:bg-[var(--surface-elevated)]/60 transition-colors"
                >
                  <div className="flex items-center gap-2">
                    {isOpen ? (
                      <ChevronDown className="w-4 h-4 text-[var(--text-muted)]" />
                    ) : (
                      <ChevronRight className="w-4 h-4 text-[var(--text-muted)]" />
                    )}
                    <span className="text-sm font-bold text-[var(--text)]">{folder.name}</span>
                    <span className="text-xs text-[var(--text-muted)]">· {folder.items.length}</span>
                  </div>
                </button>

                {isOpen && (
                  <div className="px-3.5 pb-3.5 grid sm:grid-cols-2 lg:grid-cols-3 gap-2">
                    {items.map((it) => {
                      const out = evaluateReal(it.expr, evalCtx, { x: xVal });
                      const outStr = fmtUnit(out);
                      return (
                        <div
                          key={it.id}
                          className="p-3 rounded-xl bg-[var(--surface)] border border-[var(--border)] flex flex-col justify-between gap-2"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <span className="text-xs font-bold text-[var(--text-secondary)] inline-flex items-center gap-1">
                              {it.from}
                              <ArrowRight className="w-3 h-3 text-[var(--text-muted)]" />
                              {it.to}
                            </span>
                            <div className="flex items-center gap-0.5">
                              <button
                                type="button"
                                onClick={() => {
                                  feedback('tap');
                                  setUnitFolders((prev) =>
                                    prev.map((f) =>
                                      f.id === folder.id
                                        ? {
                                            ...f,
                                            items: f.items.map((x) =>
                                              x.id === it.id ? { ...x, fav: !x.fav } : x
                                            ),
                                          }
                                        : f
                                    )
                                  );
                                }}
                                className={`p-1 rounded ${it.fav ? 'text-[var(--warning)]' : 'text-[var(--text-muted)] hover:text-[var(--text)]'}`}
                              >
                                <Star className={`w-3.5 h-3.5 ${it.fav ? 'fill-current' : ''}`} />
                              </button>
                              <button
                                type="button"
                                onClick={() => {
                                  feedback('del');
                                  setUnitFolders((prev) =>
                                    prev.map((f) =>
                                      f.id === folder.id
                                        ? { ...f, items: f.items.filter((x) => x.id !== it.id) }
                                        : f
                                    )
                                  );
                                }}
                                className="p-1 rounded text-[var(--text-muted)] hover:text-[var(--danger)]"
                              >
                                <Trash2 className="w-3.5 h-3.5" />
                              </button>
                            </div>
                          </div>

                          <div className="font-mono-num text-lg font-bold text-[var(--success)] truncate">
                            {outStr} <span className="text-xs font-normal text-[var(--text-muted)]">{it.to}</span>
                          </div>

                          <div className="flex items-center justify-between gap-2 pt-1 border-t border-[var(--border)]">
                            <span className="text-[11px] font-mono-num text-[var(--text-muted)] truncate">
                              {it.expr}
                            </span>
                            <button
                              type="button"
                              onClick={() => {
                                feedback('eq');
                                if (Number.isFinite(out)) {
                                  onInsertToCalc(String(Number(out.toPrecision(10))));
                                }
                              }}
                              className="text-[11px] font-bold text-[var(--primary)] hover:underline shrink-0"
                            >
                              Use
                            </button>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
