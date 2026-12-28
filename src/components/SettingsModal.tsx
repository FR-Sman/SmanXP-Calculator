import { useState } from 'react';
import {
  Download,
  Keyboard,
  Minus,
  Moon,
  Plus,
  Sun,
  Trash2,
  Volume2,
  VolumeX,
  X,
} from 'lucide-react';
import type { AppSettings, ThemeId } from '../types/calculator';
import { THEMES } from '../lib/defaultData';
import { formatVar } from '../lib/mathEngine';
import { usePWAInstall } from '../hooks/usePWAInstall';

interface SettingsModalProps {
  open: boolean;
  onClose: () => void;
  settings: AppSettings;
  onUpdateSettings: (patch: Partial<AppSettings>) => void;
  values: Record<string, number>;
  onDeleteVar: (key: string) => void;
  onClearVars: () => void;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
}

export function SettingsModal({
  open,
  onClose,
  settings,
  onUpdateSettings,
  values,
  onDeleteVar,
  onClearVars,
  feedback,
}: SettingsModalProps) {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showIOSGuide, setShowIOSGuide] = useState(false);

  if (!open) return null;
  const varEntries = Object.entries(values);

  return (
    <div
      className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-end sm:items-center justify-center sm:p-4"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label="Settings and Appearance"
        onClick={(e) => e.stopPropagation()}
        className="animate-sheet w-full max-w-lg max-h-[88dvh] overflow-y-auto thin-scroll rounded-t-3xl sm:rounded-3xl bg-[var(--surface)] border border-[var(--border-strong)] p-5 pb-safe flex flex-col gap-5 shadow-2xl"
      >
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-lg font-bold text-[var(--text)]">Appearance &amp; Settings</h2>
            <p className="text-xs text-[var(--text-muted)]">Stored locally for offline use</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="w-9 h-9 rounded-full hover:bg-[var(--surface-elevated)] flex items-center justify-center text-[var(--text-secondary)]"
            aria-label="Close settings"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* PWA Install Action */}
        {!isInstalled && (isInstallable || isIOS) && (
          <div className="p-3.5 rounded-2xl bg-[var(--primary-soft)] border border-[var(--primary)]/30 flex items-center justify-between gap-3">
            <div>
              <div className="text-sm font-bold text-[var(--text)]">Install Offline App</div>
              <div className="text-xs text-[var(--text-secondary)]">
                Add SmanXP Pro to your home screen for instant offline access.
              </div>
            </div>
            {isInstallable ? (
              <button
                type="button"
                onClick={install}
                className="h-9 px-3.5 rounded-xl bg-[var(--primary)] text-[var(--on-primary)] text-xs font-bold inline-flex items-center gap-1.5 shrink-0"
              >
                <Download className="w-3.5 h-3.5" />
                Install
              </button>
            ) : (
              <button
                type="button"
                onClick={() => setShowIOSGuide((v) => !v)}
                className="h-9 px-3.5 rounded-xl bg-[var(--primary)] text-[var(--on-primary)] text-xs font-bold shrink-0"
              >
                iOS Guide
              </button>
            )}
          </div>
        )}

        {showIOSGuide && (
          <div className="p-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] text-xs text-[var(--text-secondary)] leading-relaxed">
            1. Tap the <strong>Share</strong> button in Safari toolbar.<br />
            2. Scroll down and tap <strong>Add to Home Screen</strong>.
          </div>
        )}

        {/* Quick Themes */}
        <div className="flex flex-col gap-2.5">
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold text-[var(--text-secondary)]">Theme Palette</span>
            <div className="flex items-center gap-1 text-[11px] text-[var(--text-muted)]">
              <Moon className="w-3 h-3" /> Dark / <Sun className="w-3 h-3" /> Light
            </div>
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-3 gap-2">
            {THEMES.map((t) => {
              const active = settings.theme === t.id;
              return (
                <button
                  key={t.id}
                  type="button"
                  onClick={() => {
                    feedback('tap');
                    onUpdateSettings({ theme: t.id as ThemeId });
                  }}
                  className={`p-2.5 rounded-xl border text-left flex items-center gap-2.5 transition-colors ${
                    active
                      ? 'bg-[var(--primary-soft)] border-[var(--primary)]'
                      : 'bg-[var(--surface-card)] border-[var(--border)] hover:border-[var(--border-strong)]'
                  }`}
                >
                  <span
                    className="w-5 h-5 rounded-full shrink-0 border border-black/15"
                    style={{
                      background: `linear-gradient(135deg, ${t.swatch} 55%, ${t.accent} 55%)`,
                    }}
                  />
                  <div className="min-w-0">
                    <div className="text-xs font-semibold text-[var(--text)] truncate">{t.label}</div>
                    <div className="text-[10px] text-[var(--text-muted)] capitalize">{t.mode}</div>
                  </div>
                </button>
              );
            })}
          </div>
        </div>

        {/* Calculator Preferences */}
        <div className="flex flex-col gap-2">
          <span className="text-xs font-bold text-[var(--text-secondary)]">Preferences</span>

          <div className="p-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] flex items-center justify-between gap-2">
            <div>
              <div className="text-xs font-semibold text-[var(--text)]">Fixed Decimal Places (FIX)</div>
              <div className="text-[11px] text-[var(--text-muted)]">Round live &amp; final results uniformly</div>
            </div>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => { feedback('tap'); onUpdateSettings({ fixedDecimals: !settings.fixedDecimals }); }}
                className={`h-8 px-2.5 rounded-lg text-xs font-bold ${
                  settings.fixedDecimals
                    ? 'bg-[var(--primary)] text-[var(--on-primary)]'
                    : 'bg-[var(--surface)] border border-[var(--border)] text-[var(--text-secondary)]'
                }`}
              >
                {settings.fixedDecimals ? 'ON' : 'OFF'}
              </button>
              {settings.fixedDecimals && (
                <div className="flex items-center gap-1 bg-[var(--surface)] border border-[var(--border)] rounded-lg px-1 h-8">
                  <button
                    type="button"
                    onClick={() => onUpdateSettings({ decimalPlaces: Math.max(0, settings.decimalPlaces - 1) })}
                    className="p-1 text-[var(--text-secondary)] hover:text-[var(--text)]"
                    aria-label="Decrease decimals"
                  >
                    <Minus className="w-3 h-3" />
                  </button>
                  <span className="font-mono-num text-xs font-bold w-4 text-center">{settings.decimalPlaces}</span>
                  <button
                    type="button"
                    onClick={() => onUpdateSettings({ decimalPlaces: Math.min(12, settings.decimalPlaces + 1) })}
                    className="p-1 text-[var(--text-secondary)] hover:text-[var(--text)]"
                    aria-label="Increase decimals"
                  >
                    <Plus className="w-3 h-3" />
                  </button>
                </div>
              )}
            </div>
          </div>

          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              onClick={() => { feedback('tap'); onUpdateSettings({ soundOn: !settings.soundOn }); }}
              className="p-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] flex items-center justify-between text-xs font-semibold"
            >
              <span className="inline-flex items-center gap-1.5">
                {settings.soundOn ? <Volume2 className="w-4 h-4 text-[var(--primary)]" /> : <VolumeX className="w-4 h-4 text-[var(--text-muted)]" />}
                Tap Sound
              </span>
              <span className={settings.soundOn ? 'text-[var(--success)]' : 'text-[var(--text-muted)]'}>
                {settings.soundOn ? 'ON' : 'OFF'}
              </span>
            </button>

            <button
              type="button"
              onClick={() => { feedback('tap'); onUpdateSettings({ stepsEnabled: !settings.stepsEnabled }); }}
              className="p-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] flex items-center justify-between text-xs font-semibold"
            >
              <span>Show Steps</span>
              <span className={settings.stepsEnabled ? 'text-[var(--success)]' : 'text-[var(--text-muted)]'}>
                {settings.stepsEnabled ? 'ON' : 'OFF'}
              </span>
            </button>
          </div>

          <button
            type="button"
            onClick={() => { feedback('tap'); onUpdateSettings({ keypadOnly: !(settings.keypadOnly ?? true) }); }}
            className="p-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] flex items-center justify-between gap-2 text-xs font-semibold"
          >
            <div className="flex items-center gap-2 text-left">
              <Keyboard className="w-4 h-4 text-[var(--primary)] shrink-0" />
              <div>
                <div className="text-[var(--text)]">Keypad-Only Mode</div>
                <div className="text-[11px] font-normal text-[var(--text-muted)]">
                  Keep mobile keyboard hidden when moving the cursor
                </div>
              </div>
            </div>
            <span className={(settings.keypadOnly ?? true) ? 'text-[var(--success)] shrink-0' : 'text-[var(--text-muted)] shrink-0'}>
              {(settings.keypadOnly ?? true) ? 'ON' : 'OFF'}
            </span>
          </button>
        </div>

        {/* Stored Variables */}
        <div className="flex flex-col gap-2">
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold text-[var(--text-secondary)]">
              Stored Variables ({varEntries.length})
            </span>
            {varEntries.length > 0 && (
              <button
                type="button"
                onClick={() => { feedback('del'); onClearVars(); }}
                className="text-xs font-semibold text-[var(--danger)] hover:underline"
              >
                Clear All
              </button>
            )}
          </div>
          {varEntries.length === 0 ? (
            <div className="p-3 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] text-xs text-[var(--text-muted)]">
              No saved variable values yet.
            </div>
          ) : (
            <div className="grid grid-cols-2 gap-1.5 max-h-40 overflow-y-auto thin-scroll">
              {varEntries.map(([k, v]) => (
                <div
                  key={k}
                  className="px-3 py-2 rounded-xl bg-[var(--surface-card)] border border-[var(--border)] flex items-center justify-between gap-2 text-xs"
                >
                  <span className="font-mono-num font-bold text-[var(--primary)]">{formatVar(k)}</span>
                  <span className="font-mono-num text-[var(--text)] truncate flex-1 text-right">{v}</span>
                  <button
                    type="button"
                    onClick={() => { feedback('del'); onDeleteVar(k); }}
                    className="text-[var(--text-muted)] hover:text-[var(--danger)]"
                    aria-label={`Delete ${k}`}
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
