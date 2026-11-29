import React, { useState } from 'react';
import { ExternalLink, Plus, Trash2, Bookmark } from 'lucide-react';
import { AppEntry, ContentAvailability, WatchlistItem } from '../types/launcher';

interface WatchlistViewProps {
  items: WatchlistItem[];
  apps: AppEntry[];
  glassOpacity: number;
  borderOpacity: number;
  onAddItem: (item: Omit<WatchlistItem, 'id' | 'addedAt'>) => void;
  onRemoveItem: (id: string) => void;
  onOpenItem: (item: WatchlistItem) => void;
}

const AVAILABILITY_LABELS: Record<ContentAvailability, string> = {
  included: 'Included',
  rent: 'Rent',
  buy: 'Buy',
  unknown: 'Availability Unknown',
};

export const WatchlistView: React.FC<WatchlistViewProps> = ({
  items,
  apps,
  glassOpacity,
  borderOpacity,
  onAddItem,
  onRemoveItem,
  onOpenItem,
}) => {
  const [showAdd, setShowAdd] = useState(false);
  const [title, setTitle] = useState('');
  const [mediaType, setMediaType] = useState<WatchlistItem['mediaType']>('Movie');
  const [appId, setAppId] = useState(apps[0]?.id ?? '');
  const [deepLinkUrl, setDeepLinkUrl] = useState('');
  const [availability, setAvailability] = useState<ContentAvailability>('unknown');
  const [year, setYear] = useState('');
  const [notes, setNotes] = useState('');

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) return;
    const chosenApp = apps.find((a) => a.id === appId);
    onAddItem({
      title: title.trim(),
      mediaType,
      appId: chosenApp?.id ?? '',
      appName: chosenApp ? chosenApp.customLabel || chosenApp.name : 'Custom Source',
      deepLinkUrl: deepLinkUrl.trim() || chosenApp?.launchUrl || undefined,
      availability,
      year: year.trim() || undefined,
      notes: notes.trim() || undefined,
    });
    setTitle('');
    setDeepLinkUrl('');
    setYear('');
    setNotes('');
    setAvailability('unknown');
    setShowAdd(false);
  };

  return (
    <div className="relative z-10 h-full w-full overflow-y-auto px-8 md:px-14 pt-24 pb-12">
      <div className="max-w-6xl mx-auto space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
          <div>
            <h1 className="text-2xl md:text-3xl font-semibold text-white tracking-tight">
              Watchlist
            </h1>
            <p className="text-sm text-slate-300/80 mt-1 max-w-2xl">
              User-managed titles saved for quick launching in their original apps. Availability is shown only as entered or provided by a supported app integration.
            </p>
          </div>
          <button
            type="button"
            onClick={() => setShowAdd((v) => !v)}
            className="tv-focusable inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-500 text-white text-sm font-medium whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Plus size={16} />
            <span>{showAdd ? 'Cancel' : 'Add Title'}</span>
          </button>
        </div>

        {showAdd && (
          <form
            onSubmit={handleSubmit}
            className="rounded-2xl p-6 space-y-4"
            style={{
              backgroundColor: `rgba(11, 16, 28, ${Math.min(0.85, glassOpacity + 0.25)})`,
              backdropFilter: 'blur(24px)',
              border: `1px solid rgba(255, 255, 255, ${borderOpacity})`,
            }}
          >
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              <label className="block space-y-1.5">
                <span className="text-xs text-slate-300">Title</span>
                <input
                  type="text"
                  required
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="Enter movie or series title"
                  className="tv-focusable w-full px-3.5 py-2.5 rounded-xl bg-white/5 border border-white/15 text-sm text-white placeholder:text-slate-400"
                />
              </label>

              <label className="block space-y-1.5">
                <span className="text-xs text-slate-300">Type</span>
                <select
                  value={mediaType}
                  onChange={(e) => setMediaType(e.target.value as WatchlistItem['mediaType'])}
                  className="tv-focusable w-full px-3.5 py-2.5 rounded-xl bg-[#0D1424] border border-white/15 text-sm text-white"
                >
                  <option value="Movie">Movie</option>
                  <option value="Series">Series</option>
                  <option value="Documentary">Documentary</option>
                  <option value="Live">Live</option>
                </select>
              </label>

              <label className="block space-y-1.5">
                <span className="text-xs text-slate-300">Original Application</span>
                <select
                  value={appId}
                  onChange={(e) => setAppId(e.target.value)}
                  className="tv-focusable w-full px-3.5 py-2.5 rounded-xl bg-[#0D1424] border border-white/15 text-sm text-white"
                >
                  {apps.map((app) => (
                    <option key={app.id} value={app.id}>
                      {app.customLabel || app.name}
                    </option>
                  ))}
                </select>
              </label>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              <label className="block space-y-1.5">
                <span className="text-xs text-slate-300">Supported Content URL / Deep Link (Optional)</span>
                <input
                  type="url"
                  value={deepLinkUrl}
                  onChange={(e) => setDeepLinkUrl(e.target.value)}
                  placeholder="https://..."
                  className="tv-focusable w-full px-3.5 py-2.5 rounded-xl bg-white/5 border border-white/15 text-sm text-white placeholder:text-slate-400"
                />
              </label>

              <label className="block space-y-1.5">
                <span className="text-xs text-slate-300">Availability Status</span>
                <select
                  value={availability}
                  onChange={(e) => setAvailability(e.target.value as ContentAvailability)}
                  className="tv-focusable w-full px-3.5 py-2.5 rounded-xl bg-[#0D1424] border border-white/15 text-sm text-white"
                >
                  <option value="unknown">Unknown (Do not guess)</option>
                  <option value="included">Included in Library / Subscription</option>
                  <option value="rent">Rent</option>
                  <option value="buy">Buy</option>
                </select>
              </label>

              <label className="block space-y-1.5">
                <span className="text-xs text-slate-300">Year / Note (Optional)</span>
                <input
                  type="text"
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder="e.g. 2024 · Season 2"
                  className="tv-focusable w-full px-3.5 py-2.5 rounded-xl bg-white/5 border border-white/15 text-sm text-white placeholder:text-slate-400"
                />
              </label>
            </div>

            <div className="flex justify-end gap-3 pt-1">
              <button
                type="button"
                onClick={() => setShowAdd(false)}
                className="tv-focusable px-4 py-2 rounded-xl text-sm text-slate-300 hover:bg-white/10 cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="tv-focusable px-5 py-2 rounded-xl bg-blue-600 hover:bg-blue-500 text-white text-sm font-medium cursor-pointer"
              >
                Save to Watchlist
              </button>
            </div>
          </form>
        )}

        {items.length === 0 ? (
          <div
            className="rounded-2xl p-12 text-center"
            style={{
              backgroundColor: `rgba(11, 16, 28, ${glassOpacity})`,
              backdropFilter: 'blur(20px)',
              border: `1px solid rgba(255, 255, 255, ${borderOpacity})`,
            }}
          >
            <Bookmark size={28} className="mx-auto text-slate-400 mb-3" />
            <p className="text-base font-medium text-white">Your watchlist is empty</p>
            <p className="text-sm text-slate-400 mt-1">
              Add movies, shows, or local Plex/Jellyfin titles you want to open quickly from your TV.
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
            {items.map((item) => (
              <div
                key={item.id}
                className="rounded-2xl p-5 flex flex-col justify-between gap-4 transition-transform duration-200 hover:-translate-y-0.5"
                style={{
                  backgroundColor: `rgba(11, 16, 28, ${Math.min(0.82, glassOpacity + 0.16)})`,
                  backdropFilter: 'blur(24px)',
                  border: `1px solid rgba(255, 255, 255, ${borderOpacity})`,
                }}
              >
                <div>
                  <h2 className="text-base font-semibold text-white leading-snug">
                    {item.title}
                  </h2>
                  <div className="mt-1.5 flex flex-wrap items-center gap-2 text-xs text-slate-400">
                    <span>{item.mediaType}</span>
                    <span aria-hidden="true">·</span>
                    <span>{item.appName}</span>
                    <span aria-hidden="true">·</span>
                    <span className="text-slate-300">{AVAILABILITY_LABELS[item.availability]}</span>
                  </div>
                  {item.notes && (
                    <p className="mt-2.5 text-xs text-slate-300/80 leading-relaxed">
                      {item.notes}
                    </p>
                  )}
                </div>

                <div className="flex items-center justify-between pt-3 border-t border-white/10">
                  <button
                    type="button"
                    onClick={() => onOpenItem(item)}
                    className="tv-focusable inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-white/10 hover:bg-white/20 text-xs font-medium text-white cursor-pointer"
                  >
                    <ExternalLink size={14} />
                    <span>Open in {item.appName}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => onRemoveItem(item.id)}
                    aria-label={`Remove ${item.title}`}
                    className="tv-focusable p-2 rounded-xl text-slate-400 hover:text-red-300 hover:bg-red-500/10 cursor-pointer"
                  >
                    <Trash2 size={15} />
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
