import {
  Atom,
  Grid3X3,
  LineChart,
  Radical,
  Sigma,
  Sparkles,
} from 'lucide-react';
import type { AppSettings, GravityPreference, ToolId } from '../types/calculator';
import { GraphTool } from './tools/GraphTool';
import { EquationTool } from './tools/EquationTool';
import { CalculusTool } from './tools/CalculusTool';
import { MatrixVectorTool } from './tools/MatrixVectorTool';
import { ComplexTool } from './tools/ComplexTool';
import { ConstantsTool } from './tools/ConstantsTool';

interface ToolsHubProps {
  activeTool: ToolId;
  setActiveTool: (t: ToolId) => void;
  graphSeedExpr: string;
  calcExpr: string;
  values: Record<string, number>;
  answer: number;
  settings: AppSettings;
  onChangeGravity: (pref: GravityPreference) => void;
  onInsertConstant: (token: string, label: string) => void;
  onPushHistory: (expr: string, result: string) => void;
  onToast: (msg: string) => void;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
}

const TOOL_TABS: Array<{ id: ToolId; label: string; icon: typeof LineChart }> = [
  { id: 'graph', label: '2D Graph', icon: LineChart },
  { id: 'equation', label: 'Equations', icon: Radical },
  { id: 'calculus', label: 'Calculus', icon: Sigma },
  { id: 'matrix', label: 'Matrix / Vec', icon: Grid3X3 },
  { id: 'complex', label: 'Complex', icon: Sparkles },
  { id: 'constants', label: 'Constants', icon: Atom },
];

export function ToolsHub({
  activeTool,
  setActiveTool,
  graphSeedExpr,
  calcExpr,
  values,
  answer,
  settings,
  onChangeGravity,
  onInsertConstant,
  onPushHistory,
  onToast,
  feedback,
}: ToolsHubProps) {
  return (
    <div className="flex flex-col h-full min-h-0 bg-[var(--bg)]">
      {/* Clean Horizontal Tool Switcher */}
      <div className="px-4 py-2.5 bg-[var(--surface)] border-b border-[var(--border)] shrink-0">
        <div className="flex items-center gap-1.5 overflow-x-auto no-scrollbar max-w-7xl mx-auto">
          {TOOL_TABS.map((t) => {
            const Icon = t.icon;
            const active = activeTool === t.id;
            return (
              <button
                key={t.id}
                type="button"
                onClick={() => { feedback('tap'); setActiveTool(t.id); }}
                className={`h-9 px-3.5 rounded-xl text-xs font-semibold inline-flex items-center gap-1.5 whitespace-nowrap shrink-0 border transition-colors ${
                  active
                    ? 'bg-[var(--primary-soft)] text-[var(--primary)] border-[var(--primary)]/40'
                    : 'bg-[var(--surface-card)] text-[var(--text-secondary)] border-[var(--border)] hover:text-[var(--text)]'
                }`}
              >
                <Icon className="w-3.5 h-3.5" />
                {t.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Spacious Interactive Workspace */}
      <div className="flex-1 overflow-y-auto thin-scroll p-4">
        <div className="max-w-7xl mx-auto h-full min-h-0">
          {activeTool === 'graph' && (
            <GraphTool
              initialExpr={graphSeedExpr}
              values={values}
              answer={answer}
              settings={settings}
              onUseActiveFormula={() => {
                if (!calcExpr.trim()) {
                  onToast('No active expression in Calc');
                  return '';
                }
                return calcExpr.trim();
              }}
              feedback={feedback}
            />
          )}
          {activeTool === 'equation' && (
            <EquationTool
              theme={settings.theme}
              onSendToCalc={(resultText, label) => {
                onPushHistory(label, resultText);
                onToast('Saved equation result to History');
              }}
              feedback={feedback}
            />
          )}
          {activeTool === 'calculus' && (
            <CalculusTool
              initialExpr={calcExpr}
              values={values}
              answer={answer}
              settings={settings}
              onSendToCalc={(val, label) => {
                onPushHistory(label, String(val));
                onToast(`Saved ${val} to History`);
              }}
              feedback={feedback}
            />
          )}
          {activeTool === 'matrix' && (
            <MatrixVectorTool
              degreeMode={settings.degreeMode}
              theme={settings.theme}
              onToast={onToast}
              feedback={feedback}
            />
          )}
          {activeTool === 'complex' && (
            <ComplexTool
              degreeMode={settings.degreeMode}
              theme={settings.theme}
              onSendToCalc={(text, label) => {
                onPushHistory(label, text);
                onToast(`Saved ${text} to History`);
              }}
              feedback={feedback}
            />
          )}
          {activeTool === 'constants' && (
            <ConstantsTool
              gravity={settings.gravity}
              onChangeGravity={onChangeGravity}
              onInsertConstant={onInsertConstant}
              onToast={onToast}
              feedback={feedback}
            />
          )}
        </div>
      </div>
    </div>
  );
}
