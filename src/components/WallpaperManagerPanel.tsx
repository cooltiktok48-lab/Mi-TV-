import React, { useEffect, useRef, useState } from 'react';
import {
  Upload,
  ChevronLeft,
  ChevronRight,
  Heart,
  Trash2,
  Monitor,
  Layers,
  Shuffle,
  Check,
} from 'lucide-react';
import {
  DepthSettings,
  RotationInterval,
  WallpaperCategory,
  WallpaperItem,
  WallpaperScaleMode,
  WallpaperSettings,
  WallpaperTransition,
} from '../types/launcher';
import { loadLocalMediaBlob } from '../services/storage';

interface WallpaperManagerPanelProps {
  wallpapers: WallpaperItem[];
  wallpaperSettings: WallpaperSettings;
  depthSettings: DepthSettings;
  onApplyWallpaper: (id: string) => void;
  onNextWallpaper: () => void;
  onPrevWallpaper: () => void;
  onToggleFavorite: (id: string) => void;
  onUploadLocalWallpapers: (files: FileList, category: WallpaperCategory) => Promise<void>;
  onDeleteLocalWallpaper: (id: string) => Promise<void>;
  onUpdateWallpaperSettings: (patch: Partial<WallpaperSettings>) => void;
  onUpdateDepthSettings: (patch: Partial<DepthSettings>) => void;
  onEnterScreensaver: () => void;
}

const CATEGORIES: { id: WallpaperCategory; label: string }[] = [
  { id: 'cinema', label: 'Movie & Cinema' },
  { id: 'family', label: 'Family Photos' },
  { id: 'festival', label: 'Festival & Culture' },
  { id: 'music', label: 'Music & Vinyl' },
  { id: 'custom', label: 'Custom Local' },
];

const WallpaperThumb: React.FC<{ wp: WallpaperItem }> = ({ wp }) => {
  const [src, setSrc] = useState(wp.src);
  useEffect(() => {
    let active = true;
    let url: string | null = null;
    if (wp.isLocal && wp.localKey) {
      loadLocalMediaBlob(wp.localKey).then((blob) => {
        if (active && blob) {
          url = URL.createObjectURL(blob);
          setSrc(url);
        }
      });
    } else {
      setSrc(wp.src);
    }
    return () => {
      active = false;
      if (url) URL.revokeObjectURL(url);
    };
  }, [wp.id, wp.src, wp.isLocal, wp.localKey]);

  if (!src) {
    return <div className="w-full h-full bg-slate-900" />;
  }

  return (
    <img
      src={src}
      alt={wp.title}
      referrerPolicy="no-referrer"
      className="w-full h-full object-cover"
    />
  );
};

