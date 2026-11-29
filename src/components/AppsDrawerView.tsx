import React, { useMemo, useRef, useState } from 'react';
import {
  Search,
  FolderPlus,
  Star,
  SlidersHorizontal,
  EyeOff,
  Eye,
  Upload,
  RotateCcw,
  Plus,
  Trash2,
  X,
  Folder,
  Play,
} from 'lucide-react';
import {
  AppEntry,
  AppFolder,
  DrawerSortOption,
  LauncherProfile,
} from '../types/launcher';
import { AppIconTile } from './AppIconTile';

interface AppsDrawerViewProps {
  profile: LauncherProfile;
  onLaunchApp: (app: AppEntry) => void;
  onToggleFavorite: (appId: string) => void;
  onToggleHidden: (appId: string) => void;
  onRenameApp: (appId: string, customLabel: string) => void;
  onUploadCustomIcon: (appId: string, file: File) => Promise<void>;
  onRestoreOriginalIcon: (appId: string) => Promise<void>;
  onAddCustomApp: (name: string, packageName: string, launchUrl: string, category: AppEntry['category']) => void;
  onCreateFolder: (name: string) => void;
  onRenameFolder: (folderId: string, name: string) => void;
  onDeleteFolder: (folderId: string) => void;
  onToggleAppInFolder: (folderId: string, appId: string) => void;
  onChangeSort: (sort: DrawerSortOption) => void;
}

type DrawerTab = 'all' | 'favorites' | 'recent' | 'folders' | 'hidden';

