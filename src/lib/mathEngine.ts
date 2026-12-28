import katex from 'katex';
import * as math from 'mathjs';
import type { CalcStep, FormulaFolder, FormulaItem } from '../types/calculator';

export const FUNCTIONS = new Set([
  'sin', 'cos', 'tan', 'asin', 'acos', 'atan',
  'sec', 'csc', 'cot', 'sinh', 'cosh', 'tanh',
  'sqrt', 'cbrt', 'abs', 'log', 'ln', 'exp',
  'floor', 'ceil', 'round', 'min', 'max', 'sign',
]);

export const CONSTANTS = new Set(['pi', 'e', 'i', 'Ans', 'GRAVITY', '__g_const__', '__pi_const__']);

const SYMBOL_MAP: Record<string, string> = {
  'θ': 'theta',
  'α': 'alpha',
  'π': '__pi_const__',
  '𝑔': 'g',
  '×': '*',
  '÷': '/',
  '−': '-',
  '√': 'sqrt',
};

export function autoCloseParens(s: string): string {
  let open = 0;
  for (let i = 0; i < s.length; i++) {
    if (s[i] === '(') open++;
    else if (s[i] === ')' && open > 0) open--;
  }
  return open > 0 ? s + ')'.repeat(open) : s;
}

export function splitEquation(expr: string): { lhs: string; rhs: string } | null {
  const s = String(expr || '').trim();
  const parts = s.split(/(?<![=!<>])=(?!=)/);
  if (parts.length !== 2) return null;
  const lhs = parts[0].trim();
  const rhs = parts[1].trim();
  if (!lhs || !rhs) return null;
  return { lhs, rhs };
}

export function normalizeExpr(expr: string): string {
  let s = String(expr || '');
  for (const [a, b] of Object.entries(SYMBOL_MAP)) {
    s = s.split(a).join(b);
  }
  // Support implicit percent like 50% -> (50/100)
  s = s.replace(/(\d+(?:\.\d+)?)\s*%/g, '($1/100)');
  if (!/(?<![=!<>])=(?!=)/.test(s)) {
    s = autoCloseParens(s);
  }
  return s;
}

export function formatVar(v: string): string {
  return v === 'theta' ? 'θ' : v === 'alpha' ? 'α' : v;
}

export function displayExprText(str: string): string {
  return String(str || '')
    .replace(/__g_const__|GRAVITY/g, 'g')
    .replace(/__pi_const__/g, 'π')
    .replace(/\btheta\b/g, 'θ')
    .replace(/\balpha\b/g, 'α')
    .replace(/\s+/g, ' ')
    .trim();
}

function polishTex(tex: string): string {
  return tex
    .replace(/\\mathrm\{ln\}/g, '\\ln')
    .replace(/\\mathrm\{log\}/g, '\\log')
    .replace(/\\mathrm\{Ans\}/g, '\\text{Ans}')
    .replace(/__g\\_const__|GRAVITY/g, 'g')
    .replace(/__pi\\_const__/g, '\\pi')
    .replace(/\\left\(([^()]+?)\\right\)/g, '($1)');
}

