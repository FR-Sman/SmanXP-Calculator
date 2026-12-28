export type AppTab = 'calc' | 'library' | 'tools' | 'units' | 'history';

export type ToolId = 'graph' | 'equation' | 'calculus' | 'matrix' | 'complex' | 'constants';

export type ThemeId = 'obsidian' | 'midnight' | 'oled' | 'emerald' | 'daylight' | 'paper';

export interface ThemeMeta {
  id: ThemeId;
  label: string;
  mode: 'dark' | 'light';
  swatch: string;
  accent: string;
}

export interface VariableMeta {
  unit?: string;
  def?: number;
}

export interface FormulaItem {
  id: string;
  name: string;
  expr: string;
  fav?: boolean;
  meta?: Record<string, VariableMeta>;
}

export interface FormulaFolder {
  id: string;
  name: string;
  open?: boolean;
  formulas: FormulaItem[];
  children: FormulaFolder[];
}

export interface HistoryEntry {
  id: string;
  expr: string;
  result: string;
  ts: number;
}

export interface UnitItem {
  id: string;
  from: string;
  to: string;
  expr: string;
  fav?: boolean;
}

export interface UnitFolder {
  id: string;
  name: string;
  open?: boolean;
  items: UnitItem[];
}

export interface CalcStep {
  label: string;
  expr: string;
  raw?: string;
  isFinal?: boolean;
  isWarn?: boolean;
}

export interface GravityPreference {
  mode: 'original' | 'custom';
  value: number;
}

export interface AppSettings {
  theme: ThemeId;
  degreeMode: boolean;
  soundOn: boolean;
  fixedDecimals: boolean;
  decimalPlaces: number;
  stepsEnabled: boolean;
  keypadOnly?: boolean;
  gravity: GravityPreference;
}

export interface CalcSession {
  mode: 'calc' | 'solve';
  expr: string;
  displayExpr?: string;
  isEquation?: boolean;
  vars: string[];
  targetVar?: string;
  index: number;
  pristine: boolean;
}

export interface ConstantItem {
  id: string;
  symbol: string;
  label: string;
  insert: string;
  displayValue: string;
  unit: string;
  category: 'Physics' | 'Math' | 'Chemistry';
}

export interface PersistedState {
  folders: FormulaFolder[];
  values: Record<string, number>;
  history: HistoryEntry[];
  unitFolders: UnitFolder[];
  settings: AppSettings;
}
