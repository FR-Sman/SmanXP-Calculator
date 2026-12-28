import { useEffect, useMemo, useRef, useState } from 'react';
import { findCubicRoots, fmtNum } from '../../lib/mathEngine';
import { MathText } from '../MathText';

interface EquationToolProps {
  theme: string;
  onSendToCalc: (resultText: string, label: string) => void;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
}

type EqnMode = 'quad' | 'cubic' | 'sim2' | 'sim3';

export function EquationTool({ theme, onSendToCalc, feedback }: EquationToolProps) {
  const [mode, setMode] = useState<EqnMode>('quad');
  const [q, setQ] = useState({ a: '1', b: '-5', c: '6' });
  const [cub, setCub] = useState({ a: '1', b: '-6', c: '11', d: '-6' });
  const [s2, setS2] = useState({ a1: '2', b1: '1', c1: '5', a2: '1', b2: '-1', c2: '1' });
  const [s3, setS3] = useState({
    a1: '1', b1: '1', c1: '1', d1: '6',
    a2: '0', b2: '2', c2: '5', d2: '-4',
    a3: '2', b3: '5', c3: '-1', d3: '27',
  });

  const canvasRef = useRef<HTMLCanvasElement>(null);

  // Quadratic live calculation
  const quadRes = useMemo(() => {
    const a = Number(q.a), b = Number(q.b), c = Number(q.c);
    if (!Number.isFinite(a) || !Number.isFinite(b) || !Number.isFinite(c) || a === 0) {
      return { valid: false as const, msg: 'Coefficient a must be non-zero' };
    }
    const disc = b * b - 4 * a * c;
    const vx = -b / (2 * a);
    const vy = a * vx * vx + b * vx + c;
    if (disc > 1e-12) {
      const sd = Math.sqrt(disc);
      return {
        valid: true as const,
        kind: 'two_real' as const,
        a, b, c, disc, vx, vy,
        x1: (-b + sd) / (2 * a),
        x2: (-b - sd) / (2 * a),
      };
    }
    if (Math.abs(disc) <= 1e-12) {
      return { valid: true as const, kind: 'double' as const, a, b, c, disc: 0, vx, vy, x1: vx, x2: vx };
    }
    return {
      valid: true as const,
      kind: 'complex' as const,
      a, b, c, disc, vx, vy,
      re: -b / (2 * a),
      im: Math.sqrt(-disc) / Math.abs(2 * a),
    };
  }, [q]);

  // Cubic live calculation
  const cubicRes = useMemo(() => {
    const a = Number(cub.a), b = Number(cub.b), c = Number(cub.c), d = Number(cub.d);
    if (!Number.isFinite(a) || a === 0) return { valid: false as const };
    const roots = findCubicRoots(a, b, c, d);
    return { valid: true as const, a, b, c, d, roots };
  }, [cub]);

  // 2x2 Linear system live calculation
  const sim2Res = useMemo(() => {
    const a1 = Number(s2.a1), b1 = Number(s2.b1), c1 = Number(s2.c1);
    const a2 = Number(s2.a2), b2 = Number(s2.b2), c2 = Number(s2.c2);
    const det = a1 * b2 - a2 * b1;
    if (!Number.isFinite(det) || Math.abs(det) < 1e-12) {
      return { unique: false as const, det: 0, a1, b1, c1, a2, b2, c2 };
    }
    const x = (c1 * b2 - c2 * b1) / det;
    const y = (a1 * c2 - a2 * c1) / det;
    return { unique: true as const, det, x, y, a1, b1, c1, a2, b2, c2 };
  }, [s2]);

  // 3x3 Linear system live calculation (Cramer's rule)
  const sim3Res = useMemo(() => {
    const n = (v: string) => Number(v) || 0;
    const det3 = (
      m11: number, m12: number, m13: number,
      m21: number, m22: number, m23: number,
      m31: number, m32: number, m33: number
    ) =>
      m11 * (m22 * m33 - m23 * m32) -
      m12 * (m21 * m33 - m23 * m31) +
      m13 * (m21 * m32 - m22 * m31);

    const a1 = n(s3.a1), b1 = n(s3.b1), c1 = n(s3.c1), d1 = n(s3.d1);
    const a2 = n(s3.a2), b2 = n(s3.b2), c2 = n(s3.c2), d2 = n(s3.d2);
    const a3 = n(s3.a3), b3 = n(s3.b3), c3 = n(s3.c3), d3 = n(s3.d3);
    const D = det3(a1, b1, c1, a2, b2, c2, a3, b3, c3);
    if (Math.abs(D) < 1e-12) return { unique: false as const, D: 0 };
    const Dx = det3(d1, b1, c1, d2, b2, c2, d3, b3, c3);
    const Dy = det3(a1, d1, c1, a2, d2, c2, a3, d3, c3);
    const Dz = det3(a1, b1, d1, a2, b2, d2, a3, b3, d3);
    return { unique: true as const, D, x: Dx / D, y: Dy / D, z: Dz / D };
  }, [s3]);

  // Draw mini visualization for Quadratic, Cubic, and 2x2 systems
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
    const success = styles.getPropertyValue('--success').trim() || '#10b981';

    ctx.fillStyle = bg;
    ctx.fillRect(0, 0, w, h);

    let xMin = -6, xMax = 6, yMin = -6, yMax = 6;
    if (mode === 'quad' && quadRes.valid) {
      const span = quadRes.kind === 'two_real'
        ? Math.max(4, Math.abs(quadRes.x1 - quadRes.x2) * 1.4)
        : 6;
      xMin = quadRes.vx - span;
      xMax = quadRes.vx + span;
      const yA = quadRes.a * xMin * xMin + quadRes.b * xMin + quadRes.c;
      const lo = Math.min(quadRes.vy, yA, 0) - 2;
      const hi = Math.max(quadRes.vy, yA, 0) + 2;
      yMin = lo;
      yMax = hi;
    } else if (mode === 'cubic' && cubicRes.valid && cubicRes.roots.length) {
      const lo = Math.min(...cubicRes.roots, -2) - 2;
      const hi = Math.max(...cubicRes.roots, 2) + 2;
      xMin = lo; xMax = hi;
      yMin = -8; yMax = 8;
    } else if (mode === 'sim2' && sim2Res.unique) {
      xMin = sim2Res.x - 6; xMax = sim2Res.x + 6;
      yMin = sim2Res.y - 6; yMax = sim2Res.y + 6;
    }

    const sx = (x: number) => ((x - xMin) / (xMax - xMin)) * w;
    const sy = (y: number) => h - ((y - yMin) / (yMax - yMin)) * h;

    // Grid
    ctx.strokeStyle = gridColor;
    ctx.lineWidth = 1;
    for (let i = 1; i < 8; i++) {
      ctx.beginPath(); ctx.moveTo((w * i) / 8, 0); ctx.lineTo((w * i) / 8, h); ctx.stroke();
      ctx.beginPath(); ctx.moveTo(0, (h * i) / 8); ctx.lineTo(w, (h * i) / 8); ctx.stroke();
    }
    ctx.strokeStyle = axisColor;
    ctx.lineWidth = 1.4;
    if (yMin <= 0 && yMax >= 0) { ctx.beginPath(); ctx.moveTo(0, sy(0)); ctx.lineTo(w, sy(0)); ctx.stroke(); }
    if (xMin <= 0 && xMax >= 0) { ctx.beginPath(); ctx.moveTo(sx(0), 0); ctx.lineTo(sx(0), h); ctx.stroke(); }

    const drawCurve = (fn: (x: number) => number, color: string) => {
      ctx.strokeStyle = color;
      ctx.lineWidth = 2.5;
      ctx.beginPath();
      let started = false;
      for (let i = 0; i <= 260; i++) {
        const x = xMin + ((xMax - xMin) * i) / 260;
        const y = fn(x);
        if (!Number.isFinite(y)) { started = false; continue; }
        const px = sx(x), py = sy(y);
        if (!started) { ctx.moveTo(px, py); started = true; } else ctx.lineTo(px, py);
      }
      ctx.stroke();
    };

    const drawDot = (x: number, y: number, color: string, label?: string) => {
      const px = sx(x), py = sy(y);
      ctx.fillStyle = color;
      ctx.strokeStyle = bg;
      ctx.lineWidth = 2;
      ctx.beginPath(); ctx.arc(px, py, 5, 0, Math.PI * 2); ctx.fill(); ctx.stroke();
      if (label) {
        ctx.font = '600 11px "JetBrains Mono", monospace';
        ctx.fillStyle = color;
        ctx.fillText(label, px + 8, Math.max(14, py - 6));
      }
    };

    if (mode === 'quad' && quadRes.valid) {
      drawCurve((x) => quadRes.a * x * x + quadRes.b * x + quadRes.c, primary);
      drawDot(quadRes.vx, quadRes.vy, accent, `V(${fmtNum(quadRes.vx, 3)}, ${fmtNum(quadRes.vy, 3)})`);
      if (quadRes.kind === 'two_real') {
        drawDot(quadRes.x1, 0, success, `x₁`);
        drawDot(quadRes.x2, 0, success, `x₂`);
      } else if (quadRes.kind === 'double') {
        drawDot(quadRes.x1, 0, success, `x`);
      }
    } else if (mode === 'cubic' && cubicRes.valid) {
      drawCurve((x) => ((cubicRes.a * x + cubicRes.b) * x + cubicRes.c) * x + cubicRes.d, primary);
      cubicRes.roots.forEach((r, idx) => drawDot(r, 0, success, `r${idx + 1}`));
    } else if (mode === 'sim2') {
      const { a1, b1, c1, a2, b2, c2 } = sim2Res;
      if (Math.abs(b1) > 1e-9) drawCurve((x) => (c1 - a1 * x) / b1, primary);
      if (Math.abs(b2) > 1e-9) drawCurve((x) => (c2 - a2 * x) / b2, accent);
      if (sim2Res.unique) {
        drawDot(sim2Res.x, sim2Res.y, success, `(${fmtNum(sim2Res.x, 3)}, ${fmtNum(sim2Res.y, 3)})`);
      }
    }
  }, [mode, quadRes, cubicRes, sim2Res, theme]);

  return (
    <div className="flex flex-col gap-4 h-full min-h-0">
      {/* Segmented Mode Picker */}
      <div className="flex items-center gap-1 p-1 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] self-start overflow-x-auto max-w-full">
        {[
          { id: 'quad', label: 'Quadratic' },
          { id: 'cubic', label: 'Cubic' },
          { id: 'sim2', label: '2×2 System' },
          { id: 'sim3', label: '3×3 System' },
        ].map((t) => (
          <button
            key={t.id}
            type="button"
            onClick={() => { feedback('tap'); setMode(t.id as EqnMode); }}
            className={`h-8 px-3.5 rounded-lg text-xs font-semibold whitespace-nowrap transition-colors ${
              mode === t.id
                ? 'bg-[var(--primary)] text-[var(--on-primary)]'
                : 'text-[var(--text-secondary)] hover:text-[var(--text)]'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {/* Main Split Layout */}
      <div className={`grid grid-cols-1 gap-4 flex-1 min-h-0 w-full min-w-0 ${mode === 'sim3' ? 'max-w-3xl' : 'lg:grid-cols-[minmax(0,1fr)_minmax(0,1.05fr)]'}`}>
        {/* Left: Coefficients + Live Solution + KaTeX Steps */}
        <div className="flex flex-col gap-3">
          {mode === 'quad' && (
            <>
              <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)]">
                <div className="mb-3 text-center text-[var(--text)]">
                  <MathText latex="ax^2 + bx + c = 0" displayMode />
                </div>
                <div className="grid grid-cols-3 gap-2.5">
                  {(['a', 'b', 'c'] as const).map((k) => (
                    <label key={k} className="flex flex-col gap-1">
                      <span className="text-xs font-bold text-[var(--text-muted)] text-center">{k}</span>
                      <input
                        type="number"
                        step="any"
                        value={q[k]}
                        onChange={(e) => setQ((prev) => ({ ...prev, [k]: e.target.value }))}
                        className="h-11 px-2 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] text-center font-mono-num text-base font-bold text-[var(--text)] outline-none focus:border-[var(--primary)]"
                      />
                    </label>
                  ))}
                </div>
              </div>

              {quadRes.valid ? (
                <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col gap-3">
                  <div className="grid grid-cols-2 gap-2.5">
                    {quadRes.kind === 'complex' ? (
                      <div className="col-span-2 p-3 rounded-xl bg-[var(--display-bg)] border border-[var(--border)]">
                        <div className="text-xs text-[var(--text-muted)]">Complex Conjugate Roots</div>
                        <div className="font-mono-num text-xl font-bold text-[var(--primary)] mt-1">
                          {fmtNum(quadRes.re, 6)} ± {fmtNum(quadRes.im, 6)}i
                        </div>
                      </div>
                    ) : (
                      <>
                        <div className="p-3 rounded-xl bg-[var(--display-bg)] border border-[var(--border)]">
                          <div className="text-xs text-[var(--text-muted)]">Root x₁</div>
                          <div className="font-mono-num text-2xl font-bold text-[var(--success)] mt-0.5">{fmtNum(quadRes.x1, 7)}</div>
                        </div>
                        <div className="p-3 rounded-xl bg-[var(--display-bg)] border border-[var(--border)]">
                          <div className="text-xs text-[var(--text-muted)]">Root x₂</div>
                          <div className="font-mono-num text-2xl font-bold text-[var(--success)] mt-0.5">{fmtNum(quadRes.x2, 7)}</div>
                        </div>
                      </>
                    )}
                  </div>

                  <div className="grid grid-cols-2 gap-2 text-xs">
                    <div className="p-2.5 rounded-xl bg-[var(--surface)] border border-[var(--border)]">
                      <span className="text-[var(--text-muted)]">Discriminant (Δ)</span>
                      <div className="font-mono-num font-bold text-[var(--text)] mt-0.5">{fmtNum(quadRes.disc, 6)}</div>
                    </div>
                    <div className="p-2.5 rounded-xl bg-[var(--surface)] border border-[var(--border)]">
                      <span className="text-[var(--text-muted)]">Vertex (h, k)</span>
                      <div className="font-mono-num font-bold text-[var(--accent)] mt-0.5">
                        ({fmtNum(quadRes.vx, 4)}, {fmtNum(quadRes.vy, 4)})
                      </div>
                    </div>
                  </div>

                  {/* Step-by-step KaTeX breakdown */}
                  <div className="p-3 rounded-xl bg-[var(--surface)] border border-[var(--border)] text-xs text-[var(--text-secondary)] flex flex-col gap-1.5 overflow-x-auto no-scrollbar">
                    <div className="font-semibold text-[var(--text)]">Step-by-step Formula</div>
                    <MathText latex={`x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}`} />
                    <MathText latex={`\\Delta = (${quadRes.b})^2 - 4(${quadRes.a})(${quadRes.c}) = ${fmtNum(quadRes.disc, 6)}`} />
                    <MathText latex={`x = \\frac{${fmtNum(-quadRes.b, 6)} \\pm \\sqrt{${fmtNum(quadRes.disc, 6)}}}{${fmtNum(2 * quadRes.a, 6)}}`} />
                  </div>

                  <button
                    type="button"
                    onClick={() => {
                      const resText =
                        quadRes.kind === 'complex'
                          ? `${fmtNum(quadRes.re, 6)} ± ${fmtNum(quadRes.im, 6)}i`
                          : `x₁=${fmtNum(quadRes.x1, 7)}, x₂=${fmtNum(quadRes.x2, 7)}`;
                      onSendToCalc(resText, `${quadRes.a}x² + ${quadRes.b}x + ${quadRes.c} = 0`);
                    }}
                    className="h-10 rounded-xl bg-[var(--primary)] hover:bg-[var(--primary-hover)] text-[var(--on-primary)] text-xs font-bold transition-colors"
                  >
                    Save to History &amp; Calculator
                  </button>
                </div>
              ) : (
                <div className="p-4 rounded-2xl bg-[var(--danger-soft)] text-[var(--danger)] text-sm font-medium">
                  {quadRes.msg}
                </div>
              )}
            </>
          )}

          {mode === 'cubic' && (
            <>
              <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)]">
                <div className="mb-3 text-center text-[var(--text)]">
                  <MathText latex="ax^3 + bx^2 + cx + d = 0" displayMode />
                </div>
                <div className="grid grid-cols-4 gap-2">
                  {(['a', 'b', 'c', 'd'] as const).map((k) => (
                    <label key={k} className="flex flex-col gap-1">
                      <span className="text-xs font-bold text-[var(--text-muted)] text-center">{k}</span>
                      <input
                        type="number"
                        step="any"
                        value={cub[k]}
                        onChange={(e) => setCub((p) => ({ ...p, [k]: e.target.value }))}
                        className="h-11 px-2 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] text-center font-mono-num text-sm font-bold text-[var(--text)] outline-none focus:border-[var(--primary)]"
                      />
                    </label>
                  ))}
                </div>
              </div>
              {cubicRes.valid && (
                <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col gap-2">
                  <div className="text-xs font-semibold text-[var(--text-muted)]">Real Roots Found</div>
                  <div className="flex flex-wrap gap-2">
                    {cubicRes.roots.length ? (
                      cubicRes.roots.map((r, i) => (
                        <div key={i} className="px-4 py-2.5 rounded-xl bg-[var(--display-bg)] border border-[var(--border)]">
                          <span className="text-xs text-[var(--text-muted)] mr-1.5">x{i + 1} =</span>
                          <span className="font-mono-num text-xl font-bold text-[var(--success)]">{fmtNum(r, 7)}</span>
                        </div>
                      ))
                    ) : (
                      <span className="text-sm text-[var(--text-muted)]">No real roots within [-100, 100]</span>
                    )}
                  </div>
                </div>
              )}
            </>
          )}

          {mode === 'sim2' && (
            <>
              <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col gap-2.5">
                <div className="text-center text-sm text-[var(--text)]">
                  <MathText latex="a_1x + b_1y = c_1 \quad,\quad a_2x + b_2y = c_2" />
                </div>
                <div className="grid grid-cols-3 gap-2">
                  {(['a1', 'b1', 'c1'] as const).map((k) => (
                    <label key={k} className="flex flex-col gap-1">
                      <span className="text-[11px] font-bold text-[var(--text-muted)] text-center">{k}</span>
                      <input type="number" step="any" value={s2[k]} onChange={(e) => setS2((p) => ({ ...p, [k]: e.target.value }))} className="h-10 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] text-center font-mono-num font-bold outline-none focus:border-[var(--primary)]" />
                    </label>
                  ))}
                  {(['a2', 'b2', 'c2'] as const).map((k) => (
                    <label key={k} className="flex flex-col gap-1">
                      <span className="text-[11px] font-bold text-[var(--text-muted)] text-center">{k}</span>
                      <input type="number" step="any" value={s2[k]} onChange={(e) => setS2((p) => ({ ...p, [k]: e.target.value }))} className="h-10 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] text-center font-mono-num font-bold outline-none focus:border-[var(--primary)]" />
                    </label>
                  ))}
                </div>
              </div>
              <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)]">
                {sim2Res.unique ? (
                  <div className="grid grid-cols-2 gap-2.5">
                    <div className="p-3 rounded-xl bg-[var(--display-bg)] border border-[var(--border)]">
                      <div className="text-xs text-[var(--text-muted)]">x</div>
                      <div className="font-mono-num text-2xl font-bold text-[var(--success)]">{fmtNum(sim2Res.x, 7)}</div>
                    </div>
                    <div className="p-3 rounded-xl bg-[var(--display-bg)] border border-[var(--border)]">
                      <div className="text-xs text-[var(--text-muted)]">y</div>
                      <div className="font-mono-num text-2xl font-bold text-[var(--success)]">{fmtNum(sim2Res.y, 7)}</div>
                    </div>
                  </div>
                ) : (
                  <div className="text-sm font-medium text-[var(--warning)]">Parallel or identical lines (determinant = 0)</div>
                )}
              </div>
            </>
          )}

          {mode === 'sim3' && (
            <>
              <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col gap-2">
                <div className="text-sm font-semibold text-[var(--text-secondary)]">
                  aᵢx + bᵢy + cᵢz = dᵢ
                </div>
                {([1, 2, 3] as const).map((row) => (
                  <div key={row} className="grid grid-cols-4 gap-2">
                    {(['a', 'b', 'c', 'd'] as const).map((col) => {
                      const key = `${col}${row}` as keyof typeof s3;
                      return (
                        <input
                          key={key}
                          type="number"
                          step="any"
                          value={s3[key]}
                          onChange={(e) => setS3((p) => ({ ...p, [key]: e.target.value }))}
                          placeholder={key}
                          className="h-10 px-2 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] text-center font-mono-num font-bold text-sm outline-none focus:border-[var(--primary)]"
                        />
                      );
                    })}
                  </div>
                ))}
              </div>
              <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)]">
                {sim3Res.unique ? (
                  <div className="grid grid-cols-3 gap-2.5">
                    {[
                      { k: 'x', v: sim3Res.x },
                      { k: 'y', v: sim3Res.y },
                      { k: 'z', v: sim3Res.z },
                    ].map((it) => (
                      <div key={it.k} className="p-3 rounded-xl bg-[var(--display-bg)] border border-[var(--border)]">
                        <div className="text-xs text-[var(--text-muted)]">{it.k}</div>
                        <div className="font-mono-num text-2xl font-bold text-[var(--success)]">{fmtNum(it.v, 7)}</div>
                      </div>
                    ))}
                  </div>
                ) : (
                  <div className="text-sm font-medium text-[var(--warning)]">Singular system (determinant = 0)</div>
                )}
              </div>
            </>
          )}
        </div>

        {/* Right: Live Curve Visualization */}
        {mode !== 'sim3' && (
          <div className="rounded-2xl border border-[var(--border-strong)] bg-[var(--graph-bg)] overflow-hidden min-h-[260px] flex flex-col">
            <canvas ref={canvasRef} className="w-full h-full min-h-[260px] block flex-1" />
          </div>
        )}
      </div>
    </div>
  );
}
