import React, { useMemo, useRef, useState } from 'react';
import {
  ChevronDown,
  ChevronRight,
  Download,
  FolderPlus,
  LineChart,
  MoreHorizontal,
  Pencil,
  Play,
  Plus,
  Search,
  SearchX,
  Star,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import type { FormulaFolder, FormulaItem } from '../types/calculator';
import { countFolderFormulas, formatVar, getVariables } from '../lib/mathEngine';
import { MathText } from './MathText';

interface FormulaLibraryProps {
  folders: FormulaFolder[];
  activeFormulaId: string | null;
  onRunFormula: (item: FormulaItem, folderId: string, mode: 'calc' | 'solve') => void;
  onEditFormula: (item: FormulaItem, folderId: string) => void;
  onGraphFormula: (expr: string) => void;
  onToggleFolder: (folderId: string) => void;
  onToggleFav: (folderId: string, formulaId: string) => void;
  onDeleteFormula: (folderId: string, formulaId: string) => void;
  onOpenAddFolder: (parentId: string) => void;
  onOpenRenameFolder: (folder: FormulaFolder) => void;
  onDeleteFolder: (folder: FormulaFolder) => void;
  onExportJson: () => void;
  onImportFile: (file: File) => void;
  onNewFormula: () => void;
  feedback: (kind?: 'tap' | 'eq' | 'del') => void;
}

interface FlatFormula {
  item: FormulaItem;
  folderId: string;
  folderName: string;
  rootId: string;
  rootName: string;
}

interface ChapterSection {
  folder: FormulaFolder;
  rootId: string;
  rootName: string;
  depth: number;
  formulas: FormulaItem[];
}

function splitLabel(raw: string): { title: string; symbol: string | null; subtitle: string | null } {
  const m = raw.match(/^(.*?)\s*\(([^)]+)\)\s*$/);
  if (m && m[1].trim() && m[2].trim()) {
    const inside = m[2].trim();
    const isShortSymbol = inside.length <= 5 && !/[\u0980-\u09FF\s]/.test(inside);
    if (isShortSymbol) {
      return { title: m[1].trim(), symbol: inside, subtitle: null };
    }
    return { title: m[1].trim(), symbol: null, subtitle: inside };
  }
  return { title: raw.trim(), symbol: null, subtitle: null };
}

function getVarSummary(item: FormulaItem): string {
  try {
    const vars = getVariables(item.expr);
    if (!vars.length) return 'constant';
    return vars
      .slice(0, 5)
      .map((v) => {
        const unit = item.meta?.[v]?.unit;
        const label = formatVar(v);
        return unit ? `${label} (${unit})` : label;
      })
      .join(' · ');
  } catch {
    return '';
  }
}

function collectFlatFormulas(
  list: FormulaFolder[],
  rootId = '',
  rootName = ''
): FlatFormula[] {
  const out: FlatFormula[] = [];
  for (const f of list) {
    const rid = rootId || f.id;
    const rname = rootName || splitLabel(f.name).title;
    for (const item of f.formulas || []) {
      out.push({ item, folderId: f.id, folderName: f.name, rootId: rid, rootName: rname });
    }
    if (f.children?.length) {
      out.push(...collectFlatFormulas(f.children, rid, rname));
    }
  }
  return out;
}

function collectChapters(
  folder: FormulaFolder,
  rootId: string,
  rootName: string,
  depth = 0
): ChapterSection[] {
  const sections: ChapterSection[] = [];
  const hasDirectFormulas = (folder.formulas || []).length > 0;
  const hasChildren = (folder.children || []).length > 0;

  if (hasDirectFormulas || !hasChildren) {
    sections.push({
      folder,
      rootId,
      rootName,
      depth,
      formulas: folder.formulas || [],
    });
  }
  for (const child of folder.children || []) {
    sections.push(...collectChapters(child, rootId, rootName, depth + 1));
  }
  return sections;
}