export function exprToLatex(expr: string): string {
  if (!expr || !expr.trim()) return '';
  const eq = splitEquation(expr);
  if (eq) {
    return `${exprToLatex(eq.lhs)} = ${exprToLatex(eq.rhs)}`;
  }
  const norm = normalizeExpr(expr);
  try {
    const node = math.parse(norm);
    return polishTex(node.toTex({ parenthesis: 'auto', implicit: 'hide' }));
  } catch {
    return displayExprText(expr)
      .replace(/θ/g, '\\theta ')
      .replace(/α/g, '\\alpha ')
      .replace(/π/g, '\\pi ')
      .replace(/\*/g, ' \\cdot ')
      .replace(/\b(sin|cos|tan|asin|acos|atan|log|ln)\(/g, '\\$1(');
  }
}

export function renderLatexToHtml(latex: string, displayMode = false): string {
  if (!latex) return '';
  try {
    return katex.renderToString(latex, {
      displayMode,
      throwOnError: false,
      strict: 'ignore',
      trust: false,
    });
  } catch {
    return latex;
  }
}

export function getVariables(expr: string): string[] {
  const node = math.parse(normalizeExpr(expr));
  const vars = new Set<string>();
  node.traverse((n) => {
    const sym = n as math.SymbolNode;
    if (sym.isSymbolNode && !FUNCTIONS.has(sym.name) && !CONSTANTS.has(sym.name)) {
      vars.add(sym.name);
    }
  });
  return [...vars];
}

function normDeg(x: number): number {
  let d = ((x % 360) + 360) % 360;
  if (Math.abs(d - 360) < 1e-10) d = 0;
  return d;
}

function exactSinDeg(d: number): number | null {
  const map: Record<number, number> = { 0: 0, 30: 0.5, 90: 1, 150: 0.5, 180: 0, 210: -0.5, 270: -1, 330: -0.5 };
  for (const [k, v] of Object.entries(map)) {
    if (Math.abs(d - Number(k)) < 1e-10) return v;
  }
  if (Math.abs(d - 45) < 1e-10 || Math.abs(d - 135) < 1e-10) return Math.SQRT1_2;
  if (Math.abs(d - 225) < 1e-10 || Math.abs(d - 315) < 1e-10) return -Math.SQRT1_2;
  if (Math.abs(d - 60) < 1e-10 || Math.abs(d - 120) < 1e-10) return Math.sqrt(3) / 2;
  if (Math.abs(d - 240) < 1e-10 || Math.abs(d - 300) < 1e-10) return -Math.sqrt(3) / 2;
  return null;
}

function exactCosDeg(d: number): number | null {
  return exactSinDeg(normDeg(d + 90));
}

export class TrigUndefinedError extends Error {
  diag: string;
  constructor(msg: string, diag: string) {
    super(msg);
    this.diag = diag;
  }
}

export interface EvalContext {
  values: Record<string, number>;
  answer: number;
  degreeMode: boolean;
  gravity: number;
}

export function makeScope(ctx: EvalContext, extra: Record<string, number | math.Complex> = {}): Record<string, unknown> {
  const { degreeMode, gravity, values, answer } = ctx;
  const scope: Record<string, unknown> = {
    g: gravity,
    ...values,
    ...extra,
    Ans: answer,
    pi: Math.PI,
    __pi_const__: Math.PI,
    GRAVITY: gravity,
    __g_const__: gravity,
    e: Math.E,
    i: math.complex(0, 1),
  };

  scope.sin = (x: number | math.Complex) => {
    if (typeof x !== 'number') return math.sin(x);
    const deg = degreeMode ? normDeg(x) : normDeg((x * 180) / Math.PI);
    const ex = exactSinDeg(deg);
    if (ex !== null) return ex;
    const v = Math.sin(degreeMode ? (x * Math.PI) / 180 : x);
    return Math.abs(v) < 1e-14 ? 0 : v;
  };
  scope.cos = (x: number | math.Complex) => {
    if (typeof x !== 'number') return math.cos(x);
    const deg = degreeMode ? normDeg(x) : normDeg((x * 180) / Math.PI);
    const ex = exactCosDeg(deg);
    if (ex !== null) return ex;
    const v = Math.cos(degreeMode ? (x * Math.PI) / 180 : x);
    return Math.abs(v) < 1e-14 ? 0 : v;
  };
  scope.tan = (x: number | math.Complex) => {
    if (typeof x !== 'number') return math.tan(x);
    const deg = degreeMode ? normDeg(x) : normDeg((x * 180) / Math.PI);
    if (Math.abs(deg - 90) < 1e-10 || Math.abs(deg - 270) < 1e-10) {
      throw new TrigUndefinedError('Undefined', `sin/cos = ${Math.abs(deg - 90) < 1e-10 ? '1/0' : '−1/0'}`);
    }
    const s = (scope.sin as (n: number) => number)(x);
    const c = (scope.cos as (n: number) => number)(x);
    if (Math.abs(c) < 1e-14) throw new TrigUndefinedError('Undefined', 'Division by 0');
    const v = s / c;
    return Math.abs(v) < 1e-14 ? 0 : v;
  };
  scope.sec = (x: number) => {
    const c = (scope.cos as (n: number) => number)(x);
    if (Math.abs(c) < 1e-14) throw new TrigUndefinedError('Undefined', '1/cos = 1/0');
    return 1 / c;
  };
  scope.csc = (x: number) => {
    const s = (scope.sin as (n: number) => number)(x);
    if (Math.abs(s) < 1e-14) throw new TrigUndefinedError('Undefined', '1/sin = 1/0');
    return 1 / s;
  };
  scope.cot = (x: number) => {
    const s = (scope.sin as (n: number) => number)(x);
    const c = (scope.cos as (n: number) => number)(x);
    if (Math.abs(s) < 1e-14) throw new TrigUndefinedError('Undefined', 'cos/sin = 1/0');
    const v = c / s;
    return Math.abs(v) < 1e-14 ? 0 : v;
  };
  scope.asin = (x: number) => (degreeMode ? (Math.asin(x) * 180) / Math.PI : Math.asin(x));
  scope.acos = (x: number) => (degreeMode ? (Math.acos(x) * 180) / Math.PI : Math.acos(x));
  scope.atan = (x: number) => (degreeMode ? (Math.atan(x) * 180) / Math.PI : Math.atan(x));
  scope.ln = Math.log;
  scope.log = Math.log10;
  scope.sqrt = (x: number | math.Complex) => {
    if (typeof x === 'number' && x < 0) return math.sqrt(math.complex(x, 0));
    return typeof x === 'number' ? Math.sqrt(x) : math.sqrt(x);
  };
  return scope;
}

export function evaluateExpr(expr: string, ctx: EvalContext, extra: Record<string, number> = {}): unknown {
  return math.evaluate(normalizeExpr(expr), makeScope(ctx, extra));
}

export function evaluateReal(expr: string, ctx: EvalContext, extra: Record<string, number> = {}): number {
  const res = math.evaluate(normalizeExpr(expr), makeScope(ctx, extra));
  if (typeof res === 'number' && Number.isFinite(res)) return res;
  if (res && typeof res === 'object' && 'isComplex' in res) {
    const c = res as math.Complex;
    if (Math.abs(c.im) < 1e-11 && Number.isFinite(c.re)) return c.re;
  }
  return NaN;
}

export function compileForGraph(expr: string, vName: string, ctx: EvalContext): ((x: number) => number) | null {
  try {
    const norm = normalizeExpr(expr);
    const compiled = math.compile(norm);
    const scope = makeScope(ctx);
    return (x: number) => {
      try {
        scope[vName] = x;
        const r = compiled.evaluate(scope);
        if (typeof r === 'number' && Number.isFinite(r)) return r;
        if (r && typeof r === 'object' && 'isComplex' in r) {
          const c = r as math.Complex;
          if (Math.abs(c.im) < 1e-10 && Number.isFinite(c.re)) return c.re;
        }
        return NaN;
      } catch {
        return NaN;
      }
    };
  } catch {
    return null;
  }
}

export function gcd(a: number, b: number): number {
  let x = Math.abs(Math.round(a));
  let y = Math.abs(Math.round(b));
  while (y) {
    const t = y;
    y = x % y;
    x = t;
  }
  return x || 1;
}

function rationalApprox(x: number, maxDen = 1000, tol = 1e-8): { n: number; d: number } | null {
  if (!Number.isFinite(x)) return null;
  let h1 = 1, h2 = 0, k1 = 0, k2 = 1;
  let b = Math.abs(x);
  for (let i = 0; i < 20; i++) {
    const a = Math.floor(b);
    let aux = h1;
    h1 = a * h1 + h2;
    h2 = aux;
    aux = k1;
    k1 = a * k1 + k2;
    k2 = aux;
    if (k1 > maxDen) return null;
    if (Math.abs(Math.abs(x) - h1 / k1) < tol) return { n: x < 0 ? -h1 : h1, d: k1 };
    const diff = b - a;
    if (diff < 1e-12) break;
    b = 1 / diff;
  }
  return null;
}

export function toFraction(x: number, maxDen = 10000): string {
  const r = rationalApprox(x, maxDen, 1e-9);
  if (!r) return Number(x.toPrecision(10)).toString();
  return r.d === 1 ? `${r.n}` : `${r.n}/${r.d}`;
}

function extractSquares(n: number): { out: number; inside: number } {
  let out = 1, inside = n;
  for (let i = 2; i * i <= inside; i++) {
    while (inside % (i * i) === 0) {
      out *= i;
      inside = Math.floor(inside / (i * i));
    }
  }
  return { out, inside };
}

export function toExactSymbolic(x: number): string | null {
  if (!Number.isFinite(x)) return null;
  if (Math.abs(x) < 1e-12) return '0';
  const sign = x < 0 ? '−' : '';
  const ax = Math.abs(x);
  if (Math.abs(ax - Math.round(ax)) < 1e-9) return `${sign}${Math.round(ax)}`;
  const r = rationalApprox(ax, 500, 1e-9);
  if (r && r.d > 1) return `${sign}${r.n}/${r.d}`;
  const sq = ax * ax;
  if (sq <= 1e7) {
    const rq = rationalApprox(sq, 200, 1e-6);
    if (rq && rq.n > 0 && rq.d > 0) {
      const top = rq.n * rq.d;
      const bot = rq.d;
      if (top <= 1e8) {
        const { out, inside } = extractSquares(top);
        if (inside > 1 && inside <= 5000) {
          const g = gcd(out, bot);
          const num = out / g;
          const den = bot / g;
          const rad = num === 1 ? `√${inside}` : `${num}√${inside}`;
          const formatted = den === 1 ? `${sign}${rad}` : `${sign}(${rad})/${den}`;
          if (Math.abs(ax - (num * Math.sqrt(inside)) / den) < 1e-7) return formatted;
        }
      }
    }
  }
  const piR = rationalApprox(ax / Math.PI, 120, 1e-8);
  if (piR && piR.n > 0) {
    if (piR.d === 1) return piR.n === 1 ? `${sign}π` : `${sign}${piR.n}π`;
    return piR.n === 1 ? `${sign}π/${piR.d}` : `${sign}${piR.n}π/${piR.d}`;
  }
  return null;
}

export function fmtNum(n: number, prec = 8): string {
  if (!Number.isFinite(n)) return 'Undefined';
  return Math.abs(n) < 1e-12 ? '0' : String(Number(n.toPrecision(prec)));
}

export function formatResult(
  val: number,
  mode: number,
  fixedDecimals: boolean,
  decimalPlaces: number
): string {
  if (!Number.isFinite(val)) return 'Undefined';
  if (mode === 1) return toExactSymbolic(val) || toFraction(val);
  if (mode === 2) return val.toExponential(5).replace('e+', ' × 10^').replace('e', ' × 10^');
  if (fixedDecimals) {
    if (Math.abs(val) >= 1e21 || (val !== 0 && Math.abs(val) < Math.pow(10, -Math.max(1, decimalPlaces)))) {
      return val.toExponential(5).replace('e+', ' × 10^').replace('e', ' × 10^');
    }
    return val.toFixed(decimalPlaces);
  }
  const clean = Math.abs(val) < 1e-13 ? 0 : val;
  if (Math.abs(clean) >= 1e12 || (clean !== 0 && Math.abs(clean) < 1e-6)) {
    return clean.toExponential(6).replace('e+', ' × 10^').replace('e', ' × 10^');
  }
  return Number(clean.toPrecision(11)).toString();
}

export function formatComplex(re: number, im: number, prec = 7): string {
  const r = Math.abs(re) < 1e-11 ? 0 : re;
  const i = Math.abs(im) < 1e-11 ? 0 : im;
  if (i === 0) return fmtNum(r, prec);
  if (r === 0) return `${fmtNum(i, prec)}i`;
  const sign = i >= 0 ? ' + ' : ' − ';
  return `${fmtNum(r, prec)}${sign}${fmtNum(Math.abs(i), prec)}i`;
}

export function formatPolar(re: number, im: number, degreeMode: boolean): string {
  const r = Math.hypot(re, im);
  const thetaRad = Math.atan2(im, re);
  const theta = degreeMode ? (thetaRad * 180) / Math.PI : thetaRad;
  return `${fmtNum(r, 7)} ∠ ${fmtNum(theta, 6)}${degreeMode ? '°' : ' rad'}`;
}

export function solveAllRoots(
  expr: string,
  targetVar: string,
  targetResult: number,
  ctx: EvalContext
): number[] {
  const f = (x: number) => evaluateReal(expr, ctx, { [targetVar]: x }) - targetResult;
  const roots: number[] = [];
  const pushUnique = (r: number) => {
    if (!Number.isFinite(r)) return;
    const clean = Math.abs(r) < 1e-10 ? 0 : Number(r.toPrecision(10));
    const check = f(clean);
    if (!Number.isFinite(check) || Math.abs(check) > 1e-4) return;
    if (!roots.some((x) => Math.abs(x - clean) < 1e-5)) roots.push(clean);
  };

  for (let v = -200; v < 200 && roots.length < 6; v += 0.5) {
    const a = v, b = v + 0.5;
    const fa = f(a), fb = f(b);
    if (!Number.isFinite(fa) || !Number.isFinite(fb)) continue;
    if (Math.abs(fa) < 1e-9) { pushUnique(a); continue; }
    if (fa * fb < 0) {
      let lo = a, hi = b, flo = fa;
      for (let k = 0; k < 55; k++) {
        const m = 0.5 * (lo + hi);
        const fm = f(m);
        if (!Number.isFinite(fm)) break;
        if (Math.abs(fm) < 1e-10) { lo = hi = m; break; }
        if (flo * fm < 0) hi = m;
        else { lo = m; flo = fm; }
      }
      pushUnique(0.5 * (lo + hi));
    }
  }

  if (!roots.length) {
    // Secant fallback
    let x0 = ctx.values[targetVar] !== undefined ? ctx.values[targetVar] : 1;
    let x1 = x0 === 0 ? 1.5 : x0 * 1.15 + 0.5;
    for (let i = 0; i < 60; i++) {
      const y0 = f(x0), y1 = f(x1);
      if (!Number.isFinite(y1)) break;
      if (Math.abs(y1) < 1e-10) { pushUnique(x1); break; }
      const d = y1 - y0;
      if (Math.abs(d) < 1e-14) break;
      const x2 = x1 - (y1 * (x1 - x0)) / d;
      if (!Number.isFinite(x2)) break;
      x0 = x1;
      x1 = x2;
    }
    pushUnique(x1);
  }
  if (!roots.length) throw new Error(`Could not converge for ${formatVar(targetVar)}`);
  return roots.sort((a, b) => a - b);
}

export function buildEvalSteps(expr: string, ctx: EvalContext): CalcStep[] {
  const out: CalcStep[] = [];
  const norm = normalizeExpr(expr);
  const origDisp = displayExprText(expr);
  out.push({ label: 'Formula', expr: origDisp, raw: expr });
  let scope: Record<string, unknown>;
  let root: math.MathNode;
  try {
    scope = makeScope(ctx);
    root = math.parse(norm);
  } catch {
    return out;
  }

  const subNode = root.cloneDeep().transform((n) => {
    const sym = n as math.SymbolNode;
    if (sym.isSymbolNode && !FUNCTIONS.has(sym.name) && sym.name !== 'i') {
      const val = scope[sym.name];
      if (typeof val === 'number' && Number.isFinite(val)) {
        return new math.ConstantNode(Number(val.toPrecision(8)));
      }
    }
    return n;
  });

  const angleNote = /\b(sin|cos|tan|asin|acos|atan)\(/.test(norm) ? ` (${ctx.degreeMode ? 'DEG' : 'RAD'})` : '';
  const subStr = displayExprText(subNode.toString());
  const seen = new Set<string>([origDisp]);
  if (!seen.has(subStr)) {
    seen.add(subStr);
    out.push({ label: `Substitute${angleNote}`, expr: subStr, raw: subNode.toString() });
  }

  let divZeroHit = false;
  const evalSub = (node: math.MathNode): number | null => {
    try {
      const res = node.compile().evaluate(scope);
      if (typeof res === 'number') {
        if (!Number.isFinite(res)) { divZeroHit = true; return null; }
        return res;
      }
      return null;
    } catch {
      return null;
    }
  };

  const isConstNum = (node: math.MathNode): boolean => {
    let cur = node;
    while ((cur as math.ParenthesisNode).isParenthesisNode) {
      cur = (cur as math.ParenthesisNode).content;
    }
    const op = cur as math.OperatorNode;
    return (cur as math.ConstantNode).isConstantNode || (op.isOperatorNode && op.isUnary() && (op.args[0] as math.ConstantNode).isConstantNode);
  };

  const batchReduce = (node: math.MathNode, shouldEval: (n: math.MathNode) => boolean): math.MathNode => {
    if ((node as math.ParenthesisNode).isParenthesisNode) {
      const p = node as math.ParenthesisNode;
      const inner = batchReduce(p.content, shouldEval);
      if (isConstNum(inner)) return inner;
      p.content = inner;
      return p;
    }
    if ((node as math.FunctionNode).isFunctionNode) {
      const fn = node as math.FunctionNode;
      if (fn.args?.length) {
        fn.args = fn.args.map((a) => batchReduce(a, shouldEval));
        if (fn.args.every(isConstNum) && shouldEval(fn)) {
          if (fn.fn?.name === 'tan' && ctx.degreeMode) {
            const av = evalSub(fn.args[0]);
            if (av !== null && Math.abs((((av % 180) + 180) % 180) - 90) < 1e-9) {
              divZeroHit = true;
              return fn;
            }
          }
          const v = evalSub(fn);
          if (v !== null) return new math.ConstantNode(Number(v.toPrecision(8)));
        }
      }
      return fn;
    }
    if ((node as math.OperatorNode).isOperatorNode) {
      const op = node as math.OperatorNode;
      if (op.args?.length) {
        op.args = op.args.map((a) => batchReduce(a, shouldEval));
        if (op.args.every(isConstNum) && shouldEval(op)) {
          if (op.op === '/' && op.args.length === 2) {
            const d = evalSub(op.args[1]);
            if (d !== null && Math.abs(d) < 1e-12) {
              divZeroHit = true;
              return op;
            }
          }
          const v = evalSub(op);
          if (v !== null) return new math.ConstantNode(Number(v.toPrecision(8)));
        }
      }
      return op;
    }
    return node;
  };

  let working = subNode.cloneDeep();
  for (let p = 0; p < 2; p++) {
    working = batchReduce(working, (n) => (n as math.FunctionNode).isFunctionNode || ((n as math.OperatorNode).isOperatorNode && (n as math.OperatorNode).op === '^'));
    if (divZeroHit) {
      out.push({ label: 'Undefined', expr: 'Division by zero', isWarn: true });
      return out;
    }
    const s = displayExprText(working.toString());
    if (!seen.has(s) && !isConstNum(working)) {
      seen.add(s);
      out.push({ label: 'Powers & Functions', expr: s, raw: working.toString() });
    }
  }

  working = batchReduce(working, (n) => (n as math.OperatorNode).isOperatorNode && ((n as math.OperatorNode).op === '*' || (n as math.OperatorNode).op === '/'));
  if (divZeroHit) {
    out.push({ label: 'Undefined', expr: 'Division by zero', isWarn: true });
    return out;
  }
  const mulStr = displayExprText(working.toString());
  if (!seen.has(mulStr) && !isConstNum(working)) {
    seen.add(mulStr);
    out.push({ label: 'Simplify Terms', expr: mulStr, raw: working.toString() });
  }

  const finalVal = evalSub(root);
  if (divZeroHit || finalVal === null) {
    out.push({ label: 'Undefined', expr: 'Division by zero or invalid domain', isWarn: true });
    return out;
  }
  out.push({ label: 'Answer', expr: fmtNum(finalVal), raw: fmtNum(finalVal), isFinal: true });
  return out;
}

export function computeDerivative(expr: string, vName: string, x0: number, ctx: EvalContext): number {
  const h = 1e-6 * Math.max(1, Math.abs(x0));
  const f = (x: number) => evaluateReal(expr, ctx, { [vName]: x });
  const fp = (f(x0 + h) - f(x0 - h)) / (2 * h);
  if (!Number.isFinite(fp)) throw new Error('Derivative undefined at this point');
  return fp;
}

export function computeIntegral(expr: string, vName: string, a: number, b: number, ctx: EvalContext, n = 400): number {
  if (a === b) return 0;
  const f = (x: number) => evaluateReal(expr, ctx, { [vName]: x });
  const h = (b - a) / n;
  let sum = f(a) + f(b);
  for (let i = 1; i < n; i++) {
    const val = f(a + i * h);
    if (!Number.isFinite(val)) throw new Error(`Undefined near ${formatVar(vName)} = ${fmtNum(a + i * h, 5)}`);
    sum += (i % 2 === 0 ? 2 : 4) * val;
  }
  const res = (h / 3) * sum;
  if (!Number.isFinite(res)) throw new Error('Integral did not converge');
  return res;
}

export function findCubicRoots(a: number, b: number, c: number, d: number): number[] {
  const f = (x: number) => ((a * x + b) * x + c) * x + d;
  const roots: number[] = [];
  const pushUnique = (r: number) => {
    if (!Number.isFinite(r)) return;
    const clean = Math.abs(r) < 1e-9 ? 0 : Number(r.toPrecision(9));
    if (Math.abs(f(clean)) > 1e-4) return;
    if (!roots.some((x) => Math.abs(x - clean) < 1e-4)) roots.push(clean);
  };
  for (let x = -100; x < 100 && roots.length < 3; x += 0.25) {
    const fa = f(x), fb = f(x + 0.25);
    if (Math.abs(fa) < 1e-9) { pushUnique(x); continue; }
    if (fa * fb < 0) {
      let lo = x, hi = x + 0.25, flo = fa;
      for (let k = 0; k < 55; k++) {
        const m = (lo + hi) * 0.5;
        const fm = f(m);
        if (Math.abs(fm) < 1e-11) { lo = hi = m; break; }
        if (flo * fm < 0) hi = m;
        else { lo = m; flo = fm; }
      }
      pushUnique((lo + hi) * 0.5);
    }
  }
  return roots.sort((x, y) => x - y);
}

// Folder tree helpers
export function flattenFolders(list: FormulaFolder[], depth = 0, out: Array<{ id: string; name: string; depth: number }> = []) {
  list.forEach((f) => {
    out.push({ id: f.id, name: f.name, depth });
    if (f.children?.length) flattenFolders(f.children, depth + 1, out);
  });
  return out;
}

export function findFolderById(list: FormulaFolder[], id: string): FormulaFolder | null {
  for (const f of list) {
    if (f.id === id) return f;
    const found = findFolderById(f.children || [], id);
    if (found) return found;
  }
  return null;
}

export function findFormulaRef(
  list: FormulaFolder[],
  id: string
): { folder: FormulaFolder; formula: FormulaItem } | null {
  for (const f of list) {
    const found = (f.formulas || []).find((x) => x.id === id);
    if (found) return { folder: f, formula: found };
    const sub = findFormulaRef(f.children || [], id);
    if (sub) return sub;
  }
  return null;
}

export function countFolderFormulas(folder: FormulaFolder): number {
  let total = (folder.formulas || []).length;
  (folder.children || []).forEach((c) => { total += countFolderFormulas(c); });
  return total;
}

export function deleteFolderImmutable(list: FormulaFolder[], id: string): FormulaFolder[] {
  return list
    .filter((f) => f.id !== id)
    .map((f) => ({
      ...f,
      children: deleteFolderImmutable(f.children || [], id),
    }));
}
