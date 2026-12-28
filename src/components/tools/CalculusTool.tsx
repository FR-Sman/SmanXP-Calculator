import { useEffect, useMemo, useRef, useState } from 'react';
import type { AppSettings } from '../../types/calculator';
import { compileForGraph, computeDerivative, computeIntegral, fmtNum } from '../../lib/mathEngine';
import { MathText } from '../MathText';

interface CalculusToolProps {
  initialExpr: string;
  values: Record<string, number>;
  answer: number;
  settings: AppSettings;
  onSendToCalc: (val: number, label: string) => void;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
}

export function CalculusTool({
  initialExpr,
  values,
  answer,
  settings,
  onSendToCalc,
  feedback,
}: CalculusToolProps) {
  const [mode, setMode] = useState<'deriv' | 'integ'>('deriv');
  const [expr, setExpr] = useState(initialExpr && /x/.test(initialExpr) ? initialExpr : 'x^2 + 1');
  const [vName, setVName] = useState('x');
  const [point, setPoint] = useState('2');
  const [boundA, setBoundA] = useState('0');
  const [boundB, setBoundB] = useState('3');
  const canvasRef = useRef<HTMLCanvasElement>(null);

  const gravity = settings.gravity.mode === 'original' ? 9.80665 : settings.gravity.value;
  const ctxObj = useMemo(
    () => ({ values, answer, degreeMode: settings.degreeMode, gravity }),
    [values, answer, settings.degreeMode, gravity]
  );

  const result = useMemo(() => {
    const cleanExpr = expr.trim();
    const v = vName.trim() || 'x';
    if (!cleanExpr) return { ok: false as const, error: 'Enter a function f(x)' };
    try {
      if (mode === 'deriv') {
        const x0 = Number(point);
        if (!Number.isFinite(x0)) return { ok: false as const, error: 'Invalid point x₀' };
        const slope = computeDerivative(cleanExpr, v, x0, ctxObj);
        const fn = compileForGraph(cleanExpr, v, ctxObj);
        const y0 = fn ? fn(x0) : NaN;
        return { ok: true as const, mode: 'deriv' as const, val: slope, x0, y0, v, expr: cleanExpr };
      } else {
        const a = Number(boundA), b = Number(boundB);
        if (!Number.isFinite(a) || !Number.isFinite(b)) return { ok: false as const, error: 'Invalid bounds' };
        const area = computeIntegral(cleanExpr, v, a, b, ctxObj, 400);
        return { ok: true as const, mode: 'integ' as const, val: area, a, b, v, expr: cleanExpr };
      }
    } catch (e) {
      return { ok: false as const, error: e instanceof Error ? e.message : 'Calculation error' };
    }
  }, [mode, expr, vName, point, boundA, boundB, ctxObj]);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const rect = canvas.getBoundingClientRect();
    const w = Math.max(280, Math.round(rect.width || 440));
    const h = Math.max(240, Math.round(rect.height || 260));
    const dpr = window.devicePixelRatio || 1;
    canvas.width = w * dpr;
    canvas.height = h * dpr;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    const styles = getComputedStyle(document.documentElement);
    const bg = styles.getPropertyValue('--graph-bg').trim() || '#0c0f14';
    const gridColor = styles.getPropertyValue('--graph-grid').trim();
    const axisColor = styles.getPropertyValue('--graph-axis').trim();
    const primary = styles.getPropertyValue('--primary').trim() || '#f97316';
    const accent = styles.getPropertyValue('--accent').trim() || '#38bdf8';

    ctx.fillStyle = bg;
    ctx.fillRect(0, 0, w, h);

    const fn = compileForGraph(expr, vName.trim() || 'x', ctxObj);
    if (!fn) return;

    let xMin = -5, xMax = 5;
    if (mode === 'deriv') {
      const x0 = Number(point) || 0;
      xMin = x0 - 4; xMax = x0 + 4;
    } else {
      const a = Number(boundA) || 0, b = Number(boundB) || 3;
      const pad = Math.max(1.5, Math.abs(b - a) * 0.4);
      xMin = Math.min(a, b) - pad;
      xMax = Math.max(a, b) + pad;
    }

    let yMin = Infinity, yMax = -Infinity;
    for (let i = 0; i <= 120; i++) {
      const x = xMin + ((xMax - xMin) * i) / 120;
      const y = fn(x);
      if (Number.isFinite(y) && Math.abs(y) < 1e4) {
        yMin = Math.min(yMin, y);
        yMax = Math.max(yMax, y);
      }
    }
    if (!Number.isFinite(yMin)) { yMin = -5; yMax = 5; }
    yMin = Math.min(yMin, 0) - Math.max(1, (yMax - yMin) * 0.15);
    yMax = Math.max(yMax, 0) + Math.max(1, (yMax - yMin) * 0.15);

    const sx = (x: number) => ((x - xMin) / (xMax - xMin)) * w;
    const sy = (y: number) => h - ((y - yMin) / (yMax - yMin)) * h;

    ctx.strokeStyle = gridColor; ctx.lineWidth = 1;
    for (let i = 1; i < 8; i++) {
      ctx.beginPath(); ctx.moveTo((w * i) / 8, 0); ctx.lineTo((w * i) / 8, h); ctx.stroke();
      ctx.beginPath(); ctx.moveTo(0, (h * i) / 8); ctx.lineTo(w, (h * i) / 8); ctx.stroke();
    }
    ctx.strokeStyle = axisColor; ctx.lineWidth = 1.4;
    if (yMin <= 0 && yMax >= 0) { ctx.beginPath(); ctx.moveTo(0, sy(0)); ctx.lineTo(w, sy(0)); ctx.stroke(); }
    if (xMin <= 0 && xMax >= 0) { ctx.beginPath(); ctx.moveTo(sx(0), 0); ctx.lineTo(sx(0), h); ctx.stroke(); }

    // Shaded integral area
    if (mode === 'integ' && result.ok && result.mode === 'integ') {
      const lo = Math.min(result.a, result.b);
      const hi = Math.max(result.a, result.b);
      ctx.fillStyle = 'rgba(56, 189, 248, 0.24)';
      ctx.beginPath();
      ctx.moveTo(sx(lo), sy(0));
      for (let i = 0; i <= 140; i++) {
        const x = lo + ((hi - lo) * i) / 140;
        const y = fn(x);
        if (Number.isFinite(y)) ctx.lineTo(sx(x), sy(y));
      }
      ctx.lineTo(sx(hi), sy(0));
      ctx.closePath();
      ctx.fill();
    }

    // Main curve
    ctx.strokeStyle = primary; ctx.lineWidth = 2.5;
    ctx.beginPath();
    let started = false;
    for (let i = 0; i <= 240; i++) {
      const x = xMin + ((xMax - xMin) * i) / 240;
      const y = fn(x);
      if (!Number.isFinite(y)) { started = false; continue; }
      if (!started) { ctx.moveTo(sx(x), sy(y)); started = true; } else ctx.lineTo(sx(x), sy(y));
    }
    ctx.stroke();

    // Tangent line
    if (mode === 'deriv' && result.ok && result.mode === 'deriv' && Number.isFinite(result.y0)) {
      ctx.strokeStyle = accent; ctx.lineWidth = 2; ctx.setLineDash([6, 4]);
      const tY = (x: number) => result.y0 + result.val * (x - result.x0);
      ctx.beginPath();
      ctx.moveTo(sx(xMin), sy(tY(xMin)));
      ctx.lineTo(sx(xMax), sy(tY(xMax)));
      ctx.stroke();
      ctx.setLineDash([]);
      ctx.fillStyle = accent;
      ctx.strokeStyle = bg;
      ctx.lineWidth = 2;
      ctx.beginPath();
      ctx.arc(sx(result.x0), sy(result.y0), 5, 0, Math.PI * 2);
      ctx.fill();
      ctx.stroke();
    }
  }, [expr, vName, mode, point, boundA, boundB, result, ctxObj, settings.theme]);

  return (
    <div className="flex flex-col gap-4 h-full min-h-0">
      <div className="flex items-center gap-1 p-1 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] self-start">
        <button
          type="button"
          onClick={() => { feedback('tap'); setMode('deriv'); }}
          className={`h-8 px-4 rounded-lg text-xs font-semibold transition-colors ${mode === 'deriv' ? 'bg-[var(--primary)] text-[var(--on-primary)]' : 'text-[var(--text-secondary)]'}`}
        >
          d/dx Derivative
        </button>
        <button
          type="button"
          onClick={() => { feedback('tap'); setMode('integ'); }}
          className={`h-8 px-4 rounded-lg text-xs font-semibold transition-colors ${mode === 'integ' ? 'bg-[var(--primary)] text-[var(--on-primary)]' : 'text-[var(--text-secondary)]'}`}
        >
          ∫ Definite Integral
        </button>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-[360px_minmax(0,1fr)] gap-4 flex-1 min-h-0 w-full min-w-0">
        <div className="flex flex-col gap-3">
          <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col gap-3">
            <label className="flex flex-col gap-1">
              <span className="text-xs font-semibold text-[var(--text-muted)]">Function f({vName || 'x'})</span>
              <input
                value={expr}
                onChange={(e) => setExpr(e.target.value)}
                placeholder="e.g. x^3 - 2*x"
                spellCheck={false}
                className="h-10 px-3 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] font-mono-num text-sm outline-none focus:border-[var(--primary)]"
              />
            </label>

            <div className="grid grid-cols-3 gap-2">
              <label className="flex flex-col gap-1">
                <span className="text-[11px] font-semibold text-[var(--text-muted)]">Var</span>
                <input value={vName} onChange={(e) => setVName(e.target.value)} className="h-10 px-2 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] text-center font-mono-num text-sm outline-none focus:border-[var(--primary)]" />
              </label>
              {mode === 'deriv' ? (
                <label className="col-span-2 flex flex-col gap-1">
                  <span className="text-[11px] font-semibold text-[var(--text-muted)]">Evaluate at {vName || 'x'}₀</span>
                  <input type="number" step="any" value={point} onChange={(e) => setPoint(e.target.value)} className="h-10 px-2 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] text-center font-mono-num text-sm outline-none focus:border-[var(--primary)]" />
                </label>
              ) : (
                <>
                  <label className="flex flex-col gap-1">
                    <span className="text-[11px] font-semibold text-[var(--text-muted)]">Lower (a)</span>
                    <input type="number" step="any" value={boundA} onChange={(e) => setBoundA(e.target.value)} className="h-10 px-2 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] text-center font-mono-num text-sm outline-none focus:border-[var(--primary)]" />
                  </label>
                  <label className="flex flex-col gap-1">
                    <span className="text-[11px] font-semibold text-[var(--text-muted)]">Upper (b)</span>
                    <input type="number" step="any" value={boundB} onChange={(e) => setBoundB(e.target.value)} className="h-10 px-2 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] text-center font-mono-num text-sm outline-none focus:border-[var(--primary)]" />
                  </label>
                </>
              )}
            </div>
          </div>

          <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col gap-3">
            <div className="text-sm text-[var(--text-secondary)] overflow-x-auto no-scrollbar">
              {mode === 'deriv' ? (
                <MathText latex={`\\left.\\frac{d}{d${vName || 'x'}}\\left(${expr}\\right)\\right|_{${vName || 'x'}=${point}}`} />
              ) : (
                <MathText latex={`\\int_{${boundA}}^{${boundB}} \\left(${expr}\\right)\\,d${vName || 'x'}`} />
              )}
            </div>
            {result.ok ? (
              <>
                <div className="p-3 rounded-xl bg-[var(--display-bg)] border border-[var(--border)]">
                  <div className="text-xs text-[var(--text-muted)]">
                    {mode === 'deriv' ? 'Instantaneous Slope (Tangent)' : 'Definite Integral (Signed Area)'}
                  </div>
                  <div className="font-mono-num text-3xl font-bold text-[var(--success)] mt-1">
                    {fmtNum(result.val, 8)}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() =>
                    onSendToCalc(
                      result.val,
                      mode === 'deriv' ? `d/d${vName}(${expr}) @ ${point}` : `∫[${boundA},${boundB}] (${expr}) d${vName}`
                    )
                  }
                  className="h-10 rounded-xl bg-[var(--primary)] hover:bg-[var(--primary-hover)] text-[var(--on-primary)] text-xs font-bold"
                >
                  Send Result to Calculator
                </button>
              </>
            ) : (
              <div className="p-3 rounded-xl bg-[var(--danger-soft)] text-[var(--danger)] text-xs font-medium">
                {result.error}
              </div>
            )}
          </div>
        </div>

        <div className="rounded-2xl border border-[var(--border-strong)] bg-[var(--graph-bg)] overflow-hidden min-h-[260px] flex flex-col">
          <canvas ref={canvasRef} className="w-full h-full min-h-[260px] block flex-1" />
        </div>
      </div>
    </div>
  );
}
