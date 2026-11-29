import React, { useMemo, useState } from 'react';
import { Search, X, Mic, Trash2, Delete, ExternalLink, Clock } from 'lucide-react';
import { AppEntry, LauncherProfile, WallpaperItem, WatchlistItem } from '../types/launcher';
import { AppIconTile } from './AppIconTile';

interface SearchModalProps {
  open: boolean;
  profile: LauncherProfile;
  wallpapers: WallpaperItem[];
  onClose: () => void;
  onLaunchApp: (app: AppEntry) => void;
  onOpenWatchlistItem: (item: WatchlistItem) => void;
  onApplyWallpaper: (wallpaperId: string) => void;
  onSaveHistory: (query: string) => void;
  onClearHistory: () => void;
  onTriggerVoice: () => void;
}

const TV_KEYS = [
  'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', 'J',
  'K', 'L', 'M', 'N', 'O', 'P', 'Q', 'R', 'S', 'T',
  'U', 'V', 'W', 'X', 'Y', 'Z', '0', '1', '2', '3',
  '4', '5', '6', '7', '8', '9',
];

const AVAILABILITY_TEXT: Record<WatchlistItem['availability'], string> = {
  included: 'Included',
  rent: 'Rent',
  buy: 'Buy',
  unknown: 'Availability Unknown',
};

