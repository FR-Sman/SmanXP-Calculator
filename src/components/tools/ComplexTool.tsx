import { useEffect, useMemo, useRef, useState } from 'react';
import { fmtNum, formatComplex, formatPolar } from '../../lib/mathEngine';

interface ComplexToolProps {
  degreeMode: boolean;
  theme: string;
  onSendToCalc: (text: string, label: string) => void;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
}

type COp = 'add' | 'sub' | 'mul' | 'div' | 'conj1' | 'sqrt1';

export function ComplexTool({ degreeMode, theme, onSendToCalc, feedback }: ComplexToolProps) {
  const [z1, setZ1] = useState({ re: '3', im: '4' });
  const [z2, setZ2] = useState({ re: '1', im: '-2' });
  const [op, setOp] = useState<COp>('add');
  const canvasRef = useRef<HTMLCanvasElement>(null);

  const computed = useMemo(() => {
    const a1 = Number(z1.re) || 0, b1 = Number(z1.im) || 0;
    const a2 = Number(z2.re) || 0, b2 = Number(z2.im) || 0;
    let res: { re: number; im: number } | null = null;
    let label = '';
    if (op === 'add') { res = { re: a1 + a2, im: b1 + b2 }; label = 'z₁ + z₂'; }
    else if (op === 'sub') { res = { re: a1 - a2, im: b1 - b2 }; label = 'z₁ − z₂'; }
    else if (op === 'mul') { res = { re: a1 * a2 - b1 * b2, im: a1 * b2 + b1 * a2 }; label = 'z₁ × z₂'; }
    else if (op === 'div') {
      const den = a2 * a2 + b2 * b2;
      if (den > 1e-15) {
        res = { re: (a1 * a2 + b1 * b2) / den, im: (b1 * a2 - a1 * b2) / den };
        label = 'z₁ ÷ z₂';
      }
    } else if (op === 'conj1') { res = { re: a1, im: -b1 }; label = 'conj(z₁)'; }
    else if (op === 'sqrt1') {
      const r = Math.hypot(a1, b1);
      const t = Math.atan2(b1, a1) / 2;
      res = { re: Math.sqrt(r) * Math.cos(t), im: Math.sqrt(r) * Math.sin(t) };
      label = '√z₁';
    }
    return { a1, b1, a2, b2, res, label };
  }, [z1, z2, op]);

  useEffect(() => {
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
    const textColor = styles.getPropertyValue('--graph-text').trim();

    ctx.fillStyle = bg;
    ctx.fillRect(0, 0, w, h);

    const { a1, b1, a2, b2, res } = computed;
    const maxV = Math.max(5, Math.abs(a1), Math.abs(b1), Math.abs(a2), Math.abs(b2), res ? Math.max(Math.abs(res.re), Math.abs(res.im)) : 0) * 1.25;
    const scale = Math.min(w, h) / (2 * maxV);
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

    ctx.font = '11px "JetBrains Mono", monospace';
    ctx.fillStyle = textColor;
    ctx.fillText('Re', w - 22, cy - 6);
    ctx.fillText('Im', cx + 6, 14);

    const drawVec = (re: number, im: number, color: string, label: string) => {
      const tx = sx(re), ty = sy(im);
      ctx.strokeStyle = color; ctx.fillStyle = color; ctx.lineWidth = 2.4;
      ctx.beginPath(); ctx.moveTo(cx, cy); ctx.lineTo(tx, ty); ctx.stroke();
      ctx.beginPath(); ctx.arc(tx, ty, 5, 0, Math.PI * 2); ctx.fill();
      ctx.font = '700 12px "JetBrains Mono", monospace';
      ctx.fillText(label, tx + 8, ty - 6);
    };

    drawVec(a1, b1, '#F97316', 'z₁');
    drawVec(a2, b2, '#38BDF8', 'z₂');
    if (res) drawVec(res.re, res.im, '#10B981', 'res');
  }, [computed, theme]);

  return (
    <div className="grid grid-cols-1 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)] gap-4 h-full min-h-0 w-full min-w-0">
      <div className="flex flex-col gap-3">
        <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col gap-3">
          <div>
            <div className="text-xs font-bold text-[#F97316] mb-1.5">z₁ = a₁ + b₁i</div>
            <div className="grid grid-cols-2 gap-2">
              <input type="number" step="any" value={z1.re} onChange={(e) => setZ1((p) => ({ ...p, re: e.target.value }))} placeholder="Real" className="h-10 px-3 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] font-mono-num text-sm font-bold outline-none focus:border-[var(--primary)]" />
              <input type="number" step="any" value={z1.im} onChange={(e) => setZ1((p) => ({ ...p, im: e.target.value }))} placeholder="Imag" className="h-10 px-3 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] font-mono-num text-sm font-bold outline-none focus:border-[var(--primary)]" />
            </div>
          </div>
          <div>
            <div className="text-xs font-bold text-[#38BDF8] mb-1.5">z₂ = a₂ + b₂i</div>
            <div className="grid grid-cols-2 gap-2">
              <input type="number" step="any" value={z2.re} onChange={(e) => setZ2((p) => ({ ...p, re: e.target.value }))} placeholder="Real" className="h-10 px-3 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] font-mono-num text-sm font-bold outline-none focus:border-[var(--primary)]" />
              <input type="number" step="any" value={z2.im} onChange={(e) => setZ2((p) => ({ ...p, im: e.target.value }))} placeholder="Imag" className="h-10 px-3 rounded-xl bg-[var(--surface)] border border-[var(--border-strong)] font-mono-num text-sm font-bold outline-none focus:border-[var(--primary)]" />
            </div>
          </div>
          <div className="flex flex-wrap gap-1.5">
            {[
              { id: 'add', lbl: 'z₁ + z₂' },
              { id: 'sub', lbl: 'z₁ − z₂' },
              { id: 'mul', lbl: 'z₁ × z₂' },
              { id: 'div', lbl: 'z₁ ÷ z₂' },
              { id: 'conj1', lbl: 'conj(z₁)' },
              { id: 'sqrt1', lbl: '√z₁' },
            ].map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => { feedback('tap'); setOp(item.id as COp); }}
                className={`h-8 px-3 rounded-lg text-xs font-bold border ${
                  op === item.id
                    ? 'bg-[var(--primary)] text-[var(--on-primary)] border-transparent'
                    : 'bg-[var(--surface)] text-[var(--text-secondary)] border-[var(--border)]'
                }`}
              >
                {item.lbl}
              </button>
            ))}
          </div>
        </div>

        <div className="p-4 rounded-2xl bg-[var(--surface-card)] border border-[var(--border)] flex flex-col gap-2.5">
          {computed.res ? (
            <>
              <div className="text-xs font-semibold text-[var(--text-muted)]">{computed.label}</div>
              <div className="font-mono-num text-2xl font-bold text-[var(--success)]">
                {formatComplex(computed.res.re, computed.res.im, 7)}
              </div>
              <div className="grid grid-cols-2 gap-2 text-xs">
                <div className="p-2.5 rounded-xl bg-[var(--surface)] border border-[var(--border)]">
                  <div className="text-[var(--text-muted)]">Polar Form</div>
                  <div className="font-mono-num font-bold text-[var(--text)] mt-0.5">
                    {formatPolar(computed.res.re, computed.res.im, degreeMode)}
                  </div>
                </div>
                <div className="p-2.5 rounded-xl bg-[var(--surface)] border border-[var(--border)]">
                  <div className="text-[var(--text-muted)]">Modulus |z|</div>
                  <div className="font-mono-num font-bold text-[var(--text)] mt-0.5">
                    {fmtNum(Math.hypot(computed.res.re, computed.res.im), 7)}
                  </div>
                </div>
              </div>
              <button
                type="button"
                onClick={() => onSendToCalc(formatComplex(computed.res!.re, computed.res!.im, 7), computed.label)}
                className="h-10 rounded-xl bg-[var(--primary)] hover:bg-[var(--primary-hover)] text-[var(--on-primary)] text-xs font-bold"
              >
                Save to History
              </button>
            </>
          ) : (
            <div className="text-sm text-[var(--danger)]">Cannot divide by zero</div>
          )}
        </div>
      </div>

      {/* Argand Plane Visualization */}
      <div className="rounded-2xl border border-[var(--border-strong)] bg-[var(--graph-bg)] overflow-hidden min-h-[260px] flex flex-col">
        <canvas ref={canvasRef} className="w-full h-full min-h-[260px] block flex-1" />
      </div>
    </div>
  );
}
