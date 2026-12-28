import { defaultLibrary, defaultUnitFolders, LIGHT_THEMES, STANDARD_GRAVITY } from './defaultData';
import type { AppSettings, PersistedState, ThemeId } from '../types/calculator';

const STORAGE_KEY = 'fr_smanxp_pro_v4';
const LEGACY_STORAGE_KEY = 'fr_smanxp_pro_v3';
const THEME_KEY = 'fr_smanxp_theme_v4';
const UNITS_LEGACY_KEY = 'fr_smanxp_units_v1';

export const DEFAULT_SETTINGS: AppSettings = {
  theme: 'obsidian',
  degreeMode: true,
  soundOn: true,
  fixedDecimals: false,
  decimalPlaces: 4,
  stepsEnabled: false,
  keypadOnly: true,
  gravity: { mode: 'original', value: STANDARD_GRAVITY },
};

export function loadPersistedState(): PersistedState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<PersistedState>;
      return {
        folders: Array.isArray(parsed.folders) && parsed.folders.length ? parsed.folders : defaultLibrary(),
        values: parsed.values && typeof parsed.values === 'object' ? parsed.values : {},
        history: Array.isArray(parsed.history) ? parsed.history : [],
        unitFolders: Array.isArray(parsed.unitFolders) && parsed.unitFolders.length ? parsed.unitFolders : defaultUnitFolders(),
        settings: {
          ...DEFAULT_SETTINGS,
          ...(parsed.settings || {}),
          gravity: {
            mode: parsed.settings?.gravity?.mode === 'custom' ? 'custom' : 'original',
            value:
              Number.isFinite(Number(parsed.settings?.gravity?.value)) && Number(parsed.settings?.gravity?.value) > 0
                ? Number(parsed.settings?.gravity?.value)
                : STANDARD_GRAVITY,
          },
        },
      };
    }

    // Migrate from legacy HTML version if present
    const legacyRaw = localStorage.getItem(LEGACY_STORAGE_KEY);
    const legacyUnitsRaw = localStorage.getItem(UNITS_LEGACY_KEY);
    const legacyTheme = localStorage.getItem('fr_smanxp_theme');

    let folders = defaultLibrary();
    let values: Record<string, number> = {};
    let history: PersistedState['history'] = [];
    if (legacyRaw) {
      const leg = JSON.parse(legacyRaw);
      if (Array.isArray(leg.folders) && leg.folders.length) folders = leg.folders;
      if (leg.values && typeof leg.values === 'object') values = leg.values;
      if (Array.isArray(leg.history)) {
        history = leg.history.map((h: { expr: string; result: string; ts?: number }, idx: number) => ({
          id: `hist_${h.ts || Date.now()}_${idx}`,
          expr: h.expr,
          result: String(h.result),
          ts: h.ts || Date.now(),
        }));
      }
    }

    let unitFolders = defaultUnitFolders();
    if (legacyUnitsRaw) {
      const parsedUnits = JSON.parse(legacyUnitsRaw);
      if (Array.isArray(parsedUnits) && parsedUnits.length) unitFolders = parsedUnits;
    }

    let theme: ThemeId = 'obsidian';
    if (legacyTheme === 'theme-light') theme = 'daylight';
    else if (legacyTheme === 'theme-paper') theme = 'paper';
    else if (legacyTheme === 'theme-midnight') theme = 'midnight';
    else if (legacyTheme === 'theme-midnight-black') theme = 'oled';
    else if (legacyTheme === 'theme-midnight-aqua') theme = 'emerald';

    return {
      folders,
      values,
      history,
      unitFolders,
      settings: { ...DEFAULT_SETTINGS, theme },
    };
  } catch {
    return {
      folders: defaultLibrary(),
      values: {},
      history: [],
      unitFolders: defaultUnitFolders(),
      settings: { ...DEFAULT_SETTINGS },
    };
  }
}

export function savePersistedState(state: PersistedState): void {
  try {
    localStorage.setItem(
      STORAGE_KEY,
      JSON.stringify({
        ...state,
        history: state.history.slice(0, 80),
      })
    );
    localStorage.setItem(THEME_KEY, state.settings.theme);
  } catch {
    // Ignore storage quota errors gracefully
  }
}

export function applyThemeToDom(theme: ThemeId): void {
  const root = document.documentElement;
  root.setAttribute('data-theme', theme);
  if (LIGHT_THEMES.has(theme)) {
    root.classList.remove('dark');
  } else {
    root.classList.add('dark');
  }
  const metaTheme = document.querySelector('meta[name="theme-color"]');
  if (metaTheme) {
    const colorMap: Record<ThemeId, string> = {
      obsidian: '#13161D',
      midnight: '#0C1425',
      oled: '#000000',
      emerald: '#091B1A',
      daylight: '#FFFFFF',
      paper: '#F4EEE1',
    };
    metaTheme.setAttribute('content', colorMap[theme]);
  }
  try {
    localStorage.setItem(THEME_KEY, theme);
  } catch {
    // Ignore
  }
}