export const WallpaperManagerPanel: React.FC<WallpaperManagerPanelProps> = ({
  wallpapers,
  wallpaperSettings,
  depthSettings,
  onApplyWallpaper,
  onNextWallpaper,
  onPrevWallpaper,
  onToggleFavorite,
  onUploadLocalWallpapers,
  onDeleteLocalWallpaper,
  onUpdateWallpaperSettings,
  onUpdateDepthSettings,
  onEnterScreensaver,
}) => {
  const [filterCat, setFilterCat] = useState<WallpaperCategory | 'all' | 'favorites'>('all');
  const [uploadCategory, setUploadCategory] = useState<WallpaperCategory>('family');
  const [uploadStatus, setUploadStatus] = useState<string | null>(null);
  const fileRef = useRef<HTMLInputElement | null>(null);

  const visibleWallpapers = wallpapers.filter((wp) => {
    if (filterCat === 'all') return true;
    if (filterCat === 'favorites') return wp.favorite;
    return wp.category === filterCat;
  });

  const toggleRotationCategory = (cat: WallpaperCategory) => {
    const exists = wallpaperSettings.rotationCategories.includes(cat);
    const next = exists
      ? wallpaperSettings.rotationCategories.filter((c) => c !== cat)
      : [...wallpaperSettings.rotationCategories, cat];
    if (next.length === 0) return; // keep at least one category
    onUpdateWallpaperSettings({ rotationCategories: next });
  };

  return (
    <div className="space-y-8">
      {/* Quick Actions & Local Storage Upload */}
      <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="text-base font-semibold text-white">Local Wallpaper Library</h3>
            <p className="text-xs text-slate-400 mt-0.5">
              Personal photos stay strictly in local device storage and are never uploaded to any external server.
            </p>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onPrevWallpaper}
              className="tv-focusable inline-flex items-center gap-1 px-3 py-2 rounded-xl bg-white/8 hover:bg-white/16 text-xs text-white cursor-pointer"
            >
              <ChevronLeft size={14} />
              <span>Previous</span>
            </button>
            <button
              type="button"
              onClick={onNextWallpaper}
              className="tv-focusable inline-flex items-center gap-1 px-3 py-2 rounded-xl bg-white/8 hover:bg-white/16 text-xs text-white cursor-pointer"
            >
              <span>Next</span>
              <ChevronRight size={14} />
            </button>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-3 pt-1">
          <select
            value={uploadCategory}
            onChange={(e) => setUploadCategory(e.target.value as WallpaperCategory)}
            aria-label="Target collection for local upload"
            className="tv-focusable px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
          >
            {CATEGORIES.map((c) => (
              <option key={c.id} value={c.id}>
                Add to: {c.label}
              </option>
            ))}
          </select>

          <input
            ref={fileRef}
            type="file"
            accept="image/*"
            multiple
            onChange={async (e) => {
              if (!e.target.files?.length) return;
              try {
                await onUploadLocalWallpapers(e.target.files, uploadCategory);
                setUploadStatus(`Added ${e.target.files.length} local image(s) to ${uploadCategory}.`);
              } catch {
                setUploadStatus('Failed to import selected local image.');
              }
              e.target.value = '';
            }}
            className="hidden"
          />

          <button
            type="button"
            onClick={() => fileRef.current?.click()}
            className="tv-focusable inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-500 text-xs font-medium text-white cursor-pointer"
          >
            <Upload size={14} />
            <span>Import Local Images</span>
          </button>

          <button
            type="button"
            onClick={onEnterScreensaver}
            className="tv-focusable inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-white/10 hover:bg-white/18 text-xs font-medium text-white cursor-pointer"
          >
            <Monitor size={14} />
            <span>Preview Idle Screensaver</span>
          </button>
        </div>
        {uploadStatus && <p className="text-xs text-blue-300">{uploadStatus}</p>}
      </div>

      {/* Category Filters */}
      <div className="space-y-4">
        <div className="flex items-center gap-1.5 flex-wrap">
          <button
            type="button"
            onClick={() => setFilterCat('all')}
            className={`tv-focusable px-3 py-1.5 rounded-lg text-xs font-medium cursor-pointer ${
              filterCat === 'all' ? 'bg-white text-slate-950' : 'bg-white/6 text-slate-300 hover:text-white'
            }`}
          >
            All ({wallpapers.length})
          </button>
          <button
            type="button"
            onClick={() => setFilterCat('favorites')}
            className={`tv-focusable px-3 py-1.5 rounded-lg text-xs font-medium cursor-pointer ${
              filterCat === 'favorites' ? 'bg-white text-slate-950' : 'bg-white/6 text-slate-300 hover:text-white'
            }`}
          >
            Favorites
          </button>
          {CATEGORIES.map((c) => (
            <button
              key={c.id}
              type="button"
              onClick={() => setFilterCat(c.id)}
              className={`tv-focusable px-3 py-1.5 rounded-lg text-xs font-medium cursor-pointer ${
                filterCat === c.id ? 'bg-white text-slate-950' : 'bg-white/6 text-slate-300 hover:text-white'
              }`}
            >
              {c.label}
            </button>
          ))}
        </div>

        {/* Wallpaper Grid */}
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {visibleWallpapers.map((wp) => {
            const active = wp.id === wallpaperSettings.activeWallpaperId;
            return (
              <div
                key={wp.id}
                className={`rounded-2xl overflow-hidden border transition-all ${
                  active ? 'border-blue-400 ring-1 ring-blue-400/50' : 'border-white/12'
                } bg-[#0A0F1C]`}
              >
                <div className="relative aspect-video bg-slate-900 overflow-hidden">
                  <WallpaperThumb wp={wp} />
                  {active && (
                    <div className="absolute top-2.5 left-2.5 inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-blue-600/90 text-[11px] font-medium text-white">
                      <Check size={12} />
                      <span>Applied</span>
                    </div>
                  )}
                </div>
                <div className="p-3.5 flex items-center justify-between gap-2">
                  <div className="min-w-0">
                    <div className="text-sm font-medium text-white truncate">{wp.title}</div>
                    <div className="text-[11px] text-slate-400 capitalize">
                      {wp.category} {wp.isLocal ? '· Local Storage' : ''}
                    </div>
                  </div>
                  <div className="flex items-center gap-1 shrink-0">
                    <button
                      type="button"
                      onClick={() => onToggleFavorite(wp.id)}
                      aria-label={`Favorite ${wp.title}`}
                      className={`tv-focusable p-1.5 rounded-lg cursor-pointer ${
                        wp.favorite ? 'text-rose-400 bg-rose-500/12' : 'text-slate-400 hover:text-white hover:bg-white/10'
                      }`}
                    >
                      <Heart size={14} fill={wp.favorite ? 'currentColor' : 'none'} />
                    </button>
                    {wp.isLocal && (
                      <button
                        type="button"
                        onClick={() => void onDeleteLocalWallpaper(wp.id)}
                        aria-label={`Delete ${wp.title}`}
                        className="tv-focusable p-1.5 rounded-lg text-slate-400 hover:text-red-300 hover:bg-red-500/10 cursor-pointer"
                      >
                        <Trash2 size={14} />
                      </button>
                    )}
                    {!active && (
                      <button
                        type="button"
                        onClick={() => onApplyWallpaper(wp.id)}
                        className="tv-focusable px-3 py-1.5 rounded-lg bg-white/12 hover:bg-white/22 text-xs font-medium text-white cursor-pointer"
                      >
                        Apply
                      </button>
                    )}
                  </div>
                </div>
              </div>
            );
          })}
          {visibleWallpapers.length === 0 && (
            <div className="col-span-full py-8 text-center text-xs text-slate-400">
              No wallpapers in this collection yet. Use Import Local Images to add photos from your device.
            </div>
          )}
        </div>
      </div>

      {/* Automatic Daily Rotation & Balanced Collections */}
      <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-4">
        <div className="flex items-center gap-2">
          <Shuffle size={16} className="text-blue-400" />
          <h3 className="text-sm font-semibold text-white">Automatic Balanced Rotation</h3>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <label className="block space-y-1.5">
            <span className="text-xs text-slate-300">Rotation Schedule</span>
            <select
              value={wallpaperSettings.rotationInterval}
              onChange={(e) =>
                onUpdateWallpaperSettings({ rotationInterval: e.target.value as RotationInterval })
              }
              className="tv-focusable w-full px-3.5 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
            >
              <option value="daily">Once per day (Default)</option>
              <option value="12h">Every 12 hours</option>
              <option value="6h">Every 6 hours</option>
              <option value="manual">Manual only</option>
            </select>
          </label>

          <label className="block space-y-1.5">
            <span className="text-xs text-slate-300">Idle Wallpaper-Only Screensaver Timeout</span>
            <select
              value={wallpaperSettings.screensaverTimeoutSec}
              onChange={(e) =>
                onUpdateWallpaperSettings({ screensaverTimeoutSec: Number(e.target.value) })
              }
              className="tv-focusable w-full px-3.5 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
            >
              <option value={0}>Disabled</option>
              <option value={15}>15 seconds (Quick Preview)</option>
              <option value={60}>1 minute</option>
              <option value={180}>3 minutes (Default)</option>
              <option value={300}>5 minutes</option>
              <option value={600}>10 minutes</option>
            </select>
          </label>
        </div>

        <div className="space-y-2">
          <span className="text-xs text-slate-300">Participating Collections (Balanced Rotation)</span>
          <div className="flex flex-wrap gap-2">
            {CATEGORIES.map((c) => {
              const selected = wallpaperSettings.rotationCategories.includes(c.id);
              return (
                <button
                  key={c.id}
                  type="button"
                  onClick={() => toggleRotationCategory(c.id)}
                  className={`tv-focusable px-3 py-1.5 rounded-xl text-xs font-medium border cursor-pointer ${
                    selected
                      ? 'bg-blue-600/25 border-blue-400/60 text-white'
                      : 'bg-white/5 border-white/12 text-slate-400 hover:text-white'
                  }`}
                >
                  {selected ? '✓ ' : '+ '}
                  {c.label}
                </button>
              );
            })}
          </div>
        </div>
      </div>

      {/* Stable 2.5D Depth Engine & Display Tuning */}
      <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-4">
        <div className="flex items-center justify-between gap-4">
          <div className="flex items-center gap-2">
            <Layers size={16} className="text-blue-400" />
            <div>
              <h3 className="text-sm font-semibold text-white">Stable 2.5D Depth &amp; Parallax</h3>
              <p className="text-[11px] text-slate-400">
                Restrained layered parallax approximation when no hardware depth map is present — never shakes or obstructs subjects.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => onUpdateDepthSettings({ enabled: !depthSettings.enabled })}
            className={`tv-focusable px-3.5 py-1.5 rounded-xl text-xs font-medium cursor-pointer ${
              depthSettings.enabled ? 'bg-blue-600 text-white' : 'bg-white/10 text-slate-300'
            }`}
          >
            {depthSettings.enabled ? 'Enabled' : 'Disabled'}
          </button>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
          <label className="block space-y-1.5">
            <div className="flex justify-between text-xs text-slate-300">
              <span>Depth Parallax Intensity</span>
              <span className="font-mono tabular-nums">{depthSettings.intensity}%</span>
            </div>
            <input
              type="range"
              min={0}
              max={100}
              value={depthSettings.intensity}
              disabled={!depthSettings.enabled}
              onChange={(e) => onUpdateDepthSettings({ intensity: Number(e.target.value) })}
              className="w-full accent-blue-400 cursor-pointer"
            />
          </label>

          <label className="block space-y-1.5">
            <div className="flex justify-between text-xs text-slate-300">
              <span>Wallpaper Blur</span>
              <span className="font-mono tabular-nums">{wallpaperSettings.blurPx}px</span>
            </div>
            <input
              type="range"
              min={0}
              max={20}
              value={wallpaperSettings.blurPx}
              onChange={(e) => onUpdateWallpaperSettings({ blurPx: Number(e.target.value) })}
              className="w-full accent-blue-400 cursor-pointer"
            />
          </label>

          <label className="block space-y-1.5">
            <div className="flex justify-between text-xs text-slate-300">
              <span>Vertical Focal Framing</span>
              <span className="font-mono tabular-nums">{wallpaperSettings.focalOffsetY}%</span>
            </div>
            <input
              type="range"
              min={-20}
              max={20}
              value={wallpaperSettings.focalOffsetY}
              onChange={(e) => onUpdateWallpaperSettings({ focalOffsetY: Number(e.target.value) })}
              className="w-full accent-blue-400 cursor-pointer"
            />
          </label>

          <label className="block space-y-1.5">
            <span className="text-xs text-slate-300">Scaling &amp; Transition</span>
            <div className="grid grid-cols-2 gap-2">
              <select
                value={wallpaperSettings.scaleMode}
                onChange={(e) =>
                  onUpdateWallpaperSettings({ scaleMode: e.target.value as WallpaperScaleMode })
                }
                className="tv-focusable px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
              >
                <option value="cover">Fill Screen</option>
                <option value="cinematic-crop">Cinematic 1.12x</option>
                <option value="contain">Fit Entire Image</option>
              </select>
              <select
                value={wallpaperSettings.transitionStyle}
                onChange={(e) =>
                  onUpdateWallpaperSettings({
                    transitionStyle: e.target.value as WallpaperTransition,
                  })
                }
                className="tv-focusable px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
              >
                <option value="crossfade">Crossfade</option>
                <option value="dissolve">Slow Dissolve</option>
                <option value="depth-shift">Depth Shift</option>
              </select>
            </div>
          </label>
        </div>

        <div className="flex flex-wrap gap-3 pt-1">
          <button
            type="button"
            onClick={() =>
              onUpdateDepthSettings({ foregroundSeparation: !depthSettings.foregroundSeparation })
            }
            className={`tv-focusable px-3.5 py-2 rounded-xl text-xs border cursor-pointer ${
              depthSettings.foregroundSeparation
                ? 'bg-blue-600/20 border-blue-400/50 text-white'
                : 'bg-white/5 border-white/12 text-slate-300'
            }`}
          >
            Foreground Vignette Separation: {depthSettings.foregroundSeparation ? 'On' : 'Off'}
          </button>
          <button
            type="button"
            onClick={() => onUpdateDepthSettings({ focusResponse: !depthSettings.focusResponse })}
            className={`tv-focusable px-3.5 py-2 rounded-xl text-xs border cursor-pointer ${
              depthSettings.focusResponse
                ? 'bg-blue-600/20 border-blue-400/50 text-white'
                : 'bg-white/5 border-white/12 text-slate-300'
            }`}
          >
            D-Pad Focus Parallax Response: {depthSettings.focusResponse ? 'On' : 'Off'}
          </button>
        </div>
      </div>
    </div>
  );
};