export function FormulaLibrary({
  folders,
  activeFormulaId,
  onRunFormula,
  onEditFormula,
  onGraphFormula,
  onToggleFolder,
  onToggleFav,
  onDeleteFormula,
  onOpenAddFolder,
  onOpenRenameFolder,
  onDeleteFolder,
  onExportJson,
  onImportFile,
  onNewFormula,
  feedback,
}: FormulaLibraryProps) {
  const [search, setSearch] = useState('');
  const [activeShelf, setActiveShelf] = useState<string>('all'); // 'all' | 'pinned' | rootFolder.id
  const [headerMenuOpen, setHeaderMenuOpen] = useState(false);
  const [folderMenuId, setFolderMenuId] = useState<string | null>(null);
  const [cardMenuId, setCardMenuId] = useState<string | null>(null);
  const fileRef = useRef<HTMLInputElement>(null);

  const q = search.trim().toLowerCase();

  const totalCount = useMemo(
    () => folders.reduce((sum, f) => sum + countFolderFormulas(f), 0),
    [folders]
  );

  const allFlat = useMemo(() => collectFlatFormulas(folders), [folders]);
  const pinnedItems = useMemo(() => allFlat.filter((x) => x.item.fav), [allFlat]);

  const matchesQuery = (item: FormulaItem, folderName: string): boolean => {
    if (!q) return true;
    if (item.name.toLowerCase().includes(q)) return true;
    if (item.expr.toLowerCase().includes(q)) return true;
    if (folderName.toLowerCase().includes(q)) return true;
    try {
      const vars = getVariables(item.expr);
      if (vars.some((v) => v.toLowerCase().includes(q) || formatVar(v).toLowerCase().includes(q))) {
        return true;
      }
    } catch {
      // ignore
    }
    return false;
  };

  const chapterSections = useMemo(() => {
    const roots =
      activeShelf === 'all'
        ? folders
        : activeShelf === 'pinned'
          ? []
          : folders.filter((f) => f.id === activeShelf);

    const raw: ChapterSection[] = [];
    for (const root of roots) {
      const rTitle = splitLabel(root.name).title;
      raw.push(...collectChapters(root, root.id, rTitle, 0));
    }

    if (!q) return raw;
    return raw
      .map((sec) => {
        const selfMatches = sec.folder.name.toLowerCase().includes(q) || sec.rootName.toLowerCase().includes(q);
        const filtered = selfMatches
          ? sec.formulas
          : sec.formulas.filter((fm) => matchesQuery(fm, sec.folder.name));
        return { ...sec, formulas: filtered };
      })
      .filter((sec) => sec.formulas.length > 0);
  }, [folders, activeShelf, q]);

  const filteredPinned = useMemo(
    () => pinnedItems.filter((x) => matchesQuery(x.item, `${x.rootName} ${x.folderName}`)),
    [pinnedItems, q]
  );

  const visibleMatchCount = useMemo(() => {
    if (activeShelf === 'pinned') return filteredPinned.length;
    return chapterSections.reduce((s, sec) => s + sec.formulas.length, 0);
  }, [activeShelf, filteredPinned.length, chapterSections]);

  const closeMenus = () => {
    if (headerMenuOpen) setHeaderMenuOpen(false);
    if (folderMenuId) setFolderMenuId(null);
    if (cardMenuId) setCardMenuId(null);
  };

  const renderSpecimenCard = (
    item: FormulaItem,
    folderId: string,
    contextLabel?: string
  ) => {
    const isActive = activeFormulaId === item.id;
    const isMenuOpen = cardMenuId === item.id;
    const { title, symbol, subtitle } = splitLabel(item.name);
    const varSummary = getVarSummary(item);

    return (
      <article
        key={`${folderId}_${item.id}`}
        onClick={() => {
          if (cardMenuId) setCardMenuId(null);
        }}
        className={`group relative flex flex-col justify-between gap-2 p-2.5 sm:p-3 rounded-xl sm:rounded-2xl border transition-colors min-w-0 ${
          isActive
            ? 'bg-[var(--primary-soft)]/35 border-[var(--primary)]/50'
            : 'bg-[var(--surface-card)] border-[var(--border)] hover:border-[var(--border-strong)]'
        }`}
      >
        {/* Header Row (single crisp line) */}
        <div className="flex items-center justify-between gap-1.5 min-w-0">
          <div className="flex items-baseline gap-1.5 min-w-0 flex-1">
            <h3 className="text-[13px] font-semibold text-[var(--text)] leading-tight truncate">
              {title}
            </h3>
            {symbol && (
              <span className="text-[11px] font-mono-num text-[var(--primary)] shrink-0">
                {symbol}
              </span>
            )}
            {subtitle && (
              <span className="text-[11px] text-[var(--text-muted)] truncate">
                · {subtitle}
              </span>
            )}
            {contextLabel && (
              <span className="text-[10.5px] text-[var(--text-muted)] truncate shrink-0 hidden sm:inline">
                · {contextLabel}
              </span>
            )}
          </div>

          <div className="flex items-center shrink-0" onClick={(e) => e.stopPropagation()}>
            <button
              type="button"
              onClick={() => { feedback('tap'); onToggleFav(folderId, item.id); }}
              aria-label={item.fav ? 'Unpin formula' : 'Pin formula'}
              title={item.fav ? 'Unpin from favorites' : 'Pin to favorites'}
              className={`w-6.5 h-6.5 rounded-md flex items-center justify-center transition-colors ${
                item.fav
                  ? 'text-[var(--warning)] hover:bg-[var(--warning-soft)]'
                  : 'text-[var(--text-muted)] hover:text-[var(--text)] hover:bg-[var(--surface-elevated)]'
              }`}
            >
              <Star className={`w-3.5 h-3.5 ${item.fav ? 'fill-current' : ''}`} />
            </button>

            <div className="relative">
              <button
                type="button"
                onClick={() => { feedback('tap'); setCardMenuId(isMenuOpen ? null : item.id); }}
                aria-label="More formula actions"
                className="w-6.5 h-6.5 rounded-md flex items-center justify-center text-[var(--text-muted)] hover:text-[var(--text)] hover:bg-[var(--surface-elevated)] transition-colors"
              >
                <MoreHorizontal className="w-3.5 h-3.5" />
              </button>

              {isMenuOpen && (
                <div className="absolute right-0 top-7 z-30 min-w-[140px] p-1 rounded-xl bg-[var(--surface-elevated)] border border-[var(--border-strong)] shadow-xl flex flex-col gap-0.5">
                  <button
                    type="button"
                    onClick={() => { setCardMenuId(null); feedback('tap'); onEditFormula(item, folderId); }}
                    className="h-8 px-2.5 rounded-lg text-xs font-medium text-[var(--text)] hover:bg-[var(--surface-pressed)] flex items-center gap-2 text-left"
                  >
                    <Pencil className="w-3.5 h-3.5 text-[var(--text-muted)]" />
                    Load &amp; Edit
                  </button>
                  <button
                    type="button"
                    onClick={() => { setCardMenuId(null); feedback('tap'); onGraphFormula(item.expr); }}
                    className="h-8 px-2.5 rounded-lg text-xs font-medium text-[var(--text)] hover:bg-[var(--surface-pressed)] flex items-center gap-2 text-left"
                  >
                    <LineChart className="w-3.5 h-3.5 text-[var(--accent)]" />
                    Plot Graph
                  </button>
                  <button
                    type="button"
                    onClick={() => { setCardMenuId(null); feedback('del'); onDeleteFormula(folderId, item.id); }}
                    className="h-8 px-2.5 rounded-lg text-xs font-medium text-[var(--danger)] hover:bg-[var(--danger-soft)] flex items-center gap-2 text-left"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                    Delete
                  </button>
                </div>
              )}
            </div>
          </div>
        </div>

        {/* Equation Stage + Inline Mobile Actions */}
        <div className="flex sm:flex-col items-stretch gap-2 min-w-0">
          <button
            type="button"
            onClick={() => { feedback('eq'); onRunFormula(item, folderId, 'calc'); }}
            title="Tap to calculate with this formula"
            className="flex-1 min-w-0 min-h-[38px] sm:min-h-[46px] px-2.5 py-1.5 rounded-lg bg-[var(--display-bg)] hover:bg-[var(--surface)] transition-colors flex items-center justify-start sm:justify-center overflow-x-auto no-scrollbar text-[var(--text)] cursor-pointer"
          >
            <MathText expr={item.expr} className="text-[13.5px] sm:text-[14.5px] whitespace-nowrap" />
          </button>

          {/* Compact Action Strip (inline right on mobile, clean footer on desktop) */}
          <div className="flex items-center sm:justify-between gap-1 shrink-0 sm:shrink min-w-0">
            <span
              className="hidden sm:inline text-[10.5px] font-mono-num text-[var(--text-muted)] truncate min-w-0"
              title={varSummary}
            >
              {varSummary}
            </span>

            <div className="flex items-center gap-1 shrink-0">
              <button
                type="button"
                onClick={() => { feedback('tap'); onRunFormula(item, folderId, 'solve'); }}
                className="h-8 sm:h-7 px-2 rounded-lg text-[11px] font-semibold text-[var(--success)] hover:bg-[var(--success-soft)] transition-colors whitespace-nowrap"
              >
                Solve
              </button>
              <button
                type="button"
                onClick={() => { feedback('eq'); onRunFormula(item, folderId, 'calc'); }}
                className="h-8 sm:h-7 px-2.5 rounded-lg bg-[var(--primary)] hover:bg-[var(--primary-hover)] text-[var(--on-primary)] text-[11px] font-bold inline-flex items-center gap-1 transition-colors whitespace-nowrap"
              >
                <Play className="w-2.5 h-2.5 fill-current" />
                Run
              </button>
            </div>
          </div>
        </div>
      </article>
    );
  };

  return (
    <div
      className="flex flex-col h-full min-h-0 w-full min-w-0 bg-[var(--bg)]"
      onClick={closeMenus}
    >
      {/* Top Workspace Header */}
      <div className="px-3.5 sm:px-4 pt-2.5 sm:pt-3 pb-2 bg-[var(--surface)] border-b border-[var(--border)] flex flex-col gap-2 sm:gap-2.5 shrink-0">
        {/* Title + Primary Action + Clean Overflow */}
        <div className="flex items-center justify-between gap-2">
          <div className="min-w-0">
            <h2 className="text-[16px] font-bold tracking-tight text-[var(--text)] leading-tight truncate">
              Formula Deck
            </h2>
            <p className="text-xs text-[var(--text-muted)] mt-0.5 truncate">
              {q ? `${visibleMatchCount} matching` : `${totalCount} formulas · ${pinnedItems.length} pinned · offline`}
            </p>
          </div>

          <div className="flex items-center gap-1.5 shrink-0" onClick={(e) => e.stopPropagation()}>
            <button
              type="button"
              onClick={() => { feedback('tap'); onNewFormula(); }}
              className="h-8.5 px-3 rounded-lg bg-[var(--primary)] hover:bg-[var(--primary-hover)] text-[var(--on-primary)] text-xs font-semibold inline-flex items-center gap-1.5 transition-colors whitespace-nowrap"
            >
              <Plus className="w-3.5 h-3.5" />
              New Formula
            </button>

            <div className="relative">
              <button
                type="button"
                onClick={() => { feedback('tap'); setHeaderMenuOpen((v) => !v); }}
                aria-label="Library actions"
                className="w-8.5 h-8.5 rounded-lg bg-[var(--surface-card)] hover:bg-[var(--surface-elevated)] border border-[var(--border)] flex items-center justify-center text-[var(--text-secondary)] hover:text-[var(--text)] transition-colors"
              >
                <MoreHorizontal className="w-4 h-4" />
              </button>

              {headerMenuOpen && (
                <div className="absolute right-0 top-10 z-30 min-w-[164px] p-1 rounded-xl bg-[var(--surface-elevated)] border border-[var(--border-strong)] shadow-xl flex flex-col gap-0.5">
                  <button
                    type="button"
                    onClick={() => { setHeaderMenuOpen(false); feedback('tap'); onOpenAddFolder(''); }}
                    className="h-8.5 px-2.5 rounded-lg text-xs font-medium text-[var(--text)] hover:bg-[var(--surface-pressed)] flex items-center gap-2 text-left"
                  >
                    <FolderPlus className="w-3.5 h-3.5 text-[var(--primary)]" />
                    New Subject Folder
                  </button>
                  <button
                    type="button"
                    onClick={() => { setHeaderMenuOpen(false); feedback('tap'); onExportJson(); }}
                    className="h-8.5 px-2.5 rounded-lg text-xs font-medium text-[var(--text)] hover:bg-[var(--surface-pressed)] flex items-center gap-2 text-left"
                  >
                    <Download className="w-3.5 h-3.5 text-[var(--text-muted)]" />
                    Export Backup JSON
                  </button>
                  <button
                    type="button"
                    onClick={() => { setHeaderMenuOpen(false); feedback('tap'); fileRef.current?.click(); }}
                    className="h-8.5 px-2.5 rounded-lg text-xs font-medium text-[var(--text)] hover:bg-[var(--surface-pressed)] flex items-center gap-2 text-left"
                  >
                    <Upload className="w-3.5 h-3.5 text-[var(--text-muted)]" />
                    Import Backup JSON
                  </button>
                </div>
              )}

              <input
                ref={fileRef}
                type="file"
                accept=".json,application/json"
                className="hidden"
                onChange={(e) => {
                  const f = e.target.files?.[0];
                  if (f) onImportFile(f);
                  e.target.value = '';
                }}
              />
            </div>
          </div>
        </div>

        {/* Search Input */}
        <div className="relative w-full min-w-0">
          <Search className="w-4 h-4 text-[var(--text-muted)] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search formula, বাংলা, or variable…"
            aria-label="Search formulas"
            className="w-full h-9 pl-9 pr-9 rounded-xl bg-[var(--surface-card)] border border-[var(--border-strong)] text-sm text-[var(--text)] placeholder:text-[var(--text-muted)] outline-none focus:border-[var(--primary)] transition-colors"
          />
          {search && (
            <button
              type="button"
              onClick={() => setSearch('')}
              aria-label="Clear search"
              className="w-7 h-7 rounded-lg flex items-center justify-center text-[var(--text-muted)] hover:text-[var(--text)] absolute right-1.5 top-1/2 -translate-y-1/2"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          )}
        </div>

        {/* Subject Shelf Tabs */}
        <div className="flex items-center gap-1.5 overflow-x-auto no-scrollbar -mx-1 px-1">
          <button
            type="button"
            onClick={() => { feedback('tap'); setActiveShelf('all'); }}
            className={`h-8 px-3 rounded-lg text-xs font-semibold whitespace-nowrap shrink-0 transition-colors ${
              activeShelf === 'all'
                ? 'bg-[var(--text)] text-[var(--surface)]'
                : 'text-[var(--text-secondary)] hover:bg-[var(--surface-elevated)] hover:text-[var(--text)]'
            }`}
          >
            All <span className="opacity-65 font-mono-num ml-0.5">{totalCount}</span>
          </button>

          <button
            type="button"
            onClick={() => { feedback('tap'); setActiveShelf('pinned'); }}
            className={`h-8 px-3 rounded-lg text-xs font-semibold whitespace-nowrap shrink-0 inline-flex items-center gap-1.5 transition-colors ${
              activeShelf === 'pinned'
                ? 'bg-[var(--warning-soft)] text-[var(--warning)]'
                : 'text-[var(--text-secondary)] hover:bg-[var(--surface-elevated)] hover:text-[var(--text)]'
            }`}
          >
            <Star className={`w-3 h-3 ${activeShelf === 'pinned' ? 'fill-current' : ''}`} />
            Pinned <span className="opacity-70 font-mono-num">{pinnedItems.length}</span>
          </button>

          {folders.map((root) => {
            const { title } = splitLabel(root.name);
            const cnt = countFolderFormulas(root);
            const isSel = activeShelf === root.id;
            return (
              <button
                key={root.id}
                type="button"
                onClick={() => { feedback('tap'); setActiveShelf(root.id); }}
                className={`h-8 px-3 rounded-lg text-xs font-semibold whitespace-nowrap shrink-0 transition-colors ${
                  isSel
                    ? 'bg-[var(--primary-soft)] text-[var(--primary)]'
                    : 'text-[var(--text-secondary)] hover:bg-[var(--surface-elevated)] hover:text-[var(--text)]'
                }`}
              >
                {title} <span className="opacity-65 font-mono-num ml-0.5">{cnt}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Main Airy Card Canvas */}
      <div className="flex-1 overflow-y-auto thin-scroll p-3 sm:p-4 flex flex-col gap-4 sm:gap-5">
        {/* Pinned Quick-Launch Spotlight */}
        {activeShelf === 'pinned' && (
          filteredPinned.length > 0 ? (
            <section className="flex flex-col gap-2.5">
              <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-3 gap-2 sm:gap-3">
                {filteredPinned.map((x) =>
                  renderSpecimenCard(x.item, x.folderId, `${x.rootName} · ${splitLabel(x.folderName).title}`)
                )}
              </div>
            </section>
          ) : (
            <div className="py-16 flex flex-col items-center justify-center gap-2 text-center">
              <Star className="w-7 h-7 text-[var(--text-muted)] opacity-50" />
              <div className="text-sm font-semibold text-[var(--text)]">No pinned formulas yet</div>
              <p className="text-xs text-[var(--text-muted)] max-w-xs">
                Tap the star icon on any formula card to keep your exam favorites right here.
              </p>
            </div>
          )
        )}

        {activeShelf === 'all' && !q && pinnedItems.length > 0 && (
          <section className="flex flex-col gap-3">
            <div className="flex items-center justify-between border-b border-[var(--border)] pb-2">
              <div className="flex items-baseline gap-2 min-w-0">
                <h3 className="text-xs font-bold tracking-wide text-[var(--text)]">
                  Quick Launch · Pinned
                </h3>
                <span className="text-[11px] font-mono-num text-[var(--text-muted)]">
                  {pinnedItems.length}
                </span>
              </div>
              <button
                type="button"
                onClick={() => { feedback('tap'); setActiveShelf('pinned'); }}
                className="text-xs font-medium text-[var(--primary)] hover:underline whitespace-nowrap"
              >
                View all
              </button>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-3 gap-2 sm:gap-3">
              {pinnedItems.slice(0, 6).map((x) =>
                renderSpecimenCard(x.item, x.folderId, x.rootName)
              )}
            </div>
          </section>
        )}

        {/* Subject Management Strip when viewing a single top-level Subject */}
        {activeShelf !== 'all' && activeShelf !== 'pinned' && (() => {
          const root = folders.find((f) => f.id === activeShelf);
          if (!root) return null;
          const { title, subtitle } = splitLabel(root.name);
          return (
            <div className="flex items-center justify-between gap-2 pb-2 border-b border-[var(--border)]">
              <div className="min-w-0">
                <h3 className="text-[15px] font-bold text-[var(--text)] truncate">{title}</h3>
                {subtitle && <p className="text-xs text-[var(--text-muted)] truncate">{subtitle}</p>}
              </div>
              <div className="flex items-center gap-1 shrink-0" onClick={(e) => e.stopPropagation()}>
                <button
                  type="button"
                  onClick={() => { feedback('tap'); onOpenAddFolder(root.id); }}
                  className="h-8 px-2.5 rounded-lg bg-[var(--surface-card)] hover:bg-[var(--surface-elevated)] border border-[var(--border)] text-xs font-medium text-[var(--text-secondary)] inline-flex items-center gap-1"
                >
                  <Plus className="w-3.5 h-3.5" />
                  Chapter
                </button>
                <button
                  type="button"
                  onClick={() => { feedback('tap'); onOpenRenameFolder(root); }}
                  aria-label="Rename subject"
                  className="w-8 h-8 rounded-lg hover:bg-[var(--surface-elevated)] flex items-center justify-center text-[var(--text-muted)] hover:text-[var(--text)]"
                >
                  <Pencil className="w-3.5 h-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() => {
                    feedback('del');
                    onDeleteFolder(root);
                    setActiveShelf('all');
                  }}
                  aria-label="Delete subject"
                  className="w-8 h-8 rounded-lg hover:bg-[var(--danger-soft)] flex items-center justify-center text-[var(--text-muted)] hover:text-[var(--danger)]"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          );
        })()}

        {/* Editorial Chapter Sections & Responsive Formula Card Grid */}
        {activeShelf !== 'pinned' && (
          chapterSections.length > 0 ? (
            chapterSections.map(({ folder, rootName, depth, formulas }) => {
              const { title, subtitle } = splitLabel(folder.name);
              const isExpanded = q || activeShelf !== 'all' ? true : (folder.open ?? true);
              const isFolderMenuOpen = folderMenuId === folder.id;

              return (
                <section key={folder.id} className="flex flex-col gap-3 min-w-0">
                  <div className="flex items-center justify-between gap-2 pb-1.5 border-b border-[var(--border)]">
                    <button
                      type="button"
                      onClick={() => { feedback('tap'); onToggleFolder(folder.id); }}
                      className="flex items-center gap-2 min-w-0 flex-1 text-left group"
                    >
                      {isExpanded ? (
                        <ChevronDown className="w-4 h-4 text-[var(--text-muted)] shrink-0" />
                      ) : (
                        <ChevronRight className="w-4 h-4 text-[var(--text-muted)] shrink-0" />
                      )}
                      <div className="flex items-baseline gap-2 min-w-0 flex-wrap">
                        <span className="text-[13.5px] font-bold text-[var(--text)] group-hover:text-[var(--primary)] transition-colors truncate">
                          {title}
                        </span>
                        {subtitle && (
                          <span className="text-xs text-[var(--text-muted)] truncate">
                            {subtitle}
                          </span>
                        )}
                        <span className="text-[11px] font-mono-num text-[var(--text-muted)]">
                          {depth > 0 && activeShelf === 'all' ? `${rootName} · ` : ''}
                          {formulas.length}
                        </span>
                      </div>
                    </button>

                    <div className="relative shrink-0" onClick={(e) => e.stopPropagation()}>
                      <button
                        type="button"
                        onClick={() => { feedback('tap'); setFolderMenuId(isFolderMenuOpen ? null : folder.id); }}
                        aria-label={`Manage ${title}`}
                        className="w-7 h-7 rounded-lg flex items-center justify-center text-[var(--text-muted)] hover:text-[var(--text)] hover:bg-[var(--surface-elevated)] transition-colors"
                      >
                        <MoreHorizontal className="w-3.5 h-3.5" />
                      </button>

                      {isFolderMenuOpen && (
                        <div className="absolute right-0 top-8 z-30 min-w-[146px] p-1 rounded-xl bg-[var(--surface-elevated)] border border-[var(--border-strong)] shadow-xl flex flex-col gap-0.5">
                          <button
                            type="button"
                            onClick={() => { setFolderMenuId(null); feedback('tap'); onOpenRenameFolder(folder); }}
                            className="h-8 px-2.5 rounded-lg text-xs font-medium text-[var(--text)] hover:bg-[var(--surface-pressed)] flex items-center gap-2 text-left"
                          >
                            <Pencil className="w-3.5 h-3.5 text-[var(--text-muted)]" />
                            Rename
                          </button>
                          <button
                            type="button"
                            onClick={() => { setFolderMenuId(null); feedback('tap'); onOpenAddFolder(folder.id); }}
                            className="h-8 px-2.5 rounded-lg text-xs font-medium text-[var(--text)] hover:bg-[var(--surface-pressed)] flex items-center gap-2 text-left"
                          >
                            <FolderPlus className="w-3.5 h-3.5 text-[var(--primary)]" />
                            Add Subchapter
                          </button>
                          <button
                            type="button"
                            onClick={() => { setFolderMenuId(null); feedback('del'); onDeleteFolder(folder); }}
                            className="h-8 px-2.5 rounded-lg text-xs font-medium text-[var(--danger)] hover:bg-[var(--danger-soft)] flex items-center gap-2 text-left"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                            Delete
                          </button>
                        </div>
                      )}
                    </div>
                  </div>

                  {isExpanded && (
                    formulas.length > 0 ? (
                      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-3 gap-2 sm:gap-3">
                        {formulas.map((item) => renderSpecimenCard(item, folder.id))}
                      </div>
                    ) : (
                      <div className="py-6 px-4 rounded-2xl border border-dashed border-[var(--border-strong)] flex flex-col sm:flex-row items-center justify-between gap-2 text-xs text-[var(--text-muted)]">
                        <span>No formulas saved in this chapter yet.</span>
                        <button
                          type="button"
                          onClick={() => { feedback('tap'); onNewFormula(); }}
                          className="h-8 px-3 rounded-lg bg-[var(--surface-card)] hover:bg-[var(--surface-elevated)] text-[var(--text)] font-semibold border border-[var(--border)] whitespace-nowrap"
                        >
                          + Save a Formula
                        </button>
                      </div>
                    )
                  )}
                </section>
              );
            })
          ) : (
            <div className="py-16 flex flex-col items-center justify-center gap-2.5 text-center">
              <SearchX className="w-7 h-7 text-[var(--text-muted)] opacity-50" />
              <div className="text-sm font-semibold text-[var(--text)]">No matching formulas</div>
              <p className="text-xs text-[var(--text-muted)] max-w-xs">
                Try searching by variable (like <span className="font-mono-num">θ</span> or <span className="font-mono-num">u</span>), formula name, or Bengali chapter title.
              </p>
              {search && (
                <button
                  type="button"
                  onClick={() => setSearch('')}
                  className="mt-1 h-8 px-3 rounded-lg bg-[var(--surface-card)] border border-[var(--border-strong)] text-xs font-semibold text-[var(--text)]"
                >
                  Clear search
                </button>
              )}
            </div>
          )
        )}
      </div>
    </div>
  );
}
