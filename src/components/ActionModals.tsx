import React, { useEffect, useState } from 'react';
import { X } from 'lucide-react';
import type { FormulaFolder, FormulaItem, VariableMeta } from '../types/calculator';
import { flattenFolders, formatVar, getVariables } from '../lib/mathEngine';
import { MathText } from './MathText';

interface SaveFormulaModalProps {
  open: boolean;
  onClose: () => void;
  expr: string;
  folders: FormulaFolder[];
  existingFormula: FormulaItem | null;
  defaultFolderId: string;
  onSave: (payload: { name: string; expr: string; folderId: string; meta: Record<string, VariableMeta> }) => void;
}

export function SaveFormulaModal({
  open,
  onClose,
  expr,
  folders,
  existingFormula,
  defaultFolderId,
  onSave,
}: SaveFormulaModalProps) {
  const [name, setName] = useState('');
  const [formulaExpr, setFormulaExpr] = useState('');
  const [folderId, setFolderId] = useState(defaultFolderId);
  const [meta, setMeta] = useState<Record<string, VariableMeta>>({});

  useEffect(() => {
    if (!open) return;
    setName(existingFormula?.name || '');
    setFormulaExpr(existingFormula?.expr || expr);
    setFolderId(defaultFolderId || folders[0]?.id || 'f_custom');
    setMeta(existingFormula?.meta || {});
  }, [open, existingFormula, expr, defaultFolderId, folders]);

  if (!open) return null;

  let vars: string[] = [];
  try {
    vars = formulaExpr.trim() ? getVariables(formulaExpr) : [];
  } catch {
    vars = [];
  }

  const flat = flattenFolders(folders);

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-end sm:items-center justify-center sm:p-4" onClick={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        onClick={(e) => e.stopPropagation()}
        className="animate-sheet w-full max-w-md max-h-[90dvh] overflow-y-auto thin-scroll rounded-t-3xl sm:rounded-3xl bg-[var(--surface)] border border-[var(--border-strong)] p-5 pb-safe flex flex-col gap-3.5 shadow-2xl"
      >
        <div className="flex items-center justify-between">
          <h3 className="text-base font-bold text-[var(--text)]">
            {existingFormula ? 'Update Formula' : 'Save Formula'}
          </h3>
          <button type="button" onClick={onClose} className="p-1.5 rounded-full hover:bg-[var(--surface-elevated)]">
            <X className="w-4 h-4" />
          </button>
        </div>

        <label className="flex flex-col gap-1">
          <span className="text-xs font-semibold text-[var(--text-muted)]">Formula Name</span>
          <input
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="e.g. Maximum Height (H)"
            className="h-10 px-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-sm outline-none focus:border-[var(--primary)]"
          />
        </label>

        <label className="flex flex-col gap-1">
          <span className="text-xs font-semibold text-[var(--text-muted)]">Expression</span>
          <input
            value={formulaExpr}
            onChange={(e) => setFormulaExpr(e.target.value)}
            spellCheck={false}
            placeholder="(u^2*sin(θ)^2)/(2*g)"
            className="h-10 px-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] font-mono-num text-sm outline-none focus:border-[var(--primary)]"
          />
        </label>

        {formulaExpr.trim() && (
          <div className="py-2 px-3 rounded-xl bg-[var(--display-bg)] border border-[var(--border)] text-center overflow-x-auto no-scrollbar">
            <MathText expr={formulaExpr} />
          </div>
        )}

        <label className="flex flex-col gap-1">
          <span className="text-xs font-semibold text-[var(--text-muted)]">Folder</span>
          <select
            value={folderId}
            onChange={(e) => setFolderId(e.target.value)}
            className="h-10 px-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-sm outline-none"
          >
            {flat.map((f) => (
              <option key={f.id} value={f.id}>
                {'  '.repeat(f.depth)}{f.depth > 0 ? '↳ ' : ''}{f.name}
              </option>
            ))}
          </select>
        </label>

        {vars.length > 0 && (
          <div className="flex flex-col gap-1.5">
            <span className="text-xs font-semibold text-[var(--text-muted)]">Variable Units &amp; Defaults (optional)</span>
            <div className="flex flex-col gap-1.5 max-h-36 overflow-y-auto thin-scroll">
              {vars.map((v) => (
                <div key={v} className="grid grid-cols-[44px_1fr_1fr] gap-2 items-center">
                  <span className="font-mono-num text-sm font-bold text-[var(--primary)]">{formatVar(v)}</span>
                  <input
                    value={meta[v]?.unit || ''}
                    onChange={(e) =>
                      setMeta((prev) => ({ ...prev, [v]: { ...prev[v], unit: e.target.value } }))
                    }
                    placeholder="unit (m/s)"
                    className="h-8 px-2 rounded-lg bg-[var(--surface-card)] border border-[var(--border)] text-xs outline-none focus:border-[var(--primary)]"
                  />
                  <input
                    type="number"
                    step="any"
                    value={meta[v]?.def ?? ''}
                    onChange={(e) => {
                      const val = e.target.value;
                      setMeta((prev) => ({
                        ...prev,
                        [v]: { ...prev[v], def: val === '' ? undefined : Number(val) },
                      }));
                    }}
                    placeholder="default"
                    className="h-8 px-2 rounded-lg bg-[var(--surface-card)] border border-[var(--border)] text-xs font-mono-num outline-none focus:border-[var(--primary)]"
                  />
                </div>
              ))}
            </div>
          </div>
        )}

        <div className="flex gap-2 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="flex-1 h-10 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-sm font-semibold"
          >
            Cancel
          </button>
          <button
            type="button"
            onClick={() => {
              if (!formulaExpr.trim()) return;
              onSave({
                name: name.trim() || 'Untitled Formula',
                expr: formulaExpr.trim(),
                folderId,
                meta,
              });
            }}
            className="flex-1 h-10 rounded-xl bg-[var(--primary)] hover:bg-[var(--primary-hover)] text-[var(--on-primary)] text-sm font-bold"
          >
            Save
          </button>
        </div>
      </div>
    </div>
  );
}

