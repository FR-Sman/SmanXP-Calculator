import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Eye, EyeOff, Plus, RotateCcw, Trash2, ZoomIn, ZoomOut } from 'lucide-react';
import type { AppSettings } from '../../types/calculator';
import { compileForGraph, fmtNum } from '../../lib/mathEngine';
import { MathText } from '../MathText';

interface GraphSeries {
  id: string;
  expr: string;
  color: string;
  visible: boolean;
}

interface GraphToolProps {
  initialExpr: string;
  values: Record<string, number>;
  answer: number;
  settings: AppSettings;
  onUseActiveFormula: () => string;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
}

const PALETTE = ['#F97316', '#38BDF8', '#10B981', '#A78BFA', '#F43F5E'];

function niceStep(range: number): number {
  const rough = range / 8;
  const pow = Math.pow(10, Math.floor(Math.log10(rough)));
  const frac = rough / pow;
  if (frac < 1.5) return 1 * pow;
  if (frac < 3.5) return 2 * pow;
  if (frac < 7.5) return 5 * pow;
  return 10 * pow;
}

export function GraphTool({
  initialExpr,
  values,
  answer,
  settings,
  onUseActiveFormula,
  feedback,
}: GraphToolProps) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const containerRef = useRef<HTMLDivElement>(null);
  const dragRef = useRef<{ x: number; y: number; cx: number; cy: number } | null>(null);

  const [series, setSeries] = useState<GraphSeries[]>(() => [
    {
      id: 's1',
      expr: initialExpr && /[xX]/.test(initialExpr) ? initialExpr : 'x^2 - 4',
      color: PALETTE[0],
      visible: true,
    },
    { id: 's2', expr: '2*sin(x)', color: PALETTE[1], visible: false },
  ]);

  const [view, setView] = useState({ cx: 0, cy: 0, xSpan: 12, ySpan: 10 });
  const [trace, setTrace] = useState<{ x: number; vals: Array<{ color: string; y: number; expr: string }> } | null>(null);
  const [canvasSize, setCanvasSize] = useState({ w: 600, h: 380 });

  // Sync if user clicked Plot from calculator/library
  useEffect(() => {
    if (!initialExpr) return;
    setSeries((prev) => {
      if (prev[0]?.expr === initialExpr) return prev;
      const next = [...prev];
      next[0] = { ...next[0], expr: initialExpr, visible: true };
      return next;
    });
  }, [initialExpr]);

  const gravity = settings.gravity.mode === 'original' ? 9.80665 : settings.gravity.value;
  const evalCtx = useMemo(
    () => ({ values, answer, degreeMode: settings.degreeMode, gravity }),
    [values, answer, settings.degreeMode, gravity]
  );

  // Compile all series once per change
  const compiledSeries = useMemo(
    () =>
      series.map((s) => ({
        ...s,
        fn: s.visible && s.expr.trim() ? compileForGraph(s.expr, /[X]/.test(s.expr) && !/[x]/.test(s.expr) ? 'X' : 'x', evalCtx) : null,
      })),
    [series, evalCtx]
  );

  // Compute real roots & y-intercept of first visible curve
  const analysis = useMemo(() => {
    const first = compiledSeries.find((s) => s.fn);
    if (!first || !first.fn) return null;
    const xMin = view.cx - view.xSpan / 2;
    const xMax = view.cx + view.xSpan / 2;
    const yInt = first.fn(0);
    const roots: number[] = [];
    const steps = 320;
    let prevX = xMin;
    let prevY = first.fn(xMin);
    for (let i = 1; i <= steps; i++) {
      const x = xMin + ((xMax - xMin) * i) / steps;
      const y = first.fn(x);
      if (Number.isFinite(prevY) && Number.isFinite(y)) {
        if (Math.abs(y) < 1e-6) {
          if (!roots.some((r) => Math.abs(r - x) < view.xSpan * 0.02)) roots.push(x);
        } else if (prevY * y < 0) {
          let lo = prevX, hi = x, flo = prevY;
          for (let k = 0; k < 24; k++) {
            const m = (lo + hi) * 0.5;
            const fm = first.fn(m);
            if (!Number.isFinite(fm)) break;
            if (flo * fm < 0) hi = m;
            else { lo = m; flo = fm; }
          }
          const r = (lo + hi) * 0.5;
          if (!roots.some((existing) => Math.abs(existing - r) < view.xSpan * 0.02)) roots.push(r);
        }
      }
      prevX = x;
      prevY = y;
    }
    return {
      expr: first.expr,
      yInt: Number.isFinite(yInt) ? yInt : null,
      roots: roots.slice(0, 6),
    };
  }, [compiledSeries, view.cx, view.xSpan]);

  // ResizeObserver for crisp HiDPI canvas
  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;
    const ro = new ResizeObserver((entries) => {
      const rect = entries[0]?.contentRect;
      if (rect && rect.width > 50 && rect.height > 50) {
        setCanvasSize({ w: Math.round(rect.width), h: Math.round(rect.height) });
      }
    });
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  // Draw graph
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const dpr = window.devicePixelRatio || 1;
    const { w, h } = canvasSize;
    canvas.width = w * dpr;
    canvas.height = h * dpr;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    const styles = getComputedStyle(document.documentElement);
    const bg = styles.getPropertyValue('--graph-bg').trim() || '#0c0f14';
    const gridColor = styles.getPropertyValue('--graph-grid').trim() || 'rgba(148,163,184,0.12)';
    const axisColor = styles.getPropertyValue('--graph-axis').trim() || 'rgba(226,232,240,0.42)';
    const textColor = styles.getPropertyValue('--graph-text').trim() || '#94a3b8';

    ctx.fillStyle = bg;
    ctx.fillRect(0, 0, w, h);

    const xMin = view.cx - view.xSpan / 2;
    const xMax = view.cx + view.xSpan / 2;
    const yMin = view.cy - view.ySpan / 2;
    const yMax = view.cy + view.ySpan / 2;

    const sx = (x: number) => ((x - xMin) / (xMax - xMin)) * w;
    const sy = (y: number) => h - ((y - yMin) / (yMax - yMin)) * h;

    // Grid lines
    const xStep = niceStep(xMax - xMin);
    const yStep = niceStep(yMax - yMin);
    ctx.strokeStyle = gridColor;
    ctx.lineWidth = 1;
    ctx.font = '11px "JetBrains Mono", monospace';
    ctx.fillStyle = textColor;

    const gxStart = Math.ceil(xMin / xStep) * xStep;
    for (let x = gxStart; x <= xMax; x += xStep) {
      const px = sx(x);
      ctx.beginPath();
      ctx.moveTo(px, 0);
      ctx.lineTo(px, h);
      ctx.stroke();
      if (Math.abs(x) > xStep * 0.01) {
        const ly = yMin <= 0 && yMax >= 0 ? Math.min(h - 6, Math.max(14, sy(0) + 14)) : h - 6;
        ctx.textAlign = 'center';
        ctx.fillText(fmtNum(x, 4), px, ly);
      }
    }

    const gyStart = Math.ceil(yMin / yStep) * yStep;
    for (let y = gyStart; y <= yMax; y += yStep) {
      const py = sy(y);
      ctx.beginPath();
      ctx.moveTo(0, py);
      ctx.lineTo(w, py);
      ctx.stroke();
      if (Math.abs(y) > yStep * 0.01) {
        const lx = xMin <= 0 && xMax >= 0 ? Math.min(w - 28, Math.max(6, sx(0) + 6)) : 6;
        ctx.textAlign = 'left';
        ctx.fillText(fmtNum(y, 4), lx, py - 4);
      }
    }

    // Principal axes
    ctx.strokeStyle = axisColor;
    ctx.lineWidth = 1.5;
    if (yMin <= 0 && yMax >= 0) {
      const y0 = sy(0);
      ctx.beginPath(); ctx.moveTo(0, y0); ctx.lineTo(w, y0); ctx.stroke();
    }
    if (xMin <= 0 && xMax >= 0) {
      const x0 = sx(0);
      ctx.beginPath(); ctx.moveTo(x0, 0); ctx.lineTo(x0, h); ctx.stroke();
    }

    // Plot curves
    const samples = Math.min(700, Math.max(320, w * 1.5));
    compiledSeries.forEach((s) => {
      if (!s.fn) return;
      ctx.strokeStyle = s.color;
      ctx.lineWidth = 2.5;
      ctx.lineJoin = 'round';
      ctx.beginPath();
      let started = false;
      let prevPy = 0;
      for (let i = 0; i <= samples; i++) {
        const x = xMin + ((xMax - xMin) * i) / samples;
        const y = s.fn(x);
        if (!Number.isFinite(y) || Math.abs(y - view.cy) > view.ySpan * 8) {
          started = false;
          continue;
        }
        const px = sx(x);
        const py = sy(y);
        if (!started || Math.abs(py - prevPy) > h * 0.85) {
          ctx.moveTo(px, py);
          started = true;
        } else {
          ctx.lineTo(px, py);
        }
        prevPy = py;
      }
      ctx.stroke();
    });

    // Root markers on primary visible curve
    if (analysis?.roots.length && yMin <= 0 && yMax >= 0) {
      const y0 = sy(0);
      analysis.roots.forEach((r) => {
        const px = sx(r);
        ctx.fillStyle = bg;
        ctx.strokeStyle = '#10B981';
        ctx.lineWidth = 2.5;
        ctx.beginPath();
        ctx.arc(px, y0, 4.5, 0, Math.PI * 2);
        ctx.fill();
        ctx.stroke();
      });
    }

    // Crosshair tracer
    if (trace) {
      const px = sx(trace.x);
      ctx.strokeStyle = 'rgba(148,163,184,0.45)';
      ctx.setLineDash([4, 4]);
      ctx.lineWidth = 1;
      ctx.beginPath();
      ctx.moveTo(px, 0);
      ctx.lineTo(px, h);
      ctx.stroke();
      ctx.setLineDash([]);

      trace.vals.forEach((v) => {
        if (!Number.isFinite(v.y)) return;
        const py = sy(v.y);
        if (py < -20 || py > h + 20) return;
        ctx.fillStyle = v.color;
        ctx.strokeStyle = bg;
        ctx.lineWidth = 2;
        ctx.beginPath();
        ctx.arc(px, py, 5, 0, Math.PI * 2);
        ctx.fill();
        ctx.stroke();
      });
    }
  }, [canvasSize, view, compiledSeries, analysis, trace, settings.theme]);

  const handlePointerDown = (e: React.PointerEvent<HTMLCanvasElement>) => {
    (e.target as HTMLElement).setPointerCapture(e.pointerId);
    dragRef.current = { x: e.clientX, y: e.clientY, cx: view.cx, cy: view.cy };
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const rect = canvasRef.current?.getBoundingClientRect();
    if (!rect) return;
    const drag = dragRef.current;
    if (drag) {
      const dx = ((e.clientX - drag.x) / rect.width) * view.xSpan;
      const dy = ((e.clientY - drag.y) / rect.height) * view.ySpan;
      const nextCx = drag.cx - dx;
      const nextCy = drag.cy + dy;
      setView((v) => ({ ...v, cx: nextCx, cy: nextCy }));
      return;
    }
    const relX = (e.clientX - rect.left) / rect.width;
    const mathX = view.cx - view.xSpan / 2 + relX * view.xSpan;
    const vals = compiledSeries
      .filter((s) => s.fn)
      .map((s) => ({ color: s.color, expr: s.expr, y: s.fn!(mathX) }));
    setTrace({ x: mathX, vals });
  };

  const handlePointerUp = () => {
    dragRef.current = null;
  };

  const handleWheel = (e: React.WheelEvent<HTMLCanvasElement>) => {
    e.preventDefault();
    const factor = e.deltaY > 0 ? 1.18 : 0.85;
    setView((v) => ({
      ...v,
      xSpan: Math.min(2000, Math.max(0.2, v.xSpan * factor)),
      ySpan: Math.min(2000, Math.max(0.2, v.ySpan * factor)),
    }));
  };

  const zoom = (factor: number) => {
    feedback('tap');
    setView((v) => ({
      ...v,
      xSpan: Math.min(2000, Math.max(0.2, v.xSpan * factor)),
      ySpan: Math.min(2000, Math.max(0.2, v.ySpan * factor)),
    }));
  };

  const addSeries = () => {
    feedback('tap');
    const color = PALETTE[series.length % PALETTE.length];
    setSeries((prev) => [...prev, { id: `s_${Date.now()}`, expr: '', color, visible: true }]);
  };

  return (
    <div className="grid grid-cols-1 lg:grid-cols-[320px_minmax(0,1fr)] gap-4 h-full min-h-0 w-full min-w-0">
      {/* Left Controls Column */}
      <div className="flex flex-col gap-3 lg:overflow-y-auto thin-scroll">
        <div className="p-3.5 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col gap-2.5">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-bold text-[var(--text)]">Functions</h3>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => {
                  const active = onUseActiveFormula();
                  if (!active) return;
                  setSeries((prev) => {
                    const next = [...prev];
                    next[0] = { ...next[0], expr: active, visible: true };
                    return next;
                  });
                }}
                className="text-[11px] font-semibold text-[var(--primary)] hover:underline"
              >
                Use Calc
              </button>
              <button
                type="button"
                onClick={addSeries}
                className="h-7 px-2 rounded-lg bg-[var(--surface-elevated)] hover:bg-[var(--surface-pressed)] text-xs font-semibold inline-flex items-center gap-1"
              >
                <Plus className="w-3.5 h-3.5" />
                Add
              </button>
            </div>
          </div>

          <div className="flex flex-col gap-2">
            {series.map((s, idx) => (
              <div key={s.id} className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => {
                    feedback('tap');
                    setSeries((prev) => prev.map((x) => (x.id === s.id ? { ...x, visible: !x.visible } : x)));
                  }}
                  title={s.visible ? 'Hide curve' : 'Show curve'}
                  className="w-8 h-9 rounded-lg flex items-center justify-center shrink-0 border border-[var(--border)] bg-[var(--surface)]"
                  style={{ color: s.visible ? s.color : 'var(--text-muted)' }}
                >
                  {s.visible ? <Eye className="w-4 h-4" /> : <EyeOff className="w-4 h-4" />}
                </button>
                <div className="flex-1 min-w-0 flex items-center gap-1.5 px-2.5 h-9 rounded-lg bg-[var(--surface)] border border-[var(--border-strong)] focus-within:border-[var(--primary)]">
                  <span className="font-mono-num text-xs font-bold shrink-0" style={{ color: s.color }}>
                    f{idx + 1}=
                  </span>
                  <input
                    value={s.expr}
                    onChange={(e) =>
                      setSeries((prev) => prev.map((x) => (x.id === s.id ? { ...x, expr: e.target.value, visible: true } : x)))
                    }
                    placeholder="e.g. x^2 - 4"
                    spellCheck={false}
                    className="flex-1 min-w-0 bg-transparent font-mono-num text-sm text-[var(--text)] outline-none"
                  />
                </div>
                {series.length > 1 && (
                  <button
                    type="button"
                    onClick={() => setSeries((prev) => prev.filter((x) => x.id !== s.id))}
                    className="p-1.5 rounded-lg text-[var(--text-muted)] hover:text-[var(--danger)]"
                    aria-label="Remove function"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                )}
              </div>
            ))}
          </div>

          {/* Quick Range Presets */}
          <div className="pt-2 border-t border-[var(--border)] flex flex-wrap gap-1.5">
            {[
              { label: '−6..6', v: { cx: 0, cy: 0, xSpan: 12, ySpan: 10 } },
              { label: '−20..20', v: { cx: 0, cy: 0, xSpan: 40, ySpan: 32 } },
              { label: 'Trig', v: { cx: 0, cy: 0, xSpan: settings.degreeMode ? 720 : Math.PI * 4, ySpan: 4 } },
              { label: '0..50', v: { cx: 25, cy: 10, xSpan: 50, ySpan: 30 } },
            ].map((p) => (
              <button
                key={p.label}
                type="button"
                onClick={() => { feedback('tap'); setView(p.v); }}
                className="h-7 px-2.5 rounded-lg bg-[var(--surface)] border border-[var(--border)] text-[11px] font-semibold text-[var(--text-secondary)] hover:text-[var(--text)]"
              >
                {p.label}
              </button>
            ))}
          </div>
        </div>

        {/* Key Points Summary */}
        {analysis && (
          <div className="p-3.5 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col gap-2">
            <div className="text-xs font-bold text-[var(--text-secondary)]">
              Curve Analysis · <MathText expr={analysis.expr} />
            </div>
            <div className="grid grid-cols-2 gap-2 text-xs">
              <div className="p-2.5 rounded-xl bg-[var(--surface)] border border-[var(--border)]">
                <div className="text-[var(--text-muted)]">y-intercept</div>
                <div className="font-mono-num font-bold text-[var(--text)] mt-0.5">
                  {analysis.yInt !== null ? `(0, ${fmtNum(analysis.yInt, 5)})` : 'None'}
                </div>
              </div>
              <div className="p-2.5 rounded-xl bg-[var(--surface)] border border-[var(--border)]">
                <div className="text-[var(--text-muted)]">Roots in view</div>
                <div className="font-mono-num font-bold text-[var(--success)] mt-0.5 truncate">
                  {analysis.roots.length ? analysis.roots.map((r) => fmtNum(r, 4)).join(', ') : 'None'}
                </div>
              </div>
            </div>
          </div>
        )}
      </div>

      {/* Right Interactive Graph Stage */}
      <div className="flex flex-col min-h-[300px] lg:min-h-0 rounded-2xl border border-[var(--border-strong)] overflow-hidden bg-[var(--graph-bg)] relative">
        <div ref={containerRef} className="flex-1 w-full min-h-[300px] relative">
          <canvas
            ref={canvasRef}
            onPointerDown={handlePointerDown}
            onPointerMove={handlePointerMove}
            onPointerUp={handlePointerUp}
            onPointerLeave={() => { dragRef.current = null; setTrace(null); }}
            onWheel={handleWheel}
            className="w-full h-full block cursor-crosshair touch-none"
          />

          {/* Floating Zoom Controls */}
          <div className="absolute top-3 right-3 flex items-center gap-1 bg-[var(--surface)]/90 backdrop-blur-sm border border-[var(--border-strong)] rounded-xl p-1">
            <button type="button" onClick={() => zoom(0.75)} className="w-8 h-8 rounded-lg hover:bg-[var(--surface-elevated)] flex items-center justify-center" aria-label="Zoom in">
              <ZoomIn className="w-4 h-4" />
            </button>
            <button type="button" onClick={() => zoom(1.33)} className="w-8 h-8 rounded-lg hover:bg-[var(--surface-elevated)] flex items-center justify-center" aria-label="Zoom out">
              <ZoomOut className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => { feedback('tap'); setView({ cx: 0, cy: 0, xSpan: 12, ySpan: 10 }); }}
              className="w-8 h-8 rounded-lg hover:bg-[var(--surface-elevated)] flex items-center justify-center"
              aria-label="Reset view"
            >
              <RotateCcw className="w-4 h-4" />
            </button>
          </div>

          {/* Live Coordinate Readout HUD */}
          <div className="absolute bottom-3 left-3 right-3 flex items-center justify-between gap-2 pointer-events-none">
            <div className="px-2.5 py-1.5 rounded-lg bg-[var(--surface)]/90 backdrop-blur-sm border border-[var(--border)] text-[11px] font-mono-num text-[var(--text-secondary)]">
              {trace ? (
                <span className="flex items-center flex-wrap gap-2">
                  <span className="font-bold text-[var(--text)]">x = {fmtNum(trace.x, 4)}</span>
                  {trace.vals.map((v, i) => (
                    <span key={i} style={{ color: v.color }}>
                      y = {Number.isFinite(v.y) ? fmtNum(v.y, 4) : '—'}
                    </span>
                  ))}
                </span>
              ) : (
                <span>Drag to pan · Scroll to zoom · Hover to trace</span>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
