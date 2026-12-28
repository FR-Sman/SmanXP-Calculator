import { useCallback, useEffect, useState } from 'react';
import {
  ArrowLeftRight,
  Calculator,
  Clock,
  FolderOpen,
  Grid,
  Moon,
  SlidersHorizontal,
  Sun,
} from 'lucide-react';
import type {
  AppSettings,
  AppTab,
  FormulaFolder,
  FormulaItem,
  HistoryEntry,
  ToolId,
  VariableMeta,
} from './types/calculator';
import { defaultUnitFolders, LIGHT_THEMES, makeId } from './lib/defaultData';
import {
  applyThemeToDom,
  loadPersistedState,
  savePersistedState,
} from './lib/storage';
import {
  countFolderFormulas,
  deleteFolderImmutable,
  findFolderById,
  findFormulaRef,
} from './lib/mathEngine';
import { useFeedback } from './hooks/useFeedback';
import { useOnlineStatus } from './hooks/usePWAInstall';
import { CalculatorView } from './components/CalculatorView';
import { FormulaLibrary } from './components/FormulaLibrary';
import { ToolsHub } from './components/ToolsHub';
import { UnitsView } from './components/UnitsView';
import { HistoryView } from './components/HistoryView';
import { SettingsModal } from './components/SettingsModal';
import { ConfirmModal, FolderPromptModal, SaveFormulaModal } from './components/ActionModals';

function updateFolderRecursive(
  list: FormulaFolder[],
  targetId: string,
  fn: (f: FormulaFolder) => FormulaFolder
): FormulaFolder[] {
  return list.map((f) => {
    if (f.id === targetId) return fn(f);
    return { ...f, children: updateFolderRecursive(f.children || [], targetId, fn) };
  });
}

function removeFormulaImmutable(list: FormulaFolder[], formulaId: string): FormulaFolder[] {
  return list.map((f) => ({
    ...f,
    formulas: (f.formulas || []).filter((x) => x.id !== formulaId),
    children: removeFormulaImmutable(f.children || [], formulaId),
  }));
}