interface TextPromptModalProps {
  open: boolean;
  title: string;
  label: string;
  initialValue?: string;
  placeholder?: string;
  folders?: FormulaFolder[];
  defaultParentId?: string;
  showParentSelect?: boolean;
  confirmLabel?: string;
  onClose: () => void;
  onSubmit: (value: string, parentId?: string) => void;
}

export function FolderPromptModal({
  open,
  title,
  label,
  initialValue = '',
  placeholder = '',
  folders = [],
  defaultParentId = '',
  showParentSelect = false,
  confirmLabel = 'Save',
  onClose,
  onSubmit,
}: TextPromptModalProps) {
  const [val, setVal] = useState(initialValue);
  const [parentId, setParentId] = useState(defaultParentId);

  useEffect(() => {
    if (open) {
      setVal(initialValue);
      setParentId(defaultParentId);
    }
  }, [open, initialValue, defaultParentId]);

  if (!open) return null;
  const flat = flattenFolders(folders);

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-end sm:items-center justify-center sm:p-4" onClick={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        onClick={(e) => e.stopPropagation()}
        className="animate-sheet w-full max-w-sm rounded-t-3xl sm:rounded-3xl bg-[var(--surface)] border border-[var(--border-strong)] p-5 pb-safe flex flex-col gap-3 shadow-2xl"
      >
        <h3 className="text-base font-bold text-[var(--text)]">{title}</h3>
        <label className="flex flex-col gap-1">
          <span className="text-xs font-semibold text-[var(--text-muted)]">{label}</span>
          <input
            autoFocus
            value={val}
            onChange={(e) => setVal(e.target.value)}
            placeholder={placeholder}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && val.trim()) onSubmit(val.trim(), parentId);
            }}
            className="h-10 px-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-sm outline-none focus:border-[var(--primary)]"
          />
        </label>
        {showParentSelect && (
          <label className="flex flex-col gap-1">
            <span className="text-xs font-semibold text-[var(--text-muted)]">Parent Folder</span>
            <select
              value={parentId}
              onChange={(e) => setParentId(e.target.value)}
              className="h-10 px-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-sm outline-none"
            >
              <option value="">Root Level</option>
              {flat.map((f) => (
                <option key={f.id} value={f.id}>
                  {'  '.repeat(f.depth)}{f.depth > 0 ? '↳ ' : ''}{f.name}
                </option>
              ))}
            </select>
          </label>
        )}
        <div className="flex gap-2 pt-1">
          <button type="button" onClick={onClose} className="flex-1 h-10 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-sm font-semibold">
            Cancel
          </button>
          <button
            type="button"
            onClick={() => { if (val.trim()) onSubmit(val.trim(), parentId); }}
            className="flex-1 h-10 rounded-xl bg-[var(--primary)] text-[var(--on-primary)] text-sm font-bold"
          >
            {confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}

interface ConfirmModalProps {
  open: boolean;
  title: string;
  description: string;
  confirmLabel?: string;
  secondaryLabel?: string;
  danger?: boolean;
  onClose: () => void;
  onConfirm: () => void;
  onSecondary?: () => void;
}

export function ConfirmModal({
  open,
  title,
  description,
  confirmLabel = 'Confirm',
  secondaryLabel,
  danger = false,
  onClose,
  onConfirm,
  onSecondary,
}: ConfirmModalProps) {
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-end sm:items-center justify-center sm:p-4" onClick={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        onClick={(e) => e.stopPropagation()}
        className="animate-sheet w-full max-w-sm rounded-t-3xl sm:rounded-3xl bg-[var(--surface)] border border-[var(--border-strong)] p-5 pb-safe flex flex-col gap-3 shadow-2xl"
      >
        <h3 className="text-base font-bold text-[var(--text)]">{title}</h3>
        <p className="text-xs text-[var(--text-secondary)] leading-relaxed">{description}</p>
        <div className="flex gap-2 pt-1">
          <button type="button" onClick={onClose} className="flex-1 h-10 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-sm font-semibold">
            Cancel
          </button>
          {secondaryLabel && onSecondary && (
            <button type="button" onClick={onSecondary} className="flex-1 h-10 rounded-xl bg-[var(--surface-elevated)] border border-[var(--border-strong)] text-sm font-semibold">
              {secondaryLabel}
            </button>
          )}
          <button
            type="button"
            onClick={onConfirm}
            className={`flex-1 h-10 rounded-xl text-sm font-bold ${
              danger ? 'bg-[var(--danger)] text-white' : 'bg-[var(--primary)] text-[var(--on-primary)]'
            }`}
          >
            {confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}