export const SearchModal: React.FC<SearchModalProps> = ({
  open,
  profile,
  wallpapers,
  onClose,
  onLaunchApp,
  onOpenWatchlistItem,
  onApplyWallpaper,
  onSaveHistory,
  onClearHistory,
  onTriggerVoice,
}) => {
  const [query, setQuery] = useState('');

  const trimmed = query.trim().toLowerCase();

  const matchedApps = useMemo(() => {
    if (!trimmed) return profile.apps.filter((a) => !a.isHidden).slice(0, 6);
    return profile.apps.filter(
      (a) =>
        !a.isHidden &&
        ((a.customLabel || a.name).toLowerCase().includes(trimmed) ||
          a.category.toLowerCase().includes(trimmed) ||
          a.packageName.toLowerCase().includes(trimmed))
    );
  }, [profile.apps, trimmed]);

  const matchedWatchlist = useMemo(() => {
    if (!trimmed) return profile.watchlist.slice(0, 4);
    return profile.watchlist.filter(
      (w) =>
        w.title.toLowerCase().includes(trimmed) ||
        w.appName.toLowerCase().includes(trimmed) ||
        w.mediaType.toLowerCase().includes(trimmed)
    );
  }, [profile.watchlist, trimmed]);

  const matchedWallpapers = useMemo(() => {
    if (!trimmed) return [];
    return wallpapers.filter(
      (w) =>
        w.title.toLowerCase().includes(trimmed) || w.category.toLowerCase().includes(trimmed)
    );
  }, [wallpapers, trimmed]);

  if (!open) return null;

  const commitQuery = () => {
    if (query.trim() && profile.search.saveHistory) {
      onSaveHistory(query.trim());
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-[#05070C]/85 backdrop-blur-2xl overflow-y-auto px-6 md:px-14 py-10"
      role="dialog"
      aria-modal="true"
      aria-label="Launcher Search"
    >
      <div className="max-w-5xl mx-auto space-y-6">
        {/* Search Bar */}
        <div className="flex items-center gap-3">
          <div className="relative flex-1">
            <Search size={18} className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              autoFocus
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') commitQuery();
              }}
              placeholder="Search installed apps, saved watchlist titles, or wallpapers..."
              className="tv-focusable w-full pl-12 pr-12 py-3.5 rounded-2xl bg-white/8 border border-white/15 text-base text-white placeholder:text-slate-400"
            />
            {query && (
              <button
                type="button"
                onClick={() => setQuery('')}
                aria-label="Clear query"
                className="tv-focusable absolute right-3 top-1/2 -translate-y-1/2 p-1.5 rounded-lg text-slate-400 hover:text-white cursor-pointer"
              >
                <X size={16} />
              </button>
            )}
          </div>

          <button
            type="button"
            onClick={() => {
              onClose();
              onTriggerVoice();
            }}
            aria-label="Voice search"
            className="tv-focusable p-3.5 rounded-2xl bg-white/10 hover:bg-white/20 text-white cursor-pointer"
          >
            <Mic size={18} />
          </button>

          <button
            type="button"
            onClick={onClose}
            aria-label="Close search"
            className="tv-focusable p-3.5 rounded-2xl bg-white/10 hover:bg-white/20 text-white cursor-pointer"
          >
            <X size={18} />
          </button>
        </div>

        {/* Search History */}
        {profile.search.showSuggestions && profile.search.history.length > 0 && (
          <div className="flex items-center justify-between gap-4 flex-wrap">
            <div className="flex items-center gap-2 flex-wrap">
              <Clock size={14} className="text-slate-400" />
              {profile.search.history.map((term) => (
                <button
                  key={term}
                  type="button"
                  onClick={() => setQuery(term)}
                  className="tv-focusable px-3 py-1.5 rounded-xl bg-white/6 hover:bg-white/14 border border-white/10 text-xs text-slate-200 cursor-pointer"
                >
                  {term}
                </button>
              ))}
            </div>
            <button
              type="button"
              onClick={onClearHistory}
              className="tv-focusable inline-flex items-center gap-1.5 text-xs text-slate-400 hover:text-white px-2.5 py-1 rounded-lg cursor-pointer"
            >
              <Trash2 size={13} />
              <span>Clear History</span>
            </button>
          </div>
        )}

        {/* Remote-Friendly On-Screen Keyboard */}
        {profile.search.onScreenKeyboard && (
          <div className="rounded-2xl p-4 bg-white/[0.04] border border-white/10 space-y-2.5">
            <div className="grid grid-cols-9 sm:grid-cols-12 gap-1.5">
              {TV_KEYS.map((char) => (
                <button
                  key={char}
                  type="button"
                  onClick={() => setQuery((q) => q + char.toLowerCase())}
                  className="tv-focusable h-10 rounded-xl bg-white/6 hover:bg-white/18 text-sm font-medium text-white cursor-pointer"
                >
                  {char}
                </button>
              ))}
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => setQuery((q) => q + ' ')}
                className="tv-focusable flex-1 h-10 rounded-xl bg-white/6 hover:bg-white/18 text-xs font-medium text-slate-200 cursor-pointer"
              >
                Space
              </button>
              <button
                type="button"
                onClick={() => setQuery((q) => q.slice(0, -1))}
                className="tv-focusable px-5 h-10 rounded-xl bg-white/6 hover:bg-white/18 text-xs font-medium text-slate-200 inline-flex items-center gap-1.5 cursor-pointer"
              >
                <Delete size={14} />
                <span>Backspace</span>
              </button>
            </div>
          </div>
        )}

        {/* Results Grid */}
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* App Results */}
          <div className="space-y-3">
            <h3 className="text-xs font-medium text-slate-400">
              Applications ({matchedApps.length})
            </h3>
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-3">
              {matchedApps.map((app) => (
                <button
                  key={app.id}
                  type="button"
                  onClick={() => {
                    commitQuery();
                    onLaunchApp(app);
                    onClose();
                  }}
                  className="tv-focusable rounded-2xl p-3.5 bg-white/[0.05] hover:bg-white/[0.12] border border-white/10 flex flex-col items-center gap-2 cursor-pointer"
                >
                  <AppIconTile app={app} size="compact" shape={profile.homeLayout.iconShape} />
                  <span className="text-xs font-medium text-white truncate max-w-full">
                    {app.customLabel || app.name}
                  </span>
                </button>
              ))}
              {matchedApps.length === 0 && (
                <p className="col-span-full text-xs text-slate-400 py-4">
                  No matching installed apps.
                </p>
              )}
            </div>
          </div>

          {/* Watchlist & Wallpaper Results */}
          <div className="space-y-5">
            <div className="space-y-3">
              <h3 className="text-xs font-medium text-slate-400">
                Saved Watchlist Integrations ({matchedWatchlist.length})
              </h3>
              <div className="space-y-2.5">
                {matchedWatchlist.map((item) => (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => {
                      commitQuery();
                      onOpenWatchlistItem(item);
                      onClose();
                    }}
                    className="tv-focusable w-full rounded-2xl p-3.5 bg-white/[0.05] hover:bg-white/[0.12] border border-white/10 flex items-center justify-between gap-3 text-left cursor-pointer"
                  >
                    <div className="min-w-0">
                      <div className="text-sm font-medium text-white truncate">{item.title}</div>
                      <div className="text-xs text-slate-400 mt-0.5">
                        {item.appName} · {item.mediaType} · {AVAILABILITY_TEXT[item.availability]}
                      </div>
                    </div>
                    <ExternalLink size={15} className="text-slate-400 shrink-0" />
                  </button>
                ))}
                {matchedWatchlist.length === 0 && (
                  <p className="text-xs text-slate-400 py-2">
                    No saved watchlist titles match. Streaming catalogs are never fabricated without supported app integrations.
                  </p>
                )}
              </div>
            </div>

            {matchedWallpapers.length > 0 && (
              <div className="space-y-3">
                <h3 className="text-xs font-medium text-slate-400">
                  Wallpapers ({matchedWallpapers.length})
                </h3>
                <div className="space-y-2">
                  {matchedWallpapers.map((wp) => (
                    <button
                      key={wp.id}
                      type="button"
                      onClick={() => {
                        onApplyWallpaper(wp.id);
                        onClose();
                      }}
                      className="tv-focusable w-full rounded-xl p-3 bg-white/[0.05] hover:bg-white/[0.12] border border-white/10 text-left text-xs text-white cursor-pointer"
                    >
                      Apply Wallpaper: {wp.title} ({wp.category})
                    </button>
                  ))}
                </div>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
