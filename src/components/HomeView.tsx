import React, { useState } from 'react';
import { ArrowLeft, ArrowRight, Plus, Check, SlidersHorizontal } from 'lucide-react';
import { AppEntry, LauncherProfile, MusicTrack } from '../types/launcher';
import { AudioSnapshot } from '../services/audioEngine';
import { AppIconTile } from './AppIconTile';
import { CompactMusicWidget } from './CompactMusicWidget';

interface HomeViewProps {
  profile: LauncherProfile;
  favoriteApps: AppEntry[];
  activeTrack: MusicTrack;
  audio: AudioSnapshot;
  focusedFavIndex: number;
  onFocusFav: (idx: number) => void;
  onLaunchApp: (app: AppEntry) => void;
  onReorderFavorite: (appId: string, direction: -1 | 1) => void;
  onOpenAppsDrawer: () => void;
  onOpenMusicPlayer: () => void;
  onTogglePlay: () => void;
  onPrevTrack: () => void;
  onNextTrack: () => void;
}

export const HomeView: React.FC<HomeViewProps> = ({
  profile,
  favoriteApps,
  activeTrack,
  audio,
  focusedFavIndex,
  onFocusFav,
  onLaunchApp,
  onReorderFavorite,
  onOpenAppsDrawer,
  onOpenMusicPlayer,
  onTogglePlay,
  onPrevTrack,
  onNextTrack,
}) => {
  const [reorderMode, setReorderMode] = useState(false);

  const focusEffectClass =
    profile.homeLayout.focusAnimation === 'lift'
      ? 'hover:-translate-y-1.5 focus-visible:-translate-y-1.5'
      : profile.homeLayout.focusAnimation === 'glow'
      ? 'hover:scale-[1.04] focus-visible:scale-[1.04]'
      : 'hover:brightness-110';

  return (
    <div className="relative z-10 h-full w-full flex flex-col justify-end px-8 md:px-12 pb-10 pt-24 pointer-events-none">
      {/* Main cinematic wallpaper space occupies the entire upper 75% of the viewport cleanly */}

      {/* Bottom Dock Row: Favorites + Compact Music Widget */}
      <div
        className={`w-full flex flex-col lg:flex-row items-start lg:items-end gap-6 pointer-events-auto ${
          profile.homeLayout.dockAlignment === 'center' && !profile.homeLayout.showMusicWidget
            ? 'justify-center'
            : 'justify-between'
        }`}
      >
        {/* Favorite Applications Dock */}
        <div className="flex flex-col gap-2.5 max-w-full">
          <div className="flex items-center justify-between px-1">
            <span className="text-xs font-medium tracking-wide text-slate-300/80">
              Favorites
            </span>
            <div className="flex items-center gap-3">
              <button
                type="button"
                onClick={() => setReorderMode((v) => !v)}
                className="tv-focusable flex items-center gap-1.5 text-xs text-slate-300/85 hover:text-white px-2.5 py-1 rounded-lg hover:bg-white/10 whitespace-nowrap shrink-0 cursor-pointer"
              >
                {reorderMode ? <Check size={13} /> : <SlidersHorizontal size={13} />}
                <span>{reorderMode ? 'Done Reordering' : 'Reorder'}</span>
              </button>
              <button
                type="button"
                onClick={onOpenAppsDrawer}
                className="tv-focusable flex items-center gap-1 text-xs text-slate-300/85 hover:text-white px-2.5 py-1 rounded-lg hover:bg-white/10 whitespace-nowrap shrink-0 cursor-pointer"
              >
                <Plus size={13} />
                <span>All Apps</span>
              </button>
            </div>
          </div>

          <div
            className="flex items-center gap-4 px-4 py-3.5 rounded-[26px] overflow-x-auto max-w-full"
            style={{
              backgroundColor: `rgba(10, 15, 28, ${profile.appearance.glassTransparency})`,
              backdropFilter: 'blur(24px) saturate(140%)',
              WebkitBackdropFilter: 'blur(24px) saturate(140%)',
              border: `1px solid rgba(255, 255, 255, ${profile.appearance.borderVisibility})`,
              boxShadow: '0 20px 50px rgba(0, 0, 0, 0.45)',
            }}
          >
            {favoriteApps.map((app, index) => {
              const isFocused = focusedFavIndex === index;
              return (
                <div
                  key={app.id}
                  className="flex flex-col items-center gap-2 shrink-0"
                >
                  <button
                    type="button"
                    data-home-fav={index}
                    onFocus={() => onFocusFav(index)}
                    onMouseEnter={() => onFocusFav(index)}
                    onClick={() => {
                      if (!reorderMode) onLaunchApp(app);
                    }}
                    className={`tv-focusable group relative flex flex-col items-center gap-2 p-2 rounded-2xl cursor-pointer ${focusEffectClass} ${
                      isFocused ? 'bg-white/10' : 'hover:bg-white/5'
                    }`}
                  >
                    <AppIconTile
                      app={app}
                      size={profile.homeLayout.iconSize}
                      shape={profile.homeLayout.iconShape}
                    />
                    {profile.homeLayout.showAppLabels && (
                      <span className="text-xs font-medium text-slate-100/95 max-w-[84px] truncate">
                        {app.customLabel || app.name}
                      </span>
                    )}
                  </button>

                  {reorderMode && (
                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        disabled={index === 0}
                        onClick={() => onReorderFavorite(app.id, -1)}
                        aria-label={`Move ${app.name} left`}
                        className="tv-focusable p-1 rounded-md bg-white/10 hover:bg-white/20 disabled:opacity-30 text-white cursor-pointer"
                      >
                        <ArrowLeft size={12} />
                      </button>
                      <button
                        type="button"
                        disabled={index === favoriteApps.length - 1}
                        onClick={() => onReorderFavorite(app.id, 1)}
                        aria-label={`Move ${app.name} right`}
                        className="tv-focusable p-1 rounded-md bg-white/10 hover:bg-white/20 disabled:opacity-30 text-white cursor-pointer"
                      >
                        <ArrowRight size={12} />
                      </button>
                    </div>
                  )}
                </div>
              );
            })}

            {favoriteApps.length === 0 && (
              <button
                type="button"
                onClick={onOpenAppsDrawer}
                className="tv-focusable px-5 py-4 rounded-xl text-sm text-slate-300 hover:text-white hover:bg-white/10 cursor-pointer"
              >
                No favorites pinned yet — Open Apps to add favorites
              </button>
            )}
          </div>
        </div>

        {/* Compact Music Widget */}
        {profile.homeLayout.showMusicWidget && profile.music.showWidgetOnHome && (
          <div className="shrink-0">
            <CompactMusicWidget
              track={activeTrack}
              audio={audio}
              glassOpacity={profile.appearance.glassTransparency}
              borderOpacity={profile.appearance.borderVisibility}
              onTogglePlay={onTogglePlay}
              onPrev={onPrevTrack}
              onNext={onNextTrack}
              onOpenFullPlayer={onOpenMusicPlayer}
            />
          </div>
        )}
      </div>
    </div>
  );
};