export const AppsDrawerView: React.FC<AppsDrawerViewProps> = ({
  profile,
  onLaunchApp,
  onToggleFavorite,
  onToggleHidden,
  onRenameApp,
  onUploadCustomIcon,
  onRestoreOriginalIcon,
  onAddCustomApp,
  onCreateFolder,
  onRenameFolder,
  onDeleteFolder,
  onToggleAppInFolder,
  onChangeSort,
}) => {
  const [tab, setTab] = useState<DrawerTab>('all');
  const [query, setQuery] = useState('');
  const [selectedFolderId, setSelectedFolderId] = useState<string | null>(null);
  const [editingAppId, setEditingAppId] = useState<string | null>(null);
  const [labelDraft, setLabelDraft] = useState('');
  const [showNewFolder, setShowNewFolder] = useState(false);
  const [newFolderName, setNewFolderName] = useState('');
  const [renamingFolderId, setRenamingFolderId] = useState<string | null>(null);
  const [folderNameDraft, setFolderNameDraft] = useState('');
  const [showAddApp, setShowAddApp] = useState(false);
  const [customAppName, setCustomAppName] = useState('');
  const [customAppPkg, setCustomAppPkg] = useState('');
  const [customAppUrl, setCustomAppUrl] = useState('');
  const [customAppCat, setCustomAppCat] = useState<AppEntry['category']>('Streaming');
  const [iconStatusMsg, setIconStatusMsg] = useState<string | null>(null);

  const iconFileRef = useRef<HTMLInputElement | null>(null);

  const editingApp = useMemo(
    () => profile.apps.find((a) => a.id === editingAppId) ?? null,
    [profile.apps, editingAppId]
  );

  const filteredApps = useMemo(() => {
    let list = [...profile.apps];

    if (tab === 'hidden') {
      list = list.filter((a) => a.isHidden);
    } else {
      list = list.filter((a) => !a.isHidden);
    }

    if (tab === 'favorites') {
      list = list.filter((a) => a.isFavorite);
    } else if (tab === 'recent') {
      list = list.filter((a) => a.lastUsedAt).sort((a, b) => (b.lastUsedAt ?? 0) - (a.lastUsedAt ?? 0));
    } else if (tab === 'folders' && selectedFolderId) {
      const folder = profile.folders.find((f) => f.id === selectedFolderId);
      const set = new Set(folder?.appIds ?? []);
      list = list.filter((a) => set.has(a.id));
    }

    if (query.trim()) {
      const q = query.trim().toLowerCase();
      list = list.filter(
        (a) =>
          (a.customLabel || a.name).toLowerCase().includes(q) ||
          a.packageName.toLowerCase().includes(q) ||
          a.category.toLowerCase().includes(q)
      );
    }

    if (tab !== 'recent') {
      if (profile.drawer.sortBy === 'alphabetical') {
        list.sort((a, b) => (a.customLabel || a.name).localeCompare(b.customLabel || b.name));
      } else if (profile.drawer.sortBy === 'recent') {
        list.sort((a, b) => (b.lastUsedAt ?? 0) - (a.lastUsedAt ?? 0));
      } else if (profile.drawer.sortBy === 'category') {
        list.sort((a, b) => a.category.localeCompare(b.category));
      } else {
        const orderIndex = new Map(profile.appOrder.map((id, idx) => [id, idx]));
        list.sort((a, b) => (orderIndex.get(a.id) ?? 999) - (orderIndex.get(b.id) ?? 999));
      }
    }

    return list;
  }, [profile.apps, profile.folders, profile.drawer.sortBy, profile.appOrder, tab, selectedFolderId, query]);

  const gridColsClass =
    profile.drawer.columns === 4
      ? 'grid-cols-2 sm:grid-cols-3 md:grid-cols-4'
      : profile.drawer.columns === 6
      ? 'grid-cols-2 sm:grid-cols-4 md:grid-cols-6'
      : 'grid-cols-2 sm:grid-cols-3 md:grid-cols-5';

  const gapClass =
    profile.drawer.gridSpacing === 'tight'
      ? 'gap-3'
      : profile.drawer.gridSpacing === 'spacious'
      ? 'gap-7'
      : 'gap-5';

  const openCustomize = (app: AppEntry) => {
    setEditingAppId(app.id);
    setLabelDraft(app.customLabel ?? app.name);
    setIconStatusMsg(null);
  };

  const handleIconFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file || !editingApp) return;
    try {
      await onUploadCustomIcon(editingApp.id, file);
      setIconStatusMsg('Custom icon saved locally and persisted.');
    } catch {
      setIconStatusMsg('Failed to read image file.');
    }
    e.target.value = '';
  };

  return (
    <div className="relative z-10 h-full w-full overflow-y-auto px-8 md:px-14 pt-24 pb-12">
      <div className="max-w-6xl mx-auto space-y-6">
        {/* Top Controls Row */}
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div className="flex items-center gap-1 p-1 rounded-xl bg-white/8 border border-white/10 w-fit overflow-x-auto max-w-full">
            {(
              [
                ['all', 'All Apps'],
                ['favorites', 'Favorites'],
                ['recent', 'Recent'],
                ['folders', 'Folders'],
                ['hidden', 'Hidden'],
              ] as [DrawerTab, string][]
            ).map(([id, label]) => (
              <button
                key={id}
                type="button"
                onClick={() => {
                  setTab(id);
                  if (id !== 'folders') setSelectedFolderId(null);
                }}
                className={`tv-focusable px-3.5 py-2 rounded-lg text-xs font-medium whitespace-nowrap shrink-0 cursor-pointer ${
                  tab === id ? 'bg-white text-slate-950' : 'text-slate-300 hover:text-white'
                }`}
              >
                {label}
              </button>
            ))}
          </div>

          <div className="flex flex-wrap items-center gap-3">
            {profile.drawer.showSearchBar && (
              <div className="relative">
                <Search size={15} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
                <input
                  type="text"
                  value={query}
                  onChange={(e) => setQuery(e.target.value)}
                  placeholder="Filter apps..."
                  className="tv-focusable pl-9 pr-3.5 py-2 rounded-xl bg-white/8 border border-white/12 text-xs text-white placeholder:text-slate-400 w-48"
                />
              </div>
            )}

            <select
              value={profile.drawer.sortBy}
              onChange={(e) => onChangeSort(e.target.value as DrawerSortOption)}
              aria-label="Sort apps"
              className="tv-focusable px-3 py-2 rounded-xl bg-[#0D1424] border border-white/12 text-xs text-slate-200 cursor-pointer"
            >
              <option value="custom">Sort: Custom</option>
              <option value="alphabetical">Sort: A–Z</option>
              <option value="recent">Sort: Recently Used</option>
              <option value="category">Sort: Category</option>
            </select>

            <button
              type="button"
              onClick={() => setShowNewFolder((v) => !v)}
              className="tv-focusable inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-white/10 hover:bg-white/18 text-xs font-medium text-white whitespace-nowrap shrink-0 cursor-pointer"
            >
              <FolderPlus size={14} />
              <span>New Folder</span>
            </button>

            <button
              type="button"
              onClick={() => setShowAddApp((v) => !v)}
              className="tv-focusable inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-blue-600 hover:bg-blue-500 text-xs font-medium text-white whitespace-nowrap shrink-0 cursor-pointer"
            >
              <Plus size={14} />
              <span>Add App</span>
            </button>
          </div>
        </div>

        {/* New Folder Form */}
        {showNewFolder && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (!newFolderName.trim()) return;
              onCreateFolder(newFolderName.trim());
              setNewFolderName('');
              setShowNewFolder(false);
              setTab('folders');
            }}
            className="rounded-2xl p-4 flex flex-wrap items-center gap-3 bg-[#0B101B]/85 border border-white/12"
          >
            <input
              type="text"
              value={newFolderName}
              onChange={(e) => setNewFolderName(e.target.value)}
              placeholder="Folder name (e.g. Kids, Sports, Music)"
              className="tv-focusable flex-1 min-w-[220px] px-3.5 py-2 rounded-xl bg-white/5 border border-white/15 text-sm text-white placeholder:text-slate-400"
            />
            <button
              type="submit"
              className="tv-focusable px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-500 text-xs font-medium text-white cursor-pointer"
            >
              Create Folder
            </button>
            <button
              type="button"
              onClick={() => setShowNewFolder(false)}
              className="tv-focusable px-3 py-2 rounded-xl text-xs text-slate-300 hover:bg-white/10 cursor-pointer"
            >
              Cancel
            </button>
          </form>
        )}

        {/* Add Custom App Form */}
        {showAddApp && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (!customAppName.trim()) return;
              onAddCustomApp(
                customAppName.trim(),
                customAppPkg.trim() || `com.custom.${customAppName.toLowerCase().replace(/[^a-z0-9]/g, '')}`,
                customAppUrl.trim(),
                customAppCat
              );
              setCustomAppName('');
              setCustomAppPkg('');
              setCustomAppUrl('');
              setShowAddApp(false);
            }}
            className="rounded-2xl p-5 grid grid-cols-1 md:grid-cols-4 gap-3 bg-[#0B101B]/88 border border-white/12"
          >
            <input
              type="text"
              required
              value={customAppName}
              onChange={(e) => setCustomAppName(e.target.value)}
              placeholder="App Name"
              className="tv-focusable px-3.5 py-2 rounded-xl bg-white/5 border border-white/15 text-xs text-white placeholder:text-slate-400"
            />
            <input
              type="text"
              value={customAppPkg}
              onChange={(e) => setCustomAppPkg(e.target.value)}
              placeholder="Android Package (optional)"
              className="tv-focusable px-3.5 py-2 rounded-xl bg-white/5 border border-white/15 text-xs text-white placeholder:text-slate-400"
            />
            <input
              type="url"
              value={customAppUrl}
              onChange={(e) => setCustomAppUrl(e.target.value)}
              placeholder="Launch URL (https://...)"
              className="tv-focusable px-3.5 py-2 rounded-xl bg-white/5 border border-white/15 text-xs text-white placeholder:text-slate-400"
            />
            <div className="flex items-center gap-2">
              <select
                value={customAppCat}
                onChange={(e) => setCustomAppCat(e.target.value as AppEntry['category'])}
                className="tv-focusable flex-1 px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
              >
                <option value="Streaming">Streaming</option>
                <option value="Media">Media</option>
                <option value="Music">Music</option>
                <option value="Utilities">Utilities</option>
                <option value="Custom">Custom</option>
              </select>
              <button
                type="submit"
                className="tv-focusable px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-500 text-xs font-medium text-white cursor-pointer"
              >
                Add
              </button>
            </div>
          </form>
        )}

        {/* Folders Strip when Folders Tab is Active */}
        {tab === 'folders' && (
          <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-4">
            {profile.folders.map((folder: AppFolder) => {
              const active = selectedFolderId === folder.id;
              return (
                <div
                  key={folder.id}
                  className={`rounded-2xl p-4 border transition-colors ${
                    active
                      ? 'bg-blue-500/15 border-blue-400/50'
                      : 'bg-[#0B101B]/65 border-white/12 hover:border-white/25'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    {renamingFolderId === folder.id ? (
                      <form
                        onSubmit={(e) => {
                          e.preventDefault();
                          if (folderNameDraft.trim()) {
                            onRenameFolder(folder.id, folderNameDraft.trim());
                          }
                          setRenamingFolderId(null);
                        }}
                        className="flex items-center gap-2 flex-1"
                      >
                        <input
                          type="text"
                          autoFocus
                          value={folderNameDraft}
                          onChange={(e) => setFolderNameDraft(e.target.value)}
                          className="tv-focusable flex-1 px-2.5 py-1 rounded-lg bg-white/10 border border-white/20 text-xs text-white"
                        />
                        <button
                          type="submit"
                          className="tv-focusable px-2.5 py-1 rounded-lg bg-blue-600 text-xs text-white cursor-pointer"
                        >
                          Save
                        </button>
                        <button
                          type="button"
                          onClick={() => setRenamingFolderId(null)}
                          className="tv-focusable px-2 py-1 rounded-lg text-xs text-slate-300 hover:bg-white/10 cursor-pointer"
                        >
                          Cancel
                        </button>
                      </form>
                    ) : (
                      <>
                        <button
                          type="button"
                          onClick={() => setSelectedFolderId(active ? null : folder.id)}
                          className="tv-focusable flex items-center gap-2.5 text-left flex-1 rounded-lg p-1 cursor-pointer"
                        >
                          <Folder size={18} className="text-blue-400 shrink-0" />
                          <div className="min-w-0">
                            <div className="text-sm font-semibold text-white truncate">
                              {folder.name}
                            </div>
                            <div className="text-xs text-slate-400">
                              {folder.appIds.length} {folder.appIds.length === 1 ? 'app' : 'apps'}
                            </div>
                          </div>
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setRenamingFolderId(folder.id);
                            setFolderNameDraft(folder.name);
                          }}
                          className="tv-focusable px-2 py-1 rounded-lg text-xs text-slate-300 hover:text-white hover:bg-white/10 cursor-pointer"
                        >
                          Rename
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            if (selectedFolderId === folder.id) setSelectedFolderId(null);
                            onDeleteFolder(folder.id);
                          }}
                          aria-label={`Delete folder ${folder.name}`}
                          className="tv-focusable p-1.5 rounded-lg text-slate-400 hover:text-red-300 hover:bg-red-500/10 cursor-pointer"
                        >
                          <Trash2 size={14} />
                        </button>
                      </>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}

        {/* App Grid */}
        <div
          className={`grid ${gridColsClass} ${gapClass} p-6 rounded-[26px]`}
          style={{
            backgroundColor: `rgba(10, 15, 28, ${profile.drawer.glassOpacity})`,
            backdropFilter: `blur(${profile.drawer.backdropBlur}px) saturate(135%)`,
            WebkitBackdropFilter: `blur(${profile.drawer.backdropBlur}px) saturate(135%)`,
            border: `1px solid rgba(255, 255, 255, ${profile.appearance.borderVisibility})`,
          }}
        >
          {filteredApps.map((app) => (
            <div
              key={app.id}
              className="group relative rounded-2xl p-4 bg-white/[0.03] hover:bg-white/[0.08] border border-white/[0.07] hover:border-white/20 flex flex-col items-center gap-3 transition-all duration-200"
            >
              <button
                type="button"
                onClick={() => onLaunchApp(app)}
                className="tv-focusable flex flex-col items-center gap-2.5 w-full rounded-xl py-1 cursor-pointer"
              >
                <AppIconTile
                  app={app}
                  size={profile.drawer.iconSize}
                  shape={profile.homeLayout.iconShape}
                />
                {profile.drawer.showLabels && (
                  <div className="text-center w-full">
                    <div className="text-sm font-medium text-white truncate">
                      {app.customLabel || app.name}
                    </div>
                    <div className="text-[11px] text-slate-400 truncate mt-0.5">
                      {app.category}
                    </div>
                  </div>
                )}
              </button>

              <div className="flex items-center gap-1.5 w-full justify-center pt-1 border-t border-white/8">
                <button
                  type="button"
                  onClick={() => onToggleFavorite(app.id)}
                  title={app.isFavorite ? 'Remove from Favorites' : 'Pin to Favorites'}
                  className={`tv-focusable p-1.5 rounded-lg cursor-pointer ${
                    app.isFavorite
                      ? 'text-amber-400 bg-amber-400/10'
                      : 'text-slate-400 hover:text-white hover:bg-white/10'
                  }`}
                >
                  <Star size={14} fill={app.isFavorite ? 'currentColor' : 'none'} />
                </button>
                <button
                  type="button"
                  onClick={() => openCustomize(app)}
                  title="Customize icon, label, and folders"
                  className="tv-focusable p-1.5 rounded-lg text-slate-300 hover:text-white hover:bg-white/10 cursor-pointer"
                >
                  <SlidersHorizontal size={14} />
                </button>
                <button
                  type="button"
                  onClick={() => onToggleHidden(app.id)}
                  title={app.isHidden ? 'Unhide app' : 'Hide app'}
                  className="tv-focusable p-1.5 rounded-lg text-slate-400 hover:text-white hover:bg-white/10 cursor-pointer"
                >
                  {app.isHidden ? <Eye size={14} /> : <EyeOff size={14} />}
                </button>
              </div>
            </div>
          ))}

          {filteredApps.length === 0 && (
            <div className="col-span-full py-12 text-center text-sm text-slate-400">
              No applications match the current view.
            </div>
          )}
        </div>

        {/* Honest Platform Note for Browser Preview vs Android TV APK */}
        <p className="text-xs text-slate-400/90 leading-relaxed">
          On Android TV (API 28+), <span className="font-mono text-slate-300">AppDiscoveryRepository.kt</span> queries{' '}
          <span className="font-mono text-slate-300">PackageManager</span> for real installed Leanback and standard applications. In this browser preview, apps launch their supported web destinations and custom icons persist locally in IndexedDB.
        </p>
      </div>

      {/* App Customization Modal (Custom Local Icon Upload, Label, Folders, Restore Original) */}
      {editingApp && (
        <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-md flex items-center justify-center p-6">
          <div className="w-full max-w-lg rounded-3xl bg-[#0B101B] border border-white/15 p-6 space-y-5 shadow-2xl">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-3.5">
                <AppIconTile
                  app={editingApp}
                  size="standard"
                  shape={profile.homeLayout.iconShape}
                />
                <div>
                  <h2 className="text-lg font-semibold text-white">
                    Customize {editingApp.customLabel || editingApp.name}
                  </h2>
                  <p className="text-xs font-mono text-slate-400">{editingApp.packageName}</p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setEditingAppId(null)}
                aria-label="Close customize modal"
                className="tv-focusable p-2 rounded-xl text-slate-400 hover:text-white hover:bg-white/10 cursor-pointer"
              >
                <X size={18} />
              </button>
            </div>

            {/* Custom Local Icon Picker */}
            <div className="space-y-2.5 pt-2 border-t border-white/10">
              <div className="text-xs font-medium text-slate-300">Custom App Icon (Local Storage)</div>
              <input
                ref={iconFileRef}
                type="file"
                accept="image/*"
                onChange={handleIconFileChange}
                className="hidden"
              />
              <div className="flex flex-wrap items-center gap-2.5">
                <button
                  type="button"
                  onClick={() => iconFileRef.current?.click()}
                  className="tv-focusable inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-500 text-xs font-medium text-white cursor-pointer"
                >
                  <Upload size={14} />
                  <span>Choose Local Image</span>
                </button>
                {editingApp.customIconKey && (
                  <button
                    type="button"
                    onClick={async () => {
                      await onRestoreOriginalIcon(editingApp.id);
                      setIconStatusMsg('Original app icon restored.');
                    }}
                    className="tv-focusable inline-flex items-center gap-2 px-3.5 py-2 rounded-xl bg-white/10 hover:bg-white/18 text-xs font-medium text-slate-200 cursor-pointer"
                  >
                    <RotateCcw size={14} />
                    <span>Restore Original</span>
                  </button>
                )}
              </div>
              {iconStatusMsg && (
                <p className="text-xs text-blue-300">{iconStatusMsg}</p>
              )}
            </div>

            {/* Custom Label */}
            <div className="space-y-2">
              <label className="block text-xs font-medium text-slate-300">Display Label</label>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={labelDraft}
                  onChange={(e) => setLabelDraft(e.target.value)}
                  className="tv-focusable flex-1 px-3.5 py-2 rounded-xl bg-white/5 border border-white/15 text-sm text-white"
                />
                <button
                  type="button"
                  onClick={() => onRenameApp(editingApp.id, labelDraft.trim())}
                  className="tv-focusable px-4 py-2 rounded-xl bg-white/12 hover:bg-white/20 text-xs font-medium text-white cursor-pointer"
                >
                  Save Label
                </button>
              </div>
            </div>

            {/* Folder Assignments */}
            {profile.folders.length > 0 && (
              <div className="space-y-2">
                <div className="text-xs font-medium text-slate-300">Folders</div>
                <div className="flex flex-wrap gap-2">
                  {profile.folders.map((folder) => {
                    const included = folder.appIds.includes(editingApp.id);
                    return (
                      <button
                        key={folder.id}
                        type="button"
                        onClick={() => onToggleAppInFolder(folder.id, editingApp.id)}
                        className={`tv-focusable px-3 py-1.5 rounded-xl text-xs font-medium border cursor-pointer ${
                          included
                            ? 'bg-blue-600/25 border-blue-400/60 text-white'
                            : 'bg-white/5 border-white/12 text-slate-300 hover:text-white'
                        }`}
                      >
                        {included ? '✓ ' : '+ '}
                        {folder.name}
                      </button>
                    );
                  })}
                </div>
              </div>
            )}

            <div className="flex items-center justify-between pt-3 border-t border-white/10">
              <button
                type="button"
                onClick={() => {
                  onLaunchApp(editingApp);
                  setEditingAppId(null);
                }}
                className="tv-focusable inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-white/10 hover:bg-white/18 text-xs font-medium text-white cursor-pointer"
              >
                <Play size={14} />
                <span>Launch App</span>
              </button>
              <button
                type="button"
                onClick={() => setEditingAppId(null)}
                className="tv-focusable px-5 py-2 rounded-xl bg-white text-slate-950 text-xs font-semibold cursor-pointer"
              >
                Done
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
