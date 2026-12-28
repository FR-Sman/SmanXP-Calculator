import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Bookmark,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  Copy,
  Delete,
  Keyboard,
  LineChart,
  X,
} from 'lucide-react';
import type {
  AppSettings,
  CalcSession,
  CalcStep,
  FormulaFolder,
} from '../types/calculator';
import {
  buildEvalSteps,
  evaluateExpr,
  findFormulaRef,
  fmtNum,
  formatComplex,
  formatPolar,
  formatResult,
  formatVar,
  getVariables,
  solveAllRoots,
  splitEquation,
  toExactSymbolic,
  toFraction,
  TrigUndefinedError,
} from '../lib/mathEngine';
import { MathText } from './MathText';

interface CalculatorViewProps {
  expr: string;
  setExpr: React.Dispatch<React.SetStateAction<string>>;
  activeFormulaId: string | null;
  setActiveFormulaId: (id: string | null) => void;
  folders: FormulaFolder[];
  values: Record<string, number>;
  setValues: React.Dispatch<React.SetStateAction<Record<string, number>>>;
  answer: number;
  setAnswer: (n: number) => void;
  settings: AppSettings;
  onToggleKeypadOnly?: () => void;
  onPushHistory: (expr: string, result: string) => void;
  onOpenSaveModal: () => void;
  onOpenGraphWithExpr: (expr: string) => void;
  onToast: (msg: string) => void;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
  pendingRunTrigger: { expr: string; formulaId: string | null; mode: 'calc' | 'solve'; nonce: number } | null;
  clearPendingRun: () => void;
}

const SMART_DEL_TOKENS = [
  'asin(', 'acos(', 'atan(', 'sqrt(', 'sin(', 'cos(', 'tan(',
  'log(', 'ln(', 'exp(', 'abs(', '10^(', '^(-1)', 'Ans', '^2', '^3',
];
const CHAIN_OPERATORS = new Set(['+', '-', '*', '/', '^', '^2', '^3', '^(-1)']);
const QUICK_VARS = ['θ', 'α', 'g', 'π', 'e', 'i', 'u', 'v', 't', 'a', 'h', 'm', 'r', 'x', 'y', 'Ans'];

function smartBackspace(value: string, pos: number): { next: string; caret: number } {
  if (pos <= 0) return { next: value, caret: 0 };
  const before = value.slice(0, pos);
  const after = value.slice(pos);
  for (const tok of SMART_DEL_TOKENS) {
    if (before.endsWith(tok)) {
      const dropAfter = tok.endsWith('(') && after.startsWith(')') ? 1 : 0;
      const caret = pos - tok.length;
      return { next: before.slice(0, caret) + after.slice(dropAfter), caret };
    }
  }
  const chars = Array.from(before);
  const removed = chars.pop() || '';
  const caret = pos - removed.length;
  return { next: before.slice(0, caret) + after, caret };
}

function tryEvalSafe(expr: string, ctx: { values: Record<string, number>; answer: number; degreeMode: boolean; gravity: number }) {
  const trimmed = expr.trim();
  if (!trimmed) return { ok: false as const, kind: 'empty' as const };
  if (splitEquation(trimmed)) return { ok: false as const, kind: 'equation' as const };

  // Strip trailing incomplete binary operator so typing "5+" still shows "5" live!
  const candidate = trimmed.replace(/[+\-*/^]+$/, '').trim();
  const isTrailingOp = candidate !== trimmed;
  if (!candidate) return { ok: false as const, kind: 'empty' as const };

  try {
    const vars = getVariables(candidate);
    const missing = vars.filter((v) => ctx.values[v] === undefined);
    if (missing.length > 0) {
      return { ok: false as const, kind: 'missing_vars' as const, missing, vars };
    }
    const raw = evaluateExpr(candidate, ctx);
    if (raw && typeof raw === 'object' && 'isComplex' in raw && 're' in raw && 'im' in raw) {
      const c = raw as { re: number; im: number };
      if (Number.isFinite(c.re) && Number.isFinite(c.im)) {
        return { ok: true as const, isComplex: true as const, re: c.re, im: c.im, vars, isTrailingOp };
      }
    }
    if (typeof raw === 'number') {
      if (!Number.isFinite(raw)) return { ok: false as const, kind: 'undefined' as const, message: 'Division by zero' };
      return { ok: true as const, isComplex: false as const, value: raw, vars, isTrailingOp };
    }
    return { ok: false as const, kind: 'incomplete' as const };
  } catch (err) {
    if (err instanceof TrigUndefinedError) {
      return { ok: false as const, kind: 'undefined' as const, message: `Undefined (${err.diag})` };
    }
    return { ok: false as const, kind: 'incomplete' as const };
  }
}