export default function App() {
  const [initial] = useState(() => loadPersistedState());
  const [folders, setFolders] = useState<FormulaFolder[]>(initial.folders);
  const [values, setValues] = useState<Record<string, number>>(initial.values);
  const [history, setHistory] = useState<HistoryEntry[]>(initial.history);
  const [unitFolders, setUnitFolders] = useState(initial.unitFolders);
  const [settings, setSettings] = useState<AppSettings>(initial.settings);

  const [tab, setTab] = useState<AppTab>('calc');
  const [activeTool, setActiveTool] = useState<ToolId>('graph');
  const [expr, setExpr] = useState('');
  const [graphSeedExpr, setGraphSeedExpr] = useState('');
  const [activeFormulaId, setActiveFormulaId] = useState<string | null>(null);
  const [activeFolderId, setActiveFolderId] = useState('f_custom');
  const [answer, setAnswer] = useState(0);
  const [pendingRun, setPendingRun] = useState<{
    expr: string;
    formulaId: string | null;
    mode: 'calc' | 'solve';
    nonce: number;
  } | null>(null);

  // Modals
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [saveModalOpen, setSaveModalOpen] = useState(false);
  const [folderModal, setFolderModal] = useState<{ open: boolean; parentId: string }>({ open: false, parentId: '' });
  const [renameModal, setRenameModal] = useState<{ open: boolean; folder: FormulaFolder | null }>({ open: false, folder: null });
  const [confirmState, setConfirmState] = useState<{
    open: boolean;
    title: string;
    desc: string;
    confirmLabel?: string;
    secondaryLabel?: string;
    danger?: boolean;
    onConfirm: () => void;
    onSecondary?: () => void;
  } | null>(null);

  const [toastMsg, setToastMsg] = useState<string | null>(null);
  const isOnline = useOnlineStatus();
  const feedback = useFeedback(settings.soundOn);

  const showToast = useCallback((msg: string) => {
    setToastMsg(msg);
  }, []);

  useEffect(() => {
    if (!toastMsg) return;
    const t = setTimeout(() => setToastMsg(null), 2200);
    return () => clearTimeout(t);
  }, [toastMsg]);

  // Apply theme to document
  useEffect(() => {
    applyThemeToDom(settings.theme);
  }, [settings.theme]);

  // Persist everything locally for 100% offline durability
  useEffect(() => {
    savePersistedState({ folders, values, history, unitFolders, settings });
  }, [folders, values, history, unitFolders, settings]);

  const updateSettings = useCallback((patch: Partial<AppSettings>) => {
    setSettings((prev) => ({ ...prev, ...patch }));
  }, []);

  const isLight = LIGHT_THEMES.has(settings.theme);
  const toggleDarkLight = () => {
    feedback('tap');
    updateSettings({ theme: isLight ? 'obsidian' : 'daylight' });
  };

  const pushHistory = useCallback((hExpr: string, result: string) => {
    setHistory((prev) => [
      { id: makeId('h'), expr: hExpr, result, ts: Date.now() },
      ...prev.slice(0, 79),
    ]);
  }, []);

  const handleSaveFormula = ({
    name,
    expr: fExpr,
    folderId,
    meta,
  }: {
    name: string;
    expr: string;
    folderId: string;
    meta: Record<string, VariableMeta>;
  }) => {
    const existing = activeFormulaId ? findFormulaRef(folders, activeFormulaId) : null;
    const newItem: FormulaItem = {
      id: existing ? existing.formula.id : makeId('fm'),
      name,
      expr: fExpr,
      fav: existing?.formula.fav || false,
      meta,
    };

    setFolders((prev) => {
      const cleaned = existing ? removeFormulaImmutable(prev, existing.formula.id) : prev;
      return updateFolderRecursive(cleaned, folderId, (f) => ({
        ...f,
        open: true,
        formulas: [newItem, ...(f.formulas || [])],
      }));
    });
    setActiveFormulaId(newItem.id);
    setActiveFolderId(folderId);
    setExpr(fExpr);
    setSaveModalOpen(false);
    showToast(`Saved "${name}"`);
  };

  const handleRunFormula = (item: FormulaItem, folderId: string, mode: 'calc' | 'solve') => {
    setActiveFormulaId(item.id);
    setActiveFolderId(folderId);
    setTab('calc');
    setPendingRun({ expr: item.expr, formulaId: item.id, mode, nonce: Date.now() });
  };

  const handleEditFormula = (item: FormulaItem, folderId: string) => {
    setActiveFormulaId(item.id);
    setActiveFolderId(folderId);
    setExpr(item.expr);
    setTab('calc');
    showToast(`Loaded ${item.name}`);
  };

  const handleOpenGraph = (targetExpr: string) => {
    setGraphSeedExpr(targetExpr);
    setActiveTool('graph');
    setTab('tools');
  };

  const handleExportJson = () => {
    const payload = {
      app: 'FR-SmanXP PRO',
      version: 4,
      exportedAt: new Date().toISOString(),
      folders,
      variables: values,
    };
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `fr-smanxp-backup-${new Date().toISOString().slice(0, 10)}.json`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    showToast('Backup exported');
  };

  const handleImportFile = (file: File) => {
    const reader = new FileReader();
    reader.onload = () => {
      try {
        const data = JSON.parse(String(reader.result));
        if (!data || !Array.isArray(data.folders)) {
          showToast('Invalid JSON backup');
          return;
        }
        const total = data.folders.reduce((s: number, f: FormulaFolder) => s + countFolderFormulas(f), 0);
        setConfirmState({
          open: true,
          title: 'Import Formula Backup',
          desc: `Found ${data.folders.length} folders (${total} formulas). Merge into your library or replace everything?`,
          confirmLabel: 'Replace',
          secondaryLabel: 'Merge',
          onSecondary: () => {
            setFolders((prev) => [...prev, ...data.folders]);
            if (data.variables) setValues((prev) => ({ ...prev, ...data.variables }));
            setConfirmState(null);
            showToast(`Merged ${total} formulas`);
          },
          onConfirm: () => {
            setFolders(data.folders);
            if (data.variables) setValues(data.variables);
            setConfirmState(null);
            showToast('Library replaced');
          },
        });
      } catch {
        showToast('Could not read JSON file');
      }
    };
    reader.readAsText(file);
  };

  const existingActiveFormula = activeFormulaId ? findFormulaRef(folders, activeFormulaId)?.formula || null : null;

  const libraryProps = {
    folders,
    activeFormulaId,
    onRunFormula: handleRunFormula,
    onEditFormula: handleEditFormula,
    onGraphFormula: handleOpenGraph,
    onToggleFolder: (folderId: string) =>
      setFolders((prev) => updateFolderRecursive(prev, folderId, (f) => ({ ...f, open: !f.open }))),
    onToggleFav: (folderId: string, formulaId: string) =>
      setFolders((prev) =>
        updateFolderRecursive(prev, folderId, (f) => ({
          ...f,
          formulas: f.formulas.map((x) => (x.id === formulaId ? { ...x, fav: !x.fav } : x)),
        }))
      ),
    onDeleteFormula: (_folderId: string, formulaId: string) => {
      setFolders((prev) => removeFormulaImmutable(prev, formulaId));
      if (activeFormulaId === formulaId) setActiveFormulaId(null);
      showToast('Formula removed');
    },
    onOpenAddFolder: (parentId: string) => setFolderModal({ open: true, parentId }),
    onOpenRenameFolder: (folder: FormulaFolder) => setRenameModal({ open: true, folder }),
    onDeleteFolder: (folder: FormulaFolder) =>
      setConfirmState({
        open: true,
        title: `Delete "${folder.name}"?`,
        desc: 'This removes the folder and all formulas inside it.',
        confirmLabel: 'Delete',
        danger: true,
        onConfirm: () => {
          setFolders((prev) => deleteFolderImmutable(prev, folder.id));
          setConfirmState(null);
          showToast('Folder deleted');
        },
      }),
    onExportJson: handleExportJson,
    onImportFile: handleImportFile,
    onNewFormula: () => {
      setActiveFormulaId(null);
      setSaveModalOpen(true);
    },
    feedback,
  };

  return (
    <div className="h-[100dvh] w-full flex flex-col bg-[var(--bg)] text-[var(--text)] overflow-hidden">
      {/* Slim Single-Row Header */}
      <header className="shrink-0 h-14 px-3 sm:px-5 pt-safe bg-[var(--surface)] border-b border-[var(--border)] flex items-center justify-between gap-4 z-20">
        {/* Zone 1: Brand wordmark */}
        <button
          type="button"
          onClick={() => { feedback('tap'); setTab('calc'); }}
          className="flex items-center gap-2.5 whitespace-nowrap shrink-0"
        >
          <span className="w-8 h-8 rounded-lg bg-[var(--primary)] text-[var(--on-primary)] flex items-center justify-center text-xs font-extrabold tracking-tight">
            FR
          </span>
          <span className="text-[15px] font-bold tracking-tight text-[var(--text)]">
            SmanXP <span className="text-[var(--primary)]">PRO</span>
          </span>
        </button>

        {/* Zone 2: Desktop Navigation Tabs */}
        <nav className="hidden lg:flex items-center gap-1" aria-label="Primary navigation">
          {[
            { id: 'calc' as AppTab, label: 'Calculator' },
            { id: 'tools' as AppTab, label: 'Tools' },
            { id: 'units' as AppTab, label: 'Units' },
            { id: 'history' as AppTab, label: 'History' },
          ].map((nav) => {
            const active = tab === nav.id || (nav.id === 'calc' && tab === 'library');
            return (
              <button
                key={nav.id}
                type="button"
                onClick={() => { feedback('tap'); setTab(nav.id); }}
                className={`h-9 px-4 rounded-lg text-sm font-medium whitespace-nowrap shrink-0 transition-colors ${
                  active
                    ? 'bg-[var(--surface-elevated)] text-[var(--text)] font-semibold'
                    : 'text-[var(--text-muted)] hover:text-[var(--text)]'
                }`}
              >
                {nav.label}
              </button>
            );
          })}
        </nav>

        {/* Zone 3: Quick Actions */}
        <div className="flex items-center gap-1.5 shrink-0">
          <button
            type="button"
            onClick={() => {
              feedback('tap');
              updateSettings({ degreeMode: !settings.degreeMode });
              showToast(!settings.degreeMode ? 'Degree mode' : 'Radian mode');
            }}
            className={`h-8 px-2.5 rounded-lg border text-xs font-bold whitespace-nowrap transition-colors ${
              settings.degreeMode
                ? 'bg-[var(--warning-soft)] text-[var(--warning)] border-[var(--warning)]/30'
                : 'bg-[var(--accent-soft)] text-[var(--accent)] border-[var(--accent)]/30'
            }`}
          >
            {settings.degreeMode ? 'DEG' : 'RAD'}
          </button>

          <button
            type="button"
            onClick={toggleDarkLight}
            aria-label={isLight ? 'Switch to dark mode' : 'Switch to light mode'}
            title={isLight ? 'Switch to dark mode' : 'Switch to light mode'}
            className="w-9 h-9 rounded-lg hover:bg-[var(--surface-elevated)] flex items-center justify-center text-[var(--text-secondary)] hover:text-[var(--text)] transition-colors"
          >
            {isLight ? <Moon className="w-4.5 h-4.5" /> : <Sun className="w-4.5 h-4.5" />}
          </button>

          <button
            type="button"
            onClick={() => { feedback('tap'); setSettingsOpen(true); }}
            aria-label="Open settings and themes"
            title="Themes, precision & install"
            className="w-9 h-9 rounded-lg hover:bg-[var(--surface-elevated)] flex items-center justify-center text-[var(--text-secondary)] hover:text-[var(--text)] transition-colors"
          >
            <SlidersHorizontal className="w-4.5 h-4.5" />
          </button>
        </div>
      </header>

      {/* Main Content Workspace */}
      <main className="flex-1 min-h-0 min-w-0 w-full overflow-hidden relative">
        {(tab === 'calc' || tab === 'library') && (
          <div className="h-full w-full min-h-0 min-w-0 grid grid-cols-1 lg:grid-cols-[minmax(372px,430px)_minmax(0,1fr)]">
            {/* Calculator Column (hidden on mobile only when viewing Formulas tab) */}
            <div className={`${tab === 'library' ? 'hidden lg:flex' : 'flex'} flex-col min-h-0 min-w-0 w-full h-full overflow-hidden lg:border-r lg:border-[var(--border)]`}>
              <CalculatorView
                expr={expr}
                setExpr={setExpr}
                activeFormulaId={activeFormulaId}
                setActiveFormulaId={setActiveFormulaId}
                folders={folders}
                values={values}
                setValues={setValues}
                answer={answer}
                setAnswer={setAnswer}
                settings={settings}
                onToggleKeypadOnly={() => {
                  const next = !(settings.keypadOnly ?? true);
                  updateSettings({ keypadOnly: next });
                  showToast(next ? 'Keypad-only mode (soft keyboard hidden)' : 'System keyboard enabled');
                }}
                onPushHistory={pushHistory}
                onOpenSaveModal={() => setSaveModalOpen(true)}
                onOpenGraphWithExpr={handleOpenGraph}
                onToast={showToast}
                feedback={feedback}
                pendingRunTrigger={pendingRun}
                clearPendingRun={() => setPendingRun(null)}
              />
            </div>

            {/* Formula Library Side Panel (full screen on mobile Formulas tab, docked on desktop) */}
            <div className={`${tab === 'calc' ? 'hidden lg:flex' : 'flex'} flex-col min-h-0 min-w-0 w-full h-full overflow-hidden`}>
              <FormulaLibrary {...libraryProps} />
            </div>
          </div>
        )}

        {tab === 'tools' && (
          <ToolsHub
            activeTool={activeTool}
            setActiveTool={setActiveTool}
            graphSeedExpr={graphSeedExpr}
            calcExpr={expr}
            values={values}
            answer={answer}
            settings={settings}
            onChangeGravity={(gravity) => updateSettings({ gravity })}
            onInsertConstant={(token, label) => {
              setExpr((prev) => prev + token);
              setTab('calc');
              showToast(`Inserted ${label}`);
            }}
            onPushHistory={pushHistory}
            onToast={showToast}
            feedback={feedback}
          />
        )}

        {tab === 'units' && (
          <UnitsView
            unitFolders={unitFolders}
            setUnitFolders={setUnitFolders}
            onInsertToCalc={(numStr) => {
              setExpr((prev) => prev + numStr);
              setTab('calc');
              showToast(`Inserted ${numStr}`);
            }}
            onResetDefaults={() =>
              setConfirmState({
                open: true,
                title: 'Reset unit conversions?',
                desc: 'Restores all default conversion categories and formulas.',
                confirmLabel: 'Reset',
                danger: true,
                onConfirm: () => {
                  setUnitFolders(defaultUnitFolders());
                  setConfirmState(null);
                  showToast('Defaults restored');
                },
              })
            }
            onToast={showToast}
            feedback={feedback}
            gravity={settings.gravity.mode === 'original' ? 9.80665 : settings.gravity.value}
          />
        )}

        {tab === 'history' && (
          <HistoryView
            history={history}
            onSelectEntry={(entry) => {
              const cleaned = entry.expr.replace(/^SOLVE [^:]+:\s*/, '').trim();
              setExpr(cleaned);
              setTab('calc');
            }}
            onClearHistory={() =>
              setConfirmState({
                open: true,
                title: 'Clear history?',
                desc: 'Removes all saved calculation history entries.',
                confirmLabel: 'Clear',
                danger: true,
                onConfirm: () => {
                  setHistory([]);
                  setConfirmState(null);
                  showToast('History cleared');
                },
              })
            }
            feedback={feedback}
          />
        )}
      </main>

      {/* Mobile Bottom Navigation Bar */}
      <nav
        aria-label="Mobile navigation"
        className="lg:hidden shrink-0 pb-safe bg-[var(--surface)] border-t border-[var(--border)] grid grid-cols-5 h-16 z-20"
      >
        {[
          { id: 'calc' as AppTab, label: 'Calc', icon: Calculator },
          { id: 'library' as AppTab, label: 'Formulas', icon: FolderOpen },
          { id: 'tools' as AppTab, label: 'Tools', icon: Grid },
          { id: 'units' as AppTab, label: 'Units', icon: ArrowLeftRight },
          { id: 'history' as AppTab, label: 'History', icon: Clock },
        ].map((item) => {
          const Icon = item.icon;
          const active = tab === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => { feedback('tap'); setTab(item.id); }}
              className={`flex flex-col items-center justify-center gap-0.5 text-[11px] font-medium transition-colors ${
                active ? 'text-[var(--primary)] font-semibold' : 'text-[var(--text-muted)]'
              }`}
            >
              <span className={`w-10 h-7 rounded-full flex items-center justify-center transition-colors ${active ? 'bg-[var(--primary-soft)]' : ''}`}>
                <Icon className="w-[18px] h-[18px]" />
              </span>
              <span>{item.label}</span>
            </button>
          );
        })}
      </nav>

      {/* Subtle Offline Notice */}
      {!isOnline && (
        <div className="fixed bottom-20 lg:bottom-4 left-4 z-40 px-3 py-1.5 rounded-lg bg-[var(--warning)] text-[#09090b] text-xs font-bold shadow-lg">
          Offline — Running from local cache
        </div>
      )}

      {/* Toast Feedback */}
      {toastMsg && (
        <div className="fixed top-16 left-1/2 -translate-x-1/2 z-50 px-4 py-2 rounded-full bg-[var(--text)] text-[var(--surface)] text-xs font-semibold shadow-lg pointer-events-none whitespace-nowrap max-w-[92vw] truncate">
          {toastMsg}
        </div>
      )}

      {/* Modals */}
      <SettingsModal
        open={settingsOpen}
        onClose={() => setSettingsOpen(false)}
        settings={settings}
        onUpdateSettings={updateSettings}
        values={values}
        onDeleteVar={(k) =>
          setValues((prev) => {
            const next = { ...prev };
            delete next[k];
            return next;
          })
        }
        onClearVars={() => setValues({})}
        feedback={feedback}
      />

      <SaveFormulaModal
        open={saveModalOpen}
        onClose={() => setSaveModalOpen(false)}
        expr={expr}
        folders={folders}
        existingFormula={existingActiveFormula}
        defaultFolderId={activeFolderId}
        onSave={handleSaveFormula}
      />

      <FolderPromptModal
        open={folderModal.open}
        title="Create Folder"
        label="Folder Name"
        placeholder="e.g. Thermodynamics"
        folders={folders}
        defaultParentId={folderModal.parentId}
        showParentSelect
        confirmLabel="Create"
        onClose={() => setFolderModal({ open: false, parentId: '' })}
        onSubmit={(name, parentId) => {
          const nf: FormulaFolder = { id: makeId('f'), name, open: true, children: [], formulas: [] };
          setFolders((prev) => {
            if (!parentId) return [...prev, nf];
            const exists = findFolderById(prev, parentId);
            if (!exists) return [...prev, nf];
            return updateFolderRecursive(prev, parentId, (f) => ({
              ...f,
              open: true,
              children: [...(f.children || []), nf],
            }));
          });
          setFolderModal({ open: false, parentId: '' });
          showToast(`Created "${name}"`);
        }}
      />

      <FolderPromptModal
        open={renameModal.open}
        title="Rename Folder"
        label="New Name"
        initialValue={renameModal.folder?.name || ''}
        confirmLabel="Rename"
        onClose={() => setRenameModal({ open: false, folder: null })}
        onSubmit={(name) => {
          if (renameModal.folder) {
            setFolders((prev) => updateFolderRecursive(prev, renameModal.folder!.id, (f) => ({ ...f, name })));
            showToast(`Renamed to "${name}"`);
          }
          setRenameModal({ open: false, folder: null });
        }}
      />

      {confirmState && (
        <ConfirmModal
          open={confirmState.open}
          title={confirmState.title}
          description={confirmState.desc}
          confirmLabel={confirmState.confirmLabel}
          secondaryLabel={confirmState.secondaryLabel}
          danger={confirmState.danger}
          onClose={() => setConfirmState(null)}
          onConfirm={confirmState.onConfirm}
          onSecondary={confirmState.onSecondary}
        />
      )}
    </div>
  );
}
