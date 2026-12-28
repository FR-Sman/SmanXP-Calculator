import { useEffect, useMemo, useRef, useState } from 'react';
import * as math from 'mathjs';
import { fmtNum } from '../../lib/mathEngine';
import { MathText } from '../MathText';

interface MatrixVectorToolProps {
  degreeMode: boolean;
  theme: string;
  onToast: (msg: string) => void;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
}

function matToLatex(m: number[][]): string {
  const rows = m.map((r) => r.map((v) => fmtNum(v, 5)).join(' & ')).join(' \\\\ ');
  return `\\begin{bmatrix} ${rows} \\end{bmatrix}`;
}

export function MatrixVectorTool({ degreeMode, theme, onToast, feedback }: MatrixVectorToolProps) {
  const [tab, setTab] = useState<'matrix' | 'vector'>('matrix');
  const [matSize, setMatSize] = useState<2 | 3>(2);
  const [vecDim, setVecDim] = useState<2 | 3>(2);

  const [matA, setMatA] = useState<string[]>(['2', '1', '1', '3', '0', '0', '0', '0', '1']);
  const [matB, setMatB] = useState<string[]>(['1', '0', '2', '1', '0', '0', '0', '0', '1']);
  const [matOp, setMatOp] = useState<'add' | 'sub' | 'mul' | 'detA' | 'invA' | 'transA'>('mul');

  const [vecA, setVecA] = useState<string[]>(['3', '2', '0']);
  const [vecB, setVecB] = useState<string[]>(['1', '4', '0']);
  const canvasRef = useRef<HTMLCanvasElement>(null);

  const readMatrix = (arr: string[], sz: number): number[][] => {
    const out: number[][] = [];
    for (let r = 0; r < sz; r++) {
      out.push(arr.slice(r * sz, (r + 1) * sz).map((v) => Number(v) || 0));
    }
    return out;
  };

  const matResult = useMemo(() => {
    const A = readMatrix(matA, matSize);
    const B = readMatrix(matB, matSize);
    try {
      if (matOp === 'add') return { ok: true as const, latex: matToLatex(math.add(A, B) as number[][]), label: 'A + B' };
      if (matOp === 'sub') return { ok: true as const, latex: matToLatex(math.subtract(A, B) as number[][]), label: 'A − B' };
      if (matOp === 'mul') return { ok: true as const, latex: matToLatex(math.multiply(A, B) as number[][]), label: 'A × B' };
      if (matOp === 'transA') return { ok: true as const, latex: matToLatex(math.transpose(A) as number[][]), label: 'Aᵀ' };
      if (matOp === 'detA') return { ok: true as const, latex: `\\det(A) = ${fmtNum(math.det(A), 8)}`, label: 'Determinant of A' };
      const d = math.det(A);
      if (Math.abs(d) < 1e-12) return { ok: false as const, error: 'Matrix A is singular (det = 0)' };
      return { ok: true as const, latex: matToLatex(math.inv(A) as number[][]), label: 'A⁻¹ (Inverse)' };
    } catch (e) {
      return { ok: false as const, error: e instanceof Error ? e.message : 'Matrix error' };
    }
  }, [matA, matB, matSize, matOp]);

  const vecResult = useMemo(() => {
    const A = vecA.slice(0, vecDim).map((v) => Number(v) || 0);
    const B = vecB.slice(0, vecDim).map((v) => Number(v) || 0);
    const dot = A.reduce((s, v, i) => s + v * B[i], 0);
    const magA = Math.hypot(...A);
    const magB = Math.hypot(...B);
    const cosAng = magA > 1e-12 && magB > 1e-12 ? Math.max(-1, Math.min(1, dot / (magA * magB))) : NaN;
    const ang = Number.isFinite(cosAng)
      ? degreeMode
        ? (Math.acos(cosAng) * 180) / Math.PI
        : Math.acos(cosAng)
      : NaN;
    const a3 = [A[0] || 0, A[1] || 0, A[2] || 0];
    const b3 = [B[0] || 0, B[1] || 0, B[2] || 0];
    const cross = [
      a3[1] * b3[2] - a3[2] * b3[1],
      a3[2] * b3[0] - a3[0] * b3[2],
      a3[0] * b3[1] - a3[1] * b3[0],
    ];
    const sum = A.map((v, i) => v + B[i]);
    return { A, B, dot, magA, magB, ang, cross, sum };
  }, [vecA, vecB, vecDim, degreeMode]);

  useEffect(() => {
    if (tab !== 'vector') return;
    const canvas = canvasRef.current;
    if (!canvas) return;
    const rect = canvas.getBoundingClientRect();
    const w = Math.max(260, Math.round(rect.width || 380));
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

    ctx.fillStyle = bg;
    ctx.fillRect(0, 0, w, h);

    const ax = vecResult.A[0] || 0, ay = vecResult.A[1] || 0;
    const bx = vecResult.B[0] || 0, by = vecResult.B[1] || 0;
    const maxCoord = Math.max(5, Math.abs(ax), Math.abs(ay), Math.abs(bx), Math.abs(by), Math.abs(ax + bx), Math.abs(ay + by)) * 1.25;
    const scale = Math.min(w, h) / (2 * maxCoord);
    const cx = w / 2, cy = h / 2;
    const sx = (x: number) => cx + x * scale;
    const sy = (y: number) => cy - y * scale;

    ctx.strokeStyle = gridColor; ctx.lineWidth = 1;
    for (let i = 1; i < 8; i++) {
      ctx.beginPath(); ctx.moveTo((w * i) / 8, 0); ctx.lineTo((w * i) / 8, h); ctx.stroke();
      ctx.beginPath(); ctx.moveTo(0, (h * i) / 8); ctx.lineTo(w, (h * i) / 8); ctx.stroke();
    }
    ctx.strokeStyle = axisColor; ctx.lineWidth = 1.4;
    ctx.beginPath(); ctx.moveTo(0, cy); ctx.lineTo(w, cy); ctx.stroke();
    ctx.beginPath(); ctx.moveTo(cx, 0); ctx.lineTo(cx, h); ctx.stroke();

    const drawArrow = (x: number, y: number, color: string, label: string, dashed = false) => {
      const tx = sx(x), ty = sy(y);
      ctx.strokeStyle = color; ctx.fillStyle = color; ctx.lineWidth = 2.5;
      if (dashed) ctx.setLineDash([5, 4]);
      ctx.beginPath(); ctx.moveTo(cx, cy); ctx.lineTo(tx, ty); ctx.stroke();
      ctx.setLineDash([]);
      const angle = Math.atan2(ty - cy, tx - cx);
      ctx.beginPath();
      ctx.moveTo(tx, ty);
      ctx.lineTo(tx - 10 * Math.cos(angle - 0.35), ty - 10 * Math.sin(angle - 0.35));
      ctx.lineTo(tx - 10 * Math.cos(angle + 0.35), ty - 10 * Math.sin(angle + 0.35));
      ctx.closePath();
      ctx.fill();
      ctx.font = '700 12px "JetBrains Mono", monospace';
      ctx.fillText(label, tx + 8, ty - 6);
    };

    drawArrow(ax + bx, ay + by, '#10B981', 'A+B', true);
    drawArrow(ax, ay, '#F97316', 'A');
    drawArrow(bx, by, '#38BDF8', 'B');
  }, [tab, vecResult, theme]);

  return (
    <div className="flex flex-col gap-4 h-full min-h-0">
      <div className="flex items-center gap-1 p-1 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] self-start">
        <button type="button" onClick={() => { feedback('tap'); setTab('matrix'); }} className={`h-8 px-4 rounded-lg text-xs font-semibold ${tab === 'matrix' ? 'bg-[var(--primary)] text-[var(--on-primary)]' : 'text-[var(--text-secondary)]'}`}>
          Matrix Lab
        </button>
        <button type="button" onClick={() => { feedback('tap'); setTab('vector'); }} className={`h-8 px-4 rounded-lg text-xs font-semibold ${tab === 'vector' ? 'bg-[var(--primary)] text-[var(--on-primary)]' : 'text-[var(--text-secondary)]'}`}>
          Vector Lab
        </button>
      </div>

      {tab === 'matrix' ? (
        <div className="grid grid-cols-1 lg:grid-cols-[minmax(0,1.1fr)_minmax(0,0.9fr)] gap-4 w-full min-w-0">
          <div className="flex flex-col gap-3">
            <div className="flex items-center gap-2">
              <span className="text-xs font-semibold text-[var(--text-muted)]">Size:</span>
              {([2, 3] as const).map((sz) => (
                <button key={sz} type="button" onClick={() => { feedback('tap'); setMatSize(sz); }} className={`h-7 px-3 rounded-lg text-xs font-semibold border ${matSize === sz ? 'bg-[var(--primary-soft)] text-[var(--primary)] border-[var(--primary)]/40' : 'bg-[var(--surface-card)] text-[var(--text-secondary)] border-[var(--border)]'}`}>
                  {sz}×{sz}
                </button>
              ))}
            </div>

            <div className="grid sm:grid-cols-2 gap-3">
              {[
                { label: 'Matrix A', data: matA, setter: setMatA },
                { label: 'Matrix B', data: matB, setter: setMatB },
              ].map((m) => (
                <div key={m.label} className="p-3.5 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)]">
                  <div className="text-xs font-bold text-[var(--text-secondary)] mb-2">{m.label}</div>
                  <div className={`grid gap-1.5 ${matSize === 2 ? 'grid-cols-2' : 'grid-cols-3'}`}>
                    {Array.from({ length: matSize * matSize }).map((_, i) => (
                      <input
                        key={i}
                        type="number"
                        step="any"
                        value={m.data[i] ?? '0'}
                        onChange={(e) => {
                          const next = [...m.data];
                          next[i] = e.target.value;
                          m.setter(next);
                        }}
                        className="h-10 rounded-lg bg-[var(--surface)] border border-[var(--border-strong)] text-center font-mono-num text-sm font-bold outline-none focus:border-[var(--primary)]"
                      />
                    ))}
                  </div>
                </div>
              ))}
            </div>

            <div className="flex flex-wrap gap-1.5">
              {[
                { id: 'add', lbl: 'A + B' },
                { id: 'sub', lbl: 'A − B' },
                { id: 'mul', lbl: 'A × B' },
                { id: 'detA', lbl: 'det(A)' },
                { id: 'invA', lbl: 'A⁻¹' },
                { id: 'transA', lbl: 'Aᵀ' },
              ].map((op) => (
                <button
                  key={op.id}
                  type="button"
                  onClick={() => { feedback('tap'); setMatOp(op.id as typeof matOp); }}
                  className={`h-9 px-3.5 rounded-xl text-xs font-bold border transition-colors ${
                    matOp === op.id
                      ? 'bg-[var(--primary)] text-[var(--on-primary)] border-transparent'
                      : 'bg-[var(--surface-card)] text-[var(--text-secondary)] border-[var(--border)] hover:text-[var(--text)]'
                  }`}
                >
                  {op.lbl}
                </button>
              ))}
            </div>
          </div>

          <div className="p-5 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col justify-center items-center gap-3 min-h-[200px]">
            {matResult.ok ? (
              <>
                <div className="text-xs font-semibold text-[var(--text-muted)]">{matResult.label}</div>
                <div className="text-lg text-[var(--text)] overflow-x-auto max-w-full">
                  <MathText latex={matResult.latex} displayMode />
                </div>
                <button
                  type="button"
                  onClick={() => {
                    navigator.clipboard?.writeText(matResult.latex);
                    onToast('Copied LaTeX result');
                  }}
                  className="text-xs font-semibold text-[var(--primary)] hover:underline"
                >
                  Copy Result
                </button>
              </>
            ) : (
              <div className="text-sm font-medium text-[var(--danger)]">{matResult.error}</div>
            )}
          </div>
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)] gap-4 flex-1 min-h-0 w-full min-w-0">
          <div className="flex flex-col gap-3">
            <div className="flex items-center gap-2">
              <span className="text-xs font-semibold text-[var(--text-muted)]">Dimension:</span>
              {([2, 3] as const).map((d) => (
                <button key={d} type="button" onClick={() => { feedback('tap'); setVecDim(d); }} className={`h-7 px-3 rounded-lg text-xs font-semibold border ${vecDim === d ? 'bg-[var(--primary-soft)] text-[var(--primary)] border-[var(--primary)]/40' : 'bg-[var(--surface-card)] text-[var(--text-secondary)] border-[var(--border)]'}`}>
                  {d}D
                </button>
              ))}
            </div>

            <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col gap-3">
              {[
                { label: 'Vector A', data: vecA, setter: setVecA, color: '#F97316' },
                { label: 'Vector B', data: vecB, setter: setVecB, color: '#38BDF8' },
              ].map((v) => (
                <div key={v.label}>
                  <div className="text-xs font-bold mb-1.5" style={{ color: v.color }}>{v.label}</div>
                  <div className={`grid gap-2 ${vecDim === 2 ? 'grid-cols-2' : 'grid-cols-3'}`}>
                    {['i', 'j', 'k'].slice(0, vecDim).map((axis, i) => (
                      <label key={axis} className="flex items-center gap-1.5 px-2.5 h-10 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)]">
                        <span className="text-xs font-bold text-[var(--text-muted)]">{axis}</span>
                        <input
                          type="number"
                          step="any"
                          value={v.data[i]}
                          onChange={(e) => {
                            const next = [...v.data];
                            next[i] = e.target.value;
                            v.setter(next);
                          }}
                          className="w-full bg-transparent text-right font-mono-num text-sm font-bold outline-none"
                        />
                      </label>
                    ))}
                  </div>
                </div>
              ))}
            </div>

            <div className="grid grid-cols-2 gap-2.5 text-xs">
              <div className="p-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border)]">
                <div className="text-[var(--text-muted)]">Dot Product (A · B)</div>
                <div className="font-mono-num text-xl font-bold text-[var(--text)] mt-0.5">{fmtNum(vecResult.dot, 6)}</div>
              </div>
              <div className="p-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border)]">
                <div className="text-[var(--text-muted)]">Angle ∠(A, B)</div>
                <div className="font-mono-num text-xl font-bold text-[var(--accent)] mt-0.5">
                  {Number.isFinite(vecResult.ang) ? `${fmtNum(vecResult.ang, 5)}${degreeMode ? '°' : ' rad'}` : '—'}
                </div>
              </div>
              <div className="p-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border)]">
                <div className="text-[var(--text-muted)]">Magnitudes</div>
                <div className="font-mono-num font-bold text-[var(--text)] mt-0.5">
                  |A| = {fmtNum(vecResult.magA, 5)} · |B| = {fmtNum(vecResult.magB, 5)}
                </div>
              </div>
              <div className="p-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border)]">
                <div className="text-[var(--text-muted)]">Cross (A × B)</div>
                <div className="font-mono-num font-bold text-[var(--success)] mt-0.5 truncate">
                  {fmtNum(vecResult.cross[0], 4)}i + {fmtNum(vecResult.cross[1], 4)}j + {fmtNum(vecResult.cross[2], 4)}k
                </div>
              </div>
            </div>
          </div>

          <div className="rounded-2xl border border-[var(--border-strong)] bg-[var(--graph-bg)] overflow-hidden min-h-[260px] flex flex-col">
            <canvas ref={canvasRef} className="w-full h-full min-h-[260px] block flex-1" />
          </div>
        </div>
      )}
    </div>
  );
}