export function CalculatorView({
  expr,
  setExpr,
  activeFormulaId,
  setActiveFormulaId,
  folders,
  values,
  setValues,
  answer,
  setAnswer,
  settings,
  onToggleKeypadOnly,
  onPushHistory,
  onOpenSaveModal,
  onOpenGraphWithExpr,
  onToast,
  feedback,
  pendingRunTrigger,
  clearPendingRun,
}: CalculatorViewProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const promptInputRef = useRef<HTMLInputElement>(null);
  const exprRef = useRef(expr);
  exprRef.current = expr;
  const caretRef = useRef<number>(expr.length);
  const selEndRef = useRef<number>(expr.length);
  const promptCaretRef = useRef<number>(0);
  const holdDelayRef = useRef<number | null>(null);
  const holdRepeatRef = useRef<number | null>(null);
  const holdActionRef = useRef<() => void>(() => {});
  const keypadOnly = settings.keypadOnly ?? true;

  const [shiftMode, setShiftMode] = useState(false);
  const [alphaMode, setAlphaMode] = useState(false);
  const [sdMode, setSdMode] = useState(0); // 0=DEC, 1=EXACT/FRAC, 2=SCI
  const [justCommitted, setJustCommitted] = useState(false);
  const [committedNumeric, setCommittedNumeric] = useState<number | null>(null);
  const [committedComplex, setCommittedComplex] = useState<{ re: number; im: number } | null>(null);
  const [overrideDisplay, setOverrideDisplay] = useState<{ text: string; status: string; exprLabel?: string } | null>(null);

  // Interactive modes inside LCD
  const [calcSession, setCalcSession] = useState<CalcSession | null>(null);
  const [promptValue, setPromptValue] = useState('');
  const [solvePickerVars, setSolvePickerVars] = useState<{ vars: string[]; rawExpr: string; solverExpr: string; isEq: boolean } | null>(null);
  const [tableOpen, setTableOpen] = useState(false);
  const [tableCfg, setTableCfg] = useState({ v: 'x', start: '0', end: '10', step: '2' });
  const [tableRows, setTableRows] = useState<Array<{ x: number; y: string }>>([]);

  // Step-by-step drawer
  const [stepsList, setStepsList] = useState<CalcStep[]>([]);
  const [stepIdx, setStepIdx] = useState(0);

  const gravity = settings.gravity.mode === 'original' ? 9.80665 : settings.gravity.value;
  const evalCtx = useMemo(
    () => ({ values, answer, degreeMode: settings.degreeMode, gravity }),
    [values, answer, settings.degreeMode, gravity]
  );

  // TRUE REAL-TIME EVALUATION directly on the main screen!
  const liveEval = useMemo(() => tryEvalSafe(expr, evalCtx), [expr, evalCtx]);

  // Determine what appears as the BIG main result right now
  const activeResultText = useMemo(() => {
    if (overrideDisplay) return overrideDisplay.text;
    if (liveEval.ok) {
      if (liveEval.isComplex) {
        return sdMode === 1
          ? formatPolar(liveEval.re, liveEval.im, settings.degreeMode)
          : formatComplex(liveEval.re, liveEval.im, 7);
      }
      return formatResult(liveEval.value, sdMode, settings.fixedDecimals, settings.decimalPlaces);
    }
    if (liveEval.kind === 'undefined') return 'Undefined';
    if (liveEval.kind === 'equation') return 'Equation';
    if (liveEval.kind === 'missing_vars') {
      return `Set ${liveEval.missing.slice(0, 3).map(formatVar).join(', ')}`;
    }
    if (liveEval.kind === 'empty') return '0';
    return committedNumeric !== null
      ? formatResult(committedNumeric, sdMode, settings.fixedDecimals, settings.decimalPlaces)
      : '—';
  }, [overrideDisplay, liveEval, sdMode, settings.degreeMode, settings.fixedDecimals, settings.decimalPlaces, committedNumeric]);

  const activeStatusText = useMemo(() => {
    if (overrideDisplay) return overrideDisplay.status;
    if (calcSession) {
      const isTarget = calcSession.mode === 'solve' && !calcSession.isEquation && calcSession.index === calcSession.vars.length;
      if (isTarget) return `Enter target value to solve for ${formatVar(calcSession.targetVar || 'x')}`;
      const rawV = calcSession.vars[calcSession.index];
      const ref = activeFormulaId ? findFormulaRef(folders, activeFormulaId) : null;
      const meta = ref?.formula.meta?.[rawV];
      const unitStr = meta?.unit ? ` (${meta.unit})` : '';
      return `Enter ${formatVar(rawV)}${unitStr} and press =`;
    }
    if (solvePickerVars) return 'Choose the variable to solve for';
    if (tableOpen) return `${tableRows.length} rows generated`;
    if (liveEval.ok) {
      if (liveEval.isComplex) return `Complex · ${formatPolar(liveEval.re, liveEval.im, settings.degreeMode)}`;
      if (liveEval.isTrailingOp) return 'Live preview (continue typing)';
      if (liveEval.vars.length > 0) {
        return liveEval.vars.map((v) => `${formatVar(v)} = ${fmtNum(values[v], 6)}`).join(' · ');
      }
      return justCommitted ? 'Saved to history · Ans updated' : 'Live answer';
    }
    if (liveEval.kind === 'undefined') return liveEval.message;
    if (liveEval.kind === 'equation') return 'Tap SOLVE or = to find roots';
    if (liveEval.kind === 'missing_vars') return 'Tap CALC or = to enter values';
    if (liveEval.kind === 'incomplete') return 'Finish expression…';
    return 'Type or tap keys — answers update live';
  }, [overrideDisplay, calcSession, solvePickerVars, tableOpen, tableRows.length, liveEval, settings.degreeMode, values, justCommitted, activeFormulaId, folders]);

  // Reset S⇔D when expression changes
  useEffect(() => {
    if (!justCommitted) {
      setSdMode(0);
    }
  }, [expr, justCommitted]);

  // Focus prompt input when entering CALC/SOLVE step
  useEffect(() => {
    if (calcSession) {
      setTimeout(() => {
        promptInputRef.current?.focus();
        promptInputRef.current?.select();
      }, 20);
    }
  }, [calcSession?.index, calcSession?.mode, calcSession?.targetVar]);

  const exitSubModes = () => {
    setCalcSession(null);
    setSolvePickerVars(null);
    setTableOpen(false);
    setOverrideDisplay(null);
  };

  const openCalcStep = (session: CalcSession) => {
    const isTarget = session.mode === 'solve' && !session.isEquation && session.index === session.vars.length;
    const rawV = isTarget ? '' : session.vars[session.index];
    const ref = activeFormulaId ? findFormulaRef(folders, activeFormulaId) : null;
    const metaDef = rawV ? ref?.formula.meta?.[rawV]?.def : undefined;
    const existing = rawV
      ? values[rawV] !== undefined
        ? values[rawV]
        : rawV === 'g'
          ? gravity
          : metaDef
      : undefined;
    const nextPromptVal = existing !== undefined ? String(existing) : '';
    promptValueRef.current = nextPromptVal;
    promptCaretRef.current = nextPromptVal.length;
    setCalcSession({ ...session, pristine: existing !== undefined && !isTarget });
    setPromptValue(nextPromptVal);
    setSolvePickerVars(null);
    setTableOpen(false);
    setOverrideDisplay(null);
  };

  const startSolveMode = (targetExpr?: string) => {
    const raw = (targetExpr ?? expr).trim();
    if (!raw) {
      onToast('Enter a formula or equation first');
      return;
    }
    const eq = splitEquation(raw);
    const solverExpr = eq ? `(${eq.lhs}) - (${eq.rhs})` : raw;
    try {
      const vars = getVariables(solverExpr);
      if (!vars.length) {
        onToast('Add a variable to solve for');
        return;
      }
      setCalcSession(null);
      setTableOpen(false);
      setOverrideDisplay(null);
      setSolvePickerVars({ vars, rawExpr: raw, solverExpr, isEq: Boolean(eq) });
    } catch {
      onToast('Check expression syntax');
    }
  };

  const handleRunFormula = (forcePrompt: boolean, customExpr?: string) => {
    const raw = (customExpr ?? expr).trim();
    if (!raw) {
      onToast('Enter a formula first');
      return;
    }
    if (splitEquation(raw)) {
      startSolveMode(raw);
      return;
    }
    let vars: string[];
    try {
      vars = getVariables(raw);
    } catch {
      onToast('Syntax error in expression');
      return;
    }
    const missing = vars.filter((v) => values[v] === undefined);
    if (vars.length > 0 && (forcePrompt || missing.length > 0)) {
      const startIndex = forcePrompt ? 0 : Math.max(0, vars.indexOf(missing[0]));
      openCalcStep({ mode: 'calc', expr: raw, vars, index: startIndex, pristine: false });
      return;
    }
    // Commit current calculation
    commitEvaluation(raw, values);
  };

  const commitEvaluation = (rawExpr: string, valMap: Record<string, number>) => {
    exitSubModes();
    const ctx = { values: valMap, answer, degreeMode: settings.degreeMode, gravity };
    try {
      const res = evaluateExpr(rawExpr, ctx);
      if (res && typeof res === 'object' && 'isComplex' in res && 're' in res && 'im' in res) {
        const c = res as { re: number; im: number };
        if (!Number.isFinite(c.re) || !Number.isFinite(c.im)) throw new Error('Undefined');
        setCommittedComplex({ re: c.re, im: c.im });
        setCommittedNumeric(null);
        setJustCommitted(true);
        const formatted = formatComplex(c.re, c.im, 7);
        onPushHistory(rawExpr, formatted);
        setStepsList([]);
        return;
      }
      if (typeof res !== 'number' || !Number.isFinite(res)) throw new Error('Undefined');
      setAnswer(res);
      setCommittedNumeric(res);
      setCommittedComplex(null);
      setJustCommitted(true);
      const formatted = formatResult(res, 0, settings.fixedDecimals, settings.decimalPlaces);
      onPushHistory(rawExpr, formatted);
      const steps = buildEvalSteps(rawExpr, ctx);
      setStepsList(steps);
      setStepIdx(Math.max(0, steps.length - 1));
    } catch (err) {
      const msg = err instanceof TrigUndefinedError ? `Undefined (${err.diag})` : 'Undefined';
      setOverrideDisplay({ text: 'Undefined', status: msg, exprLabel: rawExpr });
    }
  };

  // Handle external run requests from Formula Library or History
  useEffect(() => {
    if (!pendingRunTrigger) return;
    const { expr: targetExpr, formulaId, mode } = pendingRunTrigger;
    exprRef.current = targetExpr;
    caretRef.current = targetExpr.length;
    selEndRef.current = targetExpr.length;
    setExpr(targetExpr);
    setActiveFormulaId(formulaId);
    setJustCommitted(false);
    setOverrideDisplay(null);
    clearPendingRun();
    if (mode === 'solve') {
      startSolveMode(targetExpr);
    } else {
      handleRunFormula(true, targetExpr);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [pendingRunTrigger?.nonce]);

  const stepCalcForward = () => {
    if (!calcSession) return;
    const raw = promptValue.trim();
    if (!raw) {
      onToast('Enter a value');
      return;
    }
    let num = NaN;
    try {
      const ev = evaluateExpr(raw, evalCtx);
      num = typeof ev === 'number' ? ev : Number(ev);
    } catch {
      num = NaN;
    }
    if (!Number.isFinite(num)) {
      onToast('Enter a valid number');
      return;
    }

    const { mode, expr: sExpr, vars, index, targetVar, isEquation, displayExpr } = calcSession;
    const isTargetStep = mode === 'solve' && !isEquation && index === vars.length;

    if (isTargetStep && targetVar) {
      exitSubModes();
      try {
        const roots = solveAllRoots(sExpr, targetVar, num, evalCtx);
        const primary = roots[0];
        setValues((prev) => ({ ...prev, [targetVar]: primary }));
        setAnswer(primary);
        setCommittedNumeric(primary);
        setJustCommitted(true);
        const text =
          roots.length > 1
            ? `${formatVar(targetVar)} = ${roots.map((r) => fmtNum(r, 7)).join(', ')}`
            : `${formatVar(targetVar)} = ${fmtNum(primary, 8)}`;
        setOverrideDisplay({
          text,
          status: roots.length > 1 ? `${roots.length} roots found` : `Solved for ${formatVar(targetVar)} (target ${num})`,
          exprLabel: displayExpr || sExpr,
        });
        onPushHistory(`SOLVE ${formatVar(targetVar)}: ${displayExpr || sExpr} = ${num}`, text);
      } catch (e) {
        setOverrideDisplay({ text: 'No root', status: e instanceof Error ? e.message : 'Did not converge' });
      }
      return;
    }

    const currentVar = vars[index];
    const nextValues = { ...values, [currentVar]: num };
    setValues(nextValues);

    const total = mode === 'solve' && !isEquation ? vars.length + 1 : vars.length;
    if (index + 1 < total) {
      openCalcStep({ ...calcSession, index: index + 1 });
    } else if (mode === 'solve' && isEquation && targetVar) {
      exitSubModes();
      try {
        const roots = solveAllRoots(sExpr, targetVar, 0, { ...evalCtx, values: nextValues });
        const primary = roots[0];
        setValues({ ...nextValues, [targetVar]: primary });
        setAnswer(primary);
        setCommittedNumeric(primary);
        setJustCommitted(true);
        const text =
          roots.length > 1
            ? `${formatVar(targetVar)} = ${roots.map((r) => fmtNum(r, 7)).join(', ')}`
            : `${formatVar(targetVar)} = ${fmtNum(primary, 8)}`;
        setOverrideDisplay({
          text,
          status: roots.length > 1 ? `${roots.length} roots found` : `Solved for ${formatVar(targetVar)}`,
          exprLabel: displayExpr || sExpr,
        });
        onPushHistory(`SOLVE ${formatVar(targetVar)}: ${displayExpr || sExpr}`, text);
      } catch (e) {
        setOverrideDisplay({ text: 'No root', status: e instanceof Error ? e.message : 'Did not converge' });
      }
    } else {
      commitEvaluation(sExpr, nextValues);
    }
  };

  const promptValueRef = useRef(promptValue);
  promptValueRef.current = promptValue;

  const stopHold = () => {
    if (holdDelayRef.current !== null) {
      window.clearTimeout(holdDelayRef.current);
      holdDelayRef.current = null;
    }
    if (holdRepeatRef.current !== null) {
      window.clearInterval(holdRepeatRef.current);
      holdRepeatRef.current = null;
    }
  };

  useEffect(() => () => stopHold(), []);

  const syncExprCaretFromDom = () => {
    const el = inputRef.current;
    if (!el) return;
    caretRef.current = el.selectionStart ?? exprRef.current.length;
    selEndRef.current = el.selectionEnd ?? caretRef.current;
  };

  const applyCaretToInput = (el: HTMLInputElement | null, pos: number) => {
    if (!el) return;
    requestAnimationFrame(() => {
      try {
        if (document.activeElement !== el) el.focus({ preventScroll: true });
        const clamped = Math.max(0, Math.min(pos, el.value.length));
        el.setSelectionRange(clamped, clamped);
        // Gently keep the caret visible inside narrow scrolled inputs
        const avgCharW = 8.8;
        const approxX = clamped * avgCharW;
        const pad = 28;
        if (approxX < el.scrollLeft + pad) {
          el.scrollLeft = Math.max(0, approxX - pad);
        } else if (approxX > el.scrollLeft + el.clientWidth - pad) {
          el.scrollLeft = approxX - el.clientWidth + pad;
        }
      } catch {
        // Ignore selection errors on unsupported inputs
      }
    });
  };

  const stepCodepoint = (text: string, pos: number, dir: -1 | 1): number => {
    const clamped = Math.max(0, Math.min(pos, text.length));
    if (dir < 0) {
      if (clamped <= 0) return 0;
      const chars = Array.from(text.slice(0, clamped));
      const last = chars[chars.length - 1] || '';
      return Math.max(0, clamped - last.length);
    }
    if (clamped >= text.length) return text.length;
    const cp = text.codePointAt(clamped);
    const len = cp !== undefined && cp > 0xffff ? 2 : 1;
    return Math.min(text.length, clamped + len);
  };

  const moveCaret = (dir: -1 | 1) => {
    feedback('tap');
    if (calcSession) {
      const val = promptValueRef.current;
      const el = promptInputRef.current;
      const cur = el && document.activeElement === el ? (el.selectionStart ?? promptCaretRef.current) : promptCaretRef.current;
      const nextPos = stepCodepoint(val, cur, dir);
      promptCaretRef.current = nextPos;
      applyCaretToInput(el, nextPos);
      return;
    }
    const val = exprRef.current;
    const el = inputRef.current;
    const base = el && document.activeElement === el ? (dir < 0 ? (el.selectionStart ?? caretRef.current) : (el.selectionEnd ?? caretRef.current)) : caretRef.current;
    const nextPos = stepCodepoint(val, base, dir);
    caretRef.current = nextPos;
    selEndRef.current = nextPos;
    applyCaretToInput(el, nextPos);
  };

  const startHold = (action: () => void) => {
    stopHold();
    holdActionRef.current = action;
    action();
    holdDelayRef.current = window.setTimeout(() => {
      holdRepeatRef.current = window.setInterval(() => holdActionRef.current(), 70);
    }, 340);
  };

  // Keep caret within bounds whenever expr is replaced externally (e.g. Load Formula, Clear)
  useEffect(() => {
    if (caretRef.current > expr.length) caretRef.current = expr.length;
    if (selEndRef.current > expr.length) selEndRef.current = expr.length;
  }, [expr]);

  const insertToken = (token: string) => {
    if (calcSession) {
      const curVal = calcSession.pristine ? '' : promptValueRef.current;
      const pos = calcSession.pristine ? 0 : Math.min(promptCaretRef.current, curVal.length);
      const next = curVal.slice(0, pos) + token + curVal.slice(pos);
      const nextPos = pos + token.length;
      promptValueRef.current = next;
      promptCaretRef.current = nextPos;
      setPromptValue(next);
      setCalcSession((prev) => (prev ? { ...prev, pristine: false } : null));
      applyCaretToInput(promptInputRef.current, nextPos);
      return;
    }
    setOverrideDisplay(null);
    if (justCommitted) {
      setJustCommitted(false);
      const next =
        CHAIN_OPERATORS.has(token) && committedNumeric !== null && Number.isFinite(committedNumeric)
          ? `Ans${token}`
          : token;
      exprRef.current = next;
      caretRef.current = next.length;
      selEndRef.current = next.length;
      setExpr(next);
      applyCaretToInput(inputRef.current, next.length);
      return;
    }

    const cur = exprRef.current;
    const el = inputRef.current;
    const start = Math.max(0, Math.min(el && document.activeElement === el ? (el.selectionStart ?? caretRef.current) : caretRef.current, cur.length));
    const end = Math.max(start, Math.min(el && document.activeElement === el ? (el.selectionEnd ?? selEndRef.current) : selEndRef.current, cur.length));

    // Smart skip over existing closing paren when typing ')'
    if (token === ')' && start === end && cur[start] === ')') {
      const nextPos = start + 1;
      caretRef.current = nextPos;
      selEndRef.current = nextPos;
      applyCaretToInput(el, nextPos);
      return;
    }

    // Wrap highlighted selection when pressing '(' or a function like 'sin('
    if (start !== end && token.endsWith('(')) {
      const wrapped = `${token}${cur.slice(start, end)})`;
      const next = cur.slice(0, start) + wrapped + cur.slice(end);
      const nextPos = start + wrapped.length;
      exprRef.current = next;
      caretRef.current = nextPos;
      selEndRef.current = nextPos;
      setExpr(next);
      applyCaretToInput(el, nextPos);
      return;
    }

    const next = cur.slice(0, start) + token + cur.slice(end);
    const nextPos = start + token.length;
    exprRef.current = next;
    caretRef.current = nextPos;
    selEndRef.current = nextPos;
    setExpr(next);
    applyCaretToInput(el, nextPos);
  };

  const handleBackspace = () => {
    feedback('del');
    if (calcSession) {
      setCalcSession((prev) => (prev ? { ...prev, pristine: false } : null));
      const cur = promptValueRef.current;
      const el = promptInputRef.current;
      const pos = el && document.activeElement === el ? (el.selectionStart ?? promptCaretRef.current) : promptCaretRef.current;
      const end = el && document.activeElement === el ? (el.selectionEnd ?? pos) : pos;
      if (end > pos) {
        const next = cur.slice(0, pos) + cur.slice(end);
        promptValueRef.current = next;
        promptCaretRef.current = pos;
        setPromptValue(next);
        applyCaretToInput(el, pos);
        return;
      }
      const { next, caret } = smartBackspace(cur, pos);
      promptValueRef.current = next;
      promptCaretRef.current = caret;
      setPromptValue(next);
      applyCaretToInput(el, caret);
      return;
    }
    setOverrideDisplay(null);
    setJustCommitted(false);
    const cur = exprRef.current;
    const el = inputRef.current;
    const start = Math.max(0, Math.min(el && document.activeElement === el ? (el.selectionStart ?? caretRef.current) : caretRef.current, cur.length));
    const end = Math.max(start, Math.min(el && document.activeElement === el ? (el.selectionEnd ?? selEndRef.current) : selEndRef.current, cur.length));
    if (end > start) {
      const next = cur.slice(0, start) + cur.slice(end);
      exprRef.current = next;
      caretRef.current = start;
      selEndRef.current = start;
      setExpr(next);
      applyCaretToInput(el, start);
      return;
    }
    const { next, caret } = smartBackspace(cur, start);
    exprRef.current = next;
    caretRef.current = caret;
    selEndRef.current = caret;
    setExpr(next);
    applyCaretToInput(el, caret);
  };

  const handleClear = () => {
    feedback('del');
    if (calcSession || solvePickerVars || tableOpen || overrideDisplay) {
      exitSubModes();
      return;
    }
    exprRef.current = '';
    caretRef.current = 0;
    selEndRef.current = 0;
    setExpr('');
    setActiveFormulaId(null);
    setCommittedNumeric(null);
    setCommittedComplex(null);
    setJustCommitted(false);
    setSdMode(0);
    setStepsList([]);
  };

  const handleEquals = () => {
    feedback('eq');
    if (calcSession) {
      stepCalcForward();
      return;
    }
    handleRunFormula(false);
  };

  const handleKeyPress = (base: string, shift?: string, alpha?: string) => {
    feedback('tap');
    let tok = base;
    if (shiftMode && shift) tok = shift;
    else if (alphaMode && alpha) tok = alpha;
    insertToken(tok);
    if (shiftMode) setShiftMode(false);
    if (alphaMode) setAlphaMode(false);
  };

  const handleToggleSD = () => {
    feedback('tap');
    if (liveEval.ok && liveEval.isComplex) {
      setSdMode((m) => (m === 0 ? 1 : 0));
      return;
    }
    if (committedComplex && !liveEval.ok) {
      setSdMode((m) => (m === 0 ? 1 : 0));
      return;
    }
    const targetNum = liveEval.ok && !liveEval.isComplex ? liveEval.value : committedNumeric;
    if (targetNum === null || !Number.isFinite(targetNum)) {
      onToast('Calculate a number first');
      return;
    }
    const sym = toExactSymbolic(targetNum);
    const frac = toFraction(targetNum);
    if (sdMode === 0) {
      if (sym || frac !== String(targetNum)) setSdMode(1);
      else setSdMode(2);
    } else if (sdMode === 1) {
      setSdMode(2);
    } else {
      setSdMode(0);
    }
  };

  const generateTable = () => {
    const raw = expr.trim();
    if (!raw) {
      onToast('Enter a formula first');
      return;
    }
    const vName = tableCfg.v.trim() || 'x';
    const start = Number(tableCfg.start);
    const end = Number(tableCfg.end);
    const step = Number(tableCfg.step);
    if (!Number.isFinite(start) || !Number.isFinite(end) || !Number.isFinite(step) || step <= 0 || end < start) {
      onToast('Enter a valid range and positive step');
      return;
    }
    const rows: Array<{ x: number; y: string }> = [];
    for (let x = start, count = 0; x <= end + 1e-12 && count < 60; x += step, count++) {
      const xr = Number(x.toPrecision(7));
      try {
        const res = evaluateExpr(raw, { ...evalCtx, values: { ...values, [vName]: xr } });
        const y = typeof res === 'number' && Number.isFinite(res) ? fmtNum(res, 7) : 'Undefined';
        rows.push({ x: xr, y });
      } catch {
        rows.push({ x: xr, y: 'Undefined' });
      }
    }
    setTableRows(rows);
    setTableOpen(true);
    setCalcSession(null);
    setSolvePickerVars(null);
  };

  const copyResult = () => {
    feedback('tap');
    const txt = activeResultText;
    if (!txt || txt === '—') return;
    navigator.clipboard?.writeText(txt).then(
      () => onToast(`Copied ${txt}`),
      () => onToast('Copy unavailable')
    );
  };

  const sdLabel = sdMode === 1 ? (liveEval.ok && liveEval.isComplex ? 'POLAR' : 'EXACT') : sdMode === 2 ? 'SCI' : 'DEC';
  const showSteps = settings.stepsEnabled && stepsList.length > 0 && !calcSession && !solvePickerVars && !tableOpen;

  return (
    <div className="flex flex-col w-full min-w-0 h-full min-h-0 overflow-y-auto overflow-x-hidden no-scrollbar bg-[var(--surface)]">
      {/* Main LCD Display Panel */}
      <div className="flex-1 min-h-[112px] w-full min-w-0 flex flex-col justify-between px-3.5 sm:px-4 py-1.5 sm:py-3 bg-[var(--display-bg)] border-b border-[var(--border)] overflow-hidden">
        {/* Status / Mode Metadata Row */}
        <div className="flex items-center justify-between gap-2 shrink-0">
          <div className="flex items-center gap-2 text-[11px] font-medium text-[var(--text-muted)] truncate">
            {shiftMode && <span className="font-bold text-[var(--warning)]">SHIFT</span>}
            {alphaMode && <span className="font-bold text-[var(--violet)]">ALPHA</span>}
            {calcSession && <span className="font-bold text-[var(--primary)]">{calcSession.mode === 'solve' ? 'SOLVE' : 'CALC'}</span>}
            {solvePickerVars && <span className="font-bold text-[var(--success)]">SOLVE</span>}
            {tableOpen && <span className="font-bold text-[var(--accent)]">TABLE</span>}
            <span>{settings.degreeMode ? 'DEG' : 'RAD'}</span>
            <span aria-hidden="true">·</span>
            <span>{sdLabel}</span>
            {settings.fixedDecimals && (
              <>
                <span aria-hidden="true">·</span>
                <span>FIX {settings.decimalPlaces}</span>
              </>
            )}
          </div>
          <div className="flex items-center gap-1 shrink-0">
            {expr.trim() && (
              <button
                type="button"
                onClick={() => { feedback('tap'); onOpenGraphWithExpr(expr); }}
                className="h-7 px-2.5 rounded-lg text-[11px] font-semibold text-[var(--text-secondary)] hover:text-[var(--text)] hover:bg-[var(--surface-elevated)] inline-flex items-center gap-1 transition-colors"
                title="Plot active expression"
              >
                <LineChart className="w-3.5 h-3.5" />
                <span className="hidden sm:inline">Plot</span>
              </button>
            )}
            <button
              type="button"
              onClick={copyResult}
              className="h-7 px-2.5 rounded-lg text-[11px] font-semibold text-[var(--text-secondary)] hover:text-[var(--text)] hover:bg-[var(--surface-elevated)] inline-flex items-center gap-1 transition-colors"
              aria-label="Copy answer"
            >
              <Copy className="w-3.5 h-3.5" />
              <span>Copy</span>
            </button>
          </div>
        </div>

        {/* Natural KaTeX Expression Line */}
        <div
          onClick={() => inputRef.current?.focus({ preventScroll: true })}
          title="Tap to edit expression"
          className="flex items-center justify-end min-h-[22px] sm:min-h-[32px] w-full min-w-0 overflow-x-auto no-scrollbar text-right text-[var(--text-secondary)] py-0.5 shrink-0 cursor-text"
        >
          {overrideDisplay?.exprLabel || expr.trim() ? (
            <MathText
              expr={overrideDisplay?.exprLabel || expr}
              className="text-[16px] sm:text-[19px] whitespace-nowrap"
            />
          ) : (
            <span className="text-xs sm:text-sm text-[var(--text-muted)]">Ready</span>
          )}
        </div>

        {/* Inline CALC / SOLVE Prompt */}
        {calcSession && (
          <div className="flex items-center gap-3 py-1.5 border-b-2 border-[var(--primary)] shrink-0">
            <span className="font-mono-num text-lg font-bold text-[var(--primary)] whitespace-nowrap">
              {calcSession.mode === 'solve' && !calcSession.isEquation && calcSession.index === calcSession.vars.length
                ? 'Target ='
                : `${formatVar(calcSession.vars[calcSession.index])} =`}
            </span>
            <input
              ref={promptInputRef}
              type="text"
              inputMode={keypadOnly ? 'none' : 'decimal'}
              value={promptValue}
              onChange={(e) => {
                promptValueRef.current = e.target.value;
                promptCaretRef.current = e.target.selectionStart ?? e.target.value.length;
                setPromptValue(e.target.value);
                setCalcSession((prev) => (prev ? { ...prev, pristine: false } : null));
              }}
              onClick={() => { promptCaretRef.current = promptInputRef.current?.selectionStart ?? promptValueRef.current.length; }}
              onSelect={() => { promptCaretRef.current = promptInputRef.current?.selectionStart ?? promptValueRef.current.length; }}
              onKeyUp={() => { promptCaretRef.current = promptInputRef.current?.selectionStart ?? promptValueRef.current.length; }}
              onKeyDown={(e) => {
                if (e.key === 'Enter') { e.preventDefault(); stepCalcForward(); }
                if (e.key === 'Escape') { e.preventDefault(); exitSubModes(); }
              }}
              placeholder="0"
              className="flex-1 min-w-0 bg-transparent text-right font-mono-num text-2xl font-bold text-[var(--text)] caret-[var(--primary)] outline-none"
            />
            <span className="text-xs font-mono-num text-[var(--text-muted)] shrink-0">
              {calcSession.index + 1}/
              {calcSession.mode === 'solve' && !calcSession.isEquation
                ? calcSession.vars.length + 1
                : calcSession.vars.length}
            </span>
            <button
              type="button"
              onClick={exitSubModes}
              className="p-1 text-[var(--text-muted)] hover:text-[var(--text)]"
              aria-label="Cancel prompt"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        )}

        {/* Inline SOLVE Variable Picker */}
        {solvePickerVars && (
          <div className="flex items-center flex-wrap gap-2 py-1.5 shrink-0">
            <span className="text-xs font-semibold text-[var(--success)]">Solve for:</span>
            {solvePickerVars.vars.map((v) => (
              <button
                key={v}
                type="button"
                onClick={() => {
                  feedback('tap');
                  openCalcStep({
                    mode: 'solve',
                    expr: solvePickerVars.solverExpr,
                    displayExpr: solvePickerVars.rawExpr,
                    isEquation: solvePickerVars.isEq,
                    vars: solvePickerVars.vars.filter((x) => x !== v),
                    targetVar: v,
                    index: 0,
                    pristine: false,
                  });
                }}
                className="h-8 px-3 rounded-lg bg-[var(--success-soft)] text-[var(--success)] font-mono-num text-sm font-bold hover:opacity-85 transition-opacity"
              >
                {formatVar(v)}
              </button>
            ))}
            <button
              type="button"
              onClick={exitSubModes}
              className="ml-auto text-xs text-[var(--text-muted)] hover:text-[var(--text)] px-2 py-1"
            >
              Cancel
            </button>
          </div>
        )}

        {/* Inline Table View */}
        {tableOpen && (
          <div className="flex-1 min-h-0 flex flex-col gap-1.5 my-1 overflow-hidden">
            <div className="flex items-center gap-1.5 shrink-0 text-xs">
              <input
                value={tableCfg.v}
                onChange={(e) => setTableCfg((c) => ({ ...c, v: e.target.value }))}
                className="w-12 h-7 px-2 rounded-md bg-[var(--surface-card)] border border-[var(--border-strong)] font-mono-num text-center"
                placeholder="var"
                aria-label="Table variable"
              />
              <input
                type="number"
                value={tableCfg.start}
                onChange={(e) => setTableCfg((c) => ({ ...c, start: e.target.value }))}
                className="w-16 h-7 px-2 rounded-md bg-[var(--surface-card)] border border-[var(--border-strong)] font-mono-num text-center"
                placeholder="min"
              />
              <input
                type="number"
                value={tableCfg.end}
                onChange={(e) => setTableCfg((c) => ({ ...c, end: e.target.value }))}
                className="w-16 h-7 px-2 rounded-md bg-[var(--surface-card)] border border-[var(--border-strong)] font-mono-num text-center"
                placeholder="max"
              />
              <input
                type="number"
                value={tableCfg.step}
                onChange={(e) => setTableCfg((c) => ({ ...c, step: e.target.value }))}
                className="w-14 h-7 px-2 rounded-md bg-[var(--surface-card)] border border-[var(--border-strong)] font-mono-num text-center"
                placeholder="step"
              />
              <button
                type="button"
                onClick={generateTable}
                className="h-7 px-2.5 rounded-md bg-[var(--primary)] text-[var(--on-primary)] font-semibold"
              >
                Go
              </button>
              <button
                type="button"
                onClick={() => setTableOpen(false)}
                className="ml-auto p-1 text-[var(--text-muted)]"
                aria-label="Close table"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <div className="flex-1 overflow-y-auto thin-scroll rounded-lg border border-[var(--border)] bg-[var(--surface-card)]">
              <table className="w-full text-xs font-mono-num">
                <thead className="sticky top-0 bg-[var(--surface-elevated)] text-[var(--text-secondary)]">
                  <tr>
                    <th className="py-1 px-3 text-left">{tableCfg.v}</th>
                    <th className="py-1 px-3 text-right">f({tableCfg.v})</th>
                  </tr>
                </thead>
                <tbody>
                  {tableRows.map((r, i) => (
                    <tr key={i} className="border-t border-[var(--border)]">
                      <td className="py-1 px-3 text-[var(--text-secondary)]">{r.x}</td>
                      <td className="py-1 px-3 text-right font-semibold text-[var(--text)]">{r.y}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {/* Step-by-Step Viewer inside LCD when enabled */}
        {showSteps && (
          <div className="my-1 px-3 py-2 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] flex items-center justify-between gap-2 shrink-0">
            <div className="min-w-0 flex-1 overflow-x-auto no-scrollbar">
              <div className="text-[11px] font-semibold text-[var(--primary)]">
                Step {stepIdx + 1}/{stepsList.length} · {stepsList[stepIdx].label}
              </div>
              <div className="text-sm font-mono-num text-[var(--text)] truncate">
                {stepsList[stepIdx].isWarn ? (
                  <span className="text-[var(--warning)]">{stepsList[stepIdx].expr}</span>
                ) : (
                  <MathText expr={stepsList[stepIdx].raw || stepsList[stepIdx].expr} />
                )}
              </div>
            </div>
            <div className="flex flex-col gap-0.5 shrink-0">
              <button
                type="button"
                disabled={stepIdx <= 0}
                onClick={() => setStepIdx((i) => Math.max(0, i - 1))}
                className="p-0.5 rounded hover:bg-[var(--surface-elevated)] disabled:opacity-30"
                aria-label="Previous step"
              >
                <ChevronUp className="w-4 h-4" />
              </button>
              <button
                type="button"
                disabled={stepIdx >= stepsList.length - 1}
                onClick={() => setStepIdx((i) => Math.min(stepsList.length - 1, i + 1))}
                className="p-0.5 rounded hover:bg-[var(--surface-elevated)] disabled:opacity-30"
                aria-label="Next step"
              >
                <ChevronDown className="w-4 h-4" />
              </button>
            </div>
          </div>
        )}

        {/* BIG REAL-TIME MAIN RESULT */}
        {!tableOpen && !calcSession && (
          <div
            onClick={() => {
              if ((liveEval.ok && !liveEval.isComplex) || committedNumeric !== null) handleToggleSD();
            }}
            role="status"
            aria-live="polite"
            title="Tap to toggle Decimal / Exact / Scientific"
            className={`text-right font-mono-num font-bold tracking-tight w-full min-w-0 overflow-x-auto no-scrollbar whitespace-nowrap cursor-pointer select-all leading-tight shrink-0 ${
              liveEval.kind === 'undefined' || overrideDisplay?.text === 'Undefined'
                ? 'text-[var(--danger)] text-[clamp(22px,4.5vh,36px)]'
                : liveEval.kind === 'missing_vars' || liveEval.kind === 'equation'
                  ? 'text-[var(--primary)] text-[clamp(20px,4vh,30px)]'
                  : 'text-[var(--text)] text-[clamp(26px,5.4vh,42px)]'
            }`}
          >
            {activeResultText}
          </div>
        )}

        {/* Bottom Quiet Status Line */}
        <div className="flex items-center justify-between gap-2 text-[11.5px] text-[var(--text-muted)] shrink-0 pt-0.5">
          <span className="truncate">{activeStatusText}</span>
          {!liveEval.ok && committedNumeric !== null && !overrideDisplay && expr.trim() && (
            <span className="font-mono-num text-[var(--text-secondary)] shrink-0">
              Ans = {fmtNum(answer, 6)}
            </span>
          )}
        </div>
      </div>

      {/* Expression Editor Input + Cursor Navigation + Keyboard Toggle + Save */}
      <div className="flex items-center gap-1 sm:gap-1.5 w-full min-w-0 px-2.5 sm:px-3 pt-1.5 sm:pt-2.5 pb-1 sm:pb-1.5 shrink-0">
        <input
          ref={inputRef}
          type="text"
          inputMode={keypadOnly ? 'none' : 'text'}
          value={expr}
          onChange={(e) => {
            setOverrideDisplay(null);
            setJustCommitted(false);
            exprRef.current = e.target.value;
            caretRef.current = e.target.selectionStart ?? e.target.value.length;
            selEndRef.current = e.target.selectionEnd ?? caretRef.current;
            setExpr(e.target.value);
          }}
          onClick={syncExprCaretFromDom}
          onSelect={syncExprCaretFromDom}
          onKeyUp={syncExprCaretFromDom}
          onFocus={syncExprCaretFromDom}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              e.preventDefault();
              handleEquals();
            }
          }}
          autoComplete="off"
          autoCorrect="off"
          autoCapitalize="off"
          spellCheck={false}
          placeholder="Tap keys or type formula…"
          aria-label="Formula expression input"
          className="flex-1 min-w-0 h-9 sm:h-10 px-2.5 sm:px-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-[14px] sm:text-[15px] font-mono-num text-[var(--text)] caret-[var(--primary)] placeholder:text-[var(--text-muted)] placeholder:text-xs outline-none focus:border-[var(--primary)] transition-colors"
        />

        {/* Cursor Navigation Arrows (Hold to repeat) */}
        <div className="flex items-center shrink-0 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] overflow-hidden">
          <button
            type="button"
            onPointerDown={(e) => { e.preventDefault(); startHold(() => moveCaret(-1)); }}
            onPointerUp={stopHold}
            onPointerLeave={stopHold}
            onPointerCancel={stopHold}
            onContextMenu={(e) => e.preventDefault()}
            onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); moveCaret(-1); } }}
            aria-label="Move cursor left"
            title="Move cursor left (hold to repeat)"
            className="calc-key w-7 sm:w-8 h-9 sm:h-10 flex items-center justify-center text-[var(--text-secondary)] hover:text-[var(--text)] hover:bg-[var(--surface-elevated)] border-r border-[var(--border)]"
          >
            <ChevronLeft className="w-4 h-4" />
          </button>
          <button
            type="button"
            onPointerDown={(e) => { e.preventDefault(); startHold(() => moveCaret(1)); }}
            onPointerUp={stopHold}
            onPointerLeave={stopHold}
            onPointerCancel={stopHold}
            onContextMenu={(e) => e.preventDefault()}
            onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); moveCaret(1); } }}
            aria-label="Move cursor right"
            title="Move cursor right (hold to repeat)"
            className="calc-key w-7 sm:w-8 h-9 sm:h-10 flex items-center justify-center text-[var(--text-secondary)] hover:text-[var(--text)] hover:bg-[var(--surface-elevated)]"
          >
            <ChevronRight className="w-4 h-4" />
          </button>
        </div>

        {/* Toggle mobile soft keyboard */}
        {onToggleKeypadOnly && (
          <button
            type="button"
            onClick={() => {
              feedback('tap');
              onToggleKeypadOnly();
              if (keypadOnly) {
                requestAnimationFrame(() => inputRef.current?.focus({ preventScroll: true }));
              }
            }}
            aria-label={keypadOnly ? 'Enable phone keyboard' : 'Hide phone keyboard (keypad only)'}
            aria-pressed={!keypadOnly}
            title={keypadOnly ? 'Soft keyboard hidden — tap to show' : 'Soft keyboard enabled — tap for keypad-only'}
            className={`calc-key w-9 h-9 sm:h-10 rounded-xl border flex items-center justify-center shrink-0 transition-colors ${
              !keypadOnly
                ? 'bg-[var(--primary-soft)] border-[var(--primary)]/40 text-[var(--primary)]'
                : 'bg-[var(--surface-card)] border-[var(--border)] text-[var(--text-muted)] hover:text-[var(--text)]'
            }`}
          >
            <Keyboard className="w-4 h-4" />
          </button>
        )}

        <button
          type="button"
          onClick={() => { feedback('tap'); onOpenSaveModal(); }}
          aria-label="Save formula"
          title="Save formula"
          className="h-9 sm:h-10 px-2.5 sm:px-3 rounded-xl bg-[var(--surface-elevated)] hover:bg-[var(--surface-pressed)] text-[var(--text)] text-xs font-semibold inline-flex items-center gap-1 shrink-0 transition-colors border border-[var(--border)]"
        >
          <Bookmark className="w-3.5 h-3.5 text-[var(--primary)]" />
          <span className="hidden sm:inline">Save</span>
        </button>
      </div>

      {/* Quick Variables & Constants Strip */}
      <div className="flex items-center gap-1 sm:gap-1.5 w-full min-w-0 px-2.5 sm:px-3 py-0.5 sm:py-1 overflow-x-auto no-scrollbar shrink-0">
        {QUICK_VARS.map((sym) => {
          const normKey = sym === 'θ' ? 'theta' : sym === 'α' ? 'alpha' : sym;
          const isStored = values[normKey] !== undefined;
          const isConst = sym === 'g' || sym === 'π' || sym === 'e' || sym === 'i';
          return (
            <button
              key={sym}
              type="button"
              onClick={() => { feedback('tap'); insertToken(sym); }}
              title={isStored ? `${sym} = ${values[normKey]}` : undefined}
              className={`h-7 sm:h-8 min-w-[34px] sm:min-w-[38px] px-2 sm:px-2.5 rounded-lg font-mono-num text-[12px] sm:text-[13px] font-semibold shrink-0 border transition-colors ${
                isStored
                  ? 'bg-[var(--success-soft)] text-[var(--success)] border-[var(--success)]/30'
                  : isConst
                    ? 'bg-[var(--accent-soft)] text-[var(--accent)] border-[var(--accent)]/25'
                    : 'bg-[var(--surface-card)] text-[var(--text-secondary)] border-[var(--border)] hover:text-[var(--text)]'
              }`}
            >
              {sym}
            </button>
          );
        })}
      </div>

      {/* Mode Controls Strip */}
      <div className="grid grid-cols-6 gap-1 sm:gap-1.5 w-full min-w-0 px-2.5 sm:px-3 py-0.5 sm:py-1 shrink-0">
        <button
          type="button"
          onClick={() => { feedback('tap'); setShiftMode((s) => !s); setAlphaMode(false); }}
          className={`h-7 sm:h-8 min-w-0 px-0.5 rounded-lg text-[10px] sm:text-[11px] font-bold tracking-tight sm:tracking-wide border transition-colors truncate ${
            shiftMode
              ? 'bg-[var(--warning)] text-[#09090b] border-[var(--warning)]'
              : 'bg-[var(--surface-card)] text-[var(--warning)] border-[var(--border)]'
          }`}
        >
          SHIFT
        </button>
        <button
          type="button"
          onClick={() => { feedback('tap'); setAlphaMode((a) => !a); setShiftMode(false); }}
          className={`h-7 sm:h-8 min-w-0 px-0.5 rounded-lg text-[10px] sm:text-[11px] font-bold tracking-tight sm:tracking-wide border transition-colors truncate ${
            alphaMode
              ? 'bg-[var(--violet)] text-white border-[var(--violet)]'
              : 'bg-[var(--surface-card)] text-[var(--violet)] border-[var(--border)]'
          }`}
        >
          ALPHA
        </button>
        <button
          type="button"
          onClick={() => { feedback('eq'); handleRunFormula(true); }}
          className="h-7 sm:h-8 min-w-0 px-0.5 rounded-lg text-[10px] sm:text-[11px] font-bold tracking-tight sm:tracking-wide bg-[var(--surface-card)] text-[var(--primary)] border border-[var(--border)] hover:bg-[var(--primary-soft)] transition-colors truncate"
        >
          CALC
        </button>
        <button
          type="button"
          onClick={() => { feedback('tap'); startSolveMode(); }}
          className="h-7 sm:h-8 min-w-0 px-0.5 rounded-lg text-[10px] sm:text-[11px] font-bold tracking-tight sm:tracking-wide bg-[var(--surface-card)] text-[var(--success)] border border-[var(--border)] hover:bg-[var(--success-soft)] transition-colors truncate"
        >
          SOLVE
        </button>
        <button
          type="button"
          onClick={() => {
            feedback('tap');
            if (!expr.trim()) { onToast('Enter a formula for Table'); return; }
            try {
              const vs = getVariables(expr);
              if (vs.length) setTableCfg((c) => ({ ...c, v: formatVar(vs[0]) }));
            } catch { /* ignore */ }
            generateTable();
          }}
          className="h-7 sm:h-8 min-w-0 px-0.5 rounded-lg text-[10px] sm:text-[11px] font-bold tracking-tight sm:tracking-wide bg-[var(--surface-card)] text-[var(--accent)] border border-[var(--border)] hover:bg-[var(--accent-soft)] transition-colors truncate"
        >
          TABLE
        </button>
        <button
          type="button"
          onClick={handleToggleSD}
          className="h-7 sm:h-8 min-w-0 px-0.5 rounded-lg text-[10px] sm:text-[11px] font-bold bg-[var(--surface-card)] text-[var(--text-secondary)] border border-[var(--border)] hover:text-[var(--text)] transition-colors truncate"
        >
          S⇔D
        </button>
      </div>

      {/* Balanced Non-Stretching Keypad Grid */}
      <div className="w-full min-w-0 px-2.5 sm:px-3 pt-1 pb-2 flex flex-col gap-1 sm:gap-1.5 shrink-0">
        {/* Scientific Function Row */}
        <div className="grid grid-cols-6 gap-1 sm:gap-1.5 w-full min-w-0">
          {[
            { lbl: 'sin', sub: 'sin⁻¹', ins: 'sin(', sh: 'asin(', al: 'A' },
            { lbl: 'cos', sub: 'cos⁻¹', ins: 'cos(', sh: 'acos(', al: 'B' },
            { lbl: 'tan', sub: 'tan⁻¹', ins: 'tan(', sh: 'atan(', al: 'C' },
            { lbl: 'log', sub: '10ˣ', ins: 'log(', sh: '10^(', al: 'D' },
            { lbl: 'ln', sub: 'eˣ', ins: 'ln(', sh: 'exp(', al: 'E' },
            { lbl: '√', sub: 'x²', ins: 'sqrt(', sh: '^2', al: 'F' },
          ].map((k) => (
            <button
              key={k.lbl}
              type="button"
              onClick={() => handleKeyPress(k.ins, k.sh, k.al)}
              className="calc-key relative min-w-0 h-[clamp(32px,4.6vh,44px)] rounded-xl bg-[var(--key-fn)] text-[var(--key-fn-text)] border border-[var(--border)] text-[12px] sm:text-[13px] font-semibold flex flex-col items-center justify-center"
            >
              <span className={`absolute top-0.5 right-1 text-[7.5px] sm:text-[8px] font-bold leading-none ${shiftMode ? 'text-[var(--primary)]' : 'text-[var(--warning)]/80'}`}>
                {alphaMode ? k.al : k.sub}
              </span>
              <span className="mt-1">{shiftMode ? k.sub : k.lbl}</span>
            </button>
          ))}
        </div>

        {/* Main 5×5 Numeric & Operator Grid */}
        <div className="grid grid-cols-5 gap-1 sm:gap-1.5 w-full min-w-0">
          {/* Row 1 */}
          <button
            type="button"
            onClick={handleClear}
            className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-del)] text-[var(--key-del-text)] border border-[var(--border)] text-xs sm:text-sm font-bold"
          >
            AC
          </button>
          <button type="button" onClick={() => handleKeyPress('(')} className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-fn)] text-[var(--key-fn-text)] border border-[var(--border)] text-base font-semibold">(</button>
          <button type="button" onClick={() => handleKeyPress(')')} className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-fn)] text-[var(--key-fn-text)] border border-[var(--border)] text-base font-semibold">)</button>
          <button
            type="button"
            onClick={() => handleKeyPress('^', 'abs(')}
            className="calc-key relative min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-fn)] text-[var(--key-fn-text)] border border-[var(--border)] text-xs sm:text-sm font-semibold flex items-center justify-center"
          >
            <span className="absolute top-0.5 right-1.5 text-[7.5px] sm:text-[8px] font-bold text-[var(--warning)]/80">abs</span>
            {shiftMode ? 'abs' : 'xʸ'}
          </button>
          <button
            type="button"
            onPointerDown={(e) => { e.preventDefault(); startHold(handleBackspace); }}
            onPointerUp={stopHold}
            onPointerLeave={stopHold}
            onPointerCancel={stopHold}
            onContextMenu={(e) => e.preventDefault()}
            onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleBackspace(); } }}
            aria-label="Delete"
            title="Delete (hold to repeat)"
            className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-del)] text-[var(--key-del-text)] border border-[var(--border)] flex items-center justify-center"
          >
            <Delete className="w-4.5 h-4.5 sm:w-5 sm:h-5" />
          </button>

          {/* Row 2 */}
          <button
            type="button"
            onClick={() => handleKeyPress('^2', '^3')}
            className="calc-key relative min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-fn)] text-[var(--key-fn-text)] border border-[var(--border)] text-xs sm:text-sm font-semibold flex items-center justify-center"
          >
            <span className="absolute top-0.5 right-1.5 text-[7.5px] sm:text-[8px] font-bold text-[var(--warning)]/80">x³</span>
            {shiftMode ? 'x³' : 'x²'}
          </button>
          {['7', '8', '9'].map((d) => (
            <button key={d} type="button" onClick={() => handleKeyPress(d)} className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-num)] text-[var(--key-num-text)] border border-[var(--border)] text-lg sm:text-xl font-semibold font-mono-num">
              {d}
            </button>
          ))}
          <button type="button" onClick={() => handleKeyPress('/')} aria-label="Divide" className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-op)] text-[var(--key-op-text)] border border-[var(--key-op-border)] text-xl sm:text-2xl font-medium">÷</button>

          {/* Row 3 */}
          <button type="button" onClick={() => handleKeyPress('^(-1)', '%')} className="calc-key relative min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-fn)] text-[var(--key-fn-text)] border border-[var(--border)] text-xs sm:text-sm font-semibold flex items-center justify-center">
            <span className="absolute top-0.5 right-1.5 text-[7.5px] sm:text-[8px] font-bold text-[var(--warning)]/80">%</span>
            {shiftMode ? '%' : 'x⁻¹'}
          </button>
          {['4', '5', '6'].map((d) => (
            <button key={d} type="button" onClick={() => handleKeyPress(d)} className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-num)] text-[var(--key-num-text)] border border-[var(--border)] text-lg sm:text-xl font-semibold font-mono-num">
              {d}
            </button>
          ))}
          <button type="button" onClick={() => handleKeyPress('*')} aria-label="Multiply" className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-op)] text-[var(--key-op-text)] border border-[var(--key-op-border)] text-xl sm:text-2xl font-medium">×</button>

          {/* Row 4 */}
          <button type="button" onClick={() => handleKeyPress('Ans')} className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-fn)] text-[var(--key-fn-text)] border border-[var(--border)] text-xs sm:text-sm font-semibold">Ans</button>
          {['1', '2', '3'].map((d) => (
            <button key={d} type="button" onClick={() => handleKeyPress(d)} className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-num)] text-[var(--key-num-text)] border border-[var(--border)] text-lg sm:text-xl font-semibold font-mono-num">
              {d}
            </button>
          ))}
          <button type="button" onClick={() => handleKeyPress('-')} aria-label="Subtract" className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-op)] text-[var(--key-op-text)] border border-[var(--key-op-border)] text-xl sm:text-2xl font-medium">−</button>

          {/* Row 5 */}
          <button
            type="button"
            onClick={() => { feedback('eq'); handleRunFormula(true); }}
            className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--accent-soft)] text-[var(--accent)] border border-[var(--accent)]/25 text-[11px] sm:text-xs font-bold tracking-wide"
          >
            RUN
          </button>
          <button type="button" onClick={() => handleKeyPress('0')} className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-num)] text-[var(--key-num-text)] border border-[var(--border)] text-lg sm:text-xl font-semibold font-mono-num">0</button>
          <button type="button" onClick={() => handleKeyPress('.')} className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-num)] text-[var(--key-num-text)] border border-[var(--border)] text-xl sm:text-2xl font-bold">.</button>
          <button
            type="button"
            onClick={handleEquals}
            aria-label="Equals"
            className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-eq)] text-[var(--key-eq-text)] text-xl sm:text-2xl font-semibold shadow-sm"
          >
            =
          </button>
          <button type="button" onClick={() => handleKeyPress('+')} aria-label="Add" className="calc-key min-w-0 h-[clamp(38px,5.6vh,50px)] rounded-xl bg-[var(--key-op)] text-[var(--key-op-text)] border border-[var(--key-op-border)] text-xl sm:text-2xl font-medium">+</button>
        </div>
      </div>
    </div>
  );
}
