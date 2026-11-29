import React, { useState } from 'react';
import {
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Shuffle,
  Repeat,
  Heart,
  Bell,
  LayoutGrid,
} from 'lucide-react';
import { ActiveScreen, AppEntry, LauncherProfile, MusicTrack } from '../types/launcher';
import { AudioSnapshot } from '../services/audioEngine';
import { AppIconTile } from './AppIconTile';

interface HomeViewProps {
  profile: LauncherProfile;
  favoriteApps: AppEntry[];
  tracks: MusicTrack[];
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
  onSelectTrack: (trackId: string, autoPlay?: boolean) => void;
  onSeek: (sec: number) => void;
  onNavigateScreen: (screen: ActiveScreen) => void;
}

function formatMMSS(sec: number): string {
  const safe = Math.max(0, Math.floor(sec));
  const m = Math.floor(safe / 60);
  const s = safe % 60;
  return `${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`;
}

export const HomeView: React.FC<HomeViewProps> = ({
  profile,
  favoriteApps,
  tracks,
  activeTrack,
  audio,
  focusedFavIndex,
  onFocusFav,
  onLaunchApp,
  onOpenAppsDrawer,
  onOpenMusicPlayer,
  onTogglePlay,
  onPrevTrack,
  onNextTrack,
  onSelectTrack,
  onSeek,
  onNavigateScreen,
}) => {
  const [liked, setLiked] = useState(true);
  const [shuffleOn, setShuffleOn] = useState(false);
  const [repeatOn, setRepeatOn] = useState(false);
  const [notifToast, setNotifToast] = useState(false);

  // Determine the "Up Next" track (e.g. "Kesariya" when "Satranga" is active)
  const currentIdx = tracks.findIndex((t) => t.id === activeTrack.id);
  const upNextTrack =
    tracks.length > 1
      ? tracks[(currentIdx + 1) % tracks.length]
      : activeTrack;

  const displayCurrent = audio.currentTime > 0 ? audio.currentTime : 84; // 01:24 default showcase position
  const displayDuration = audio.duration > 0 ? audio.duration : 232; // 03:52 default showcase duration
  const progressPercent = Math.min(
    100,
    Math.max(0, (displayCurrent / Math.max(1, displayDuration)) * 100)
  );

  // Show up to 7 favorite apps + 8th "All Apps" 9-dots squircle tile (matching Photo 4 dock)
  const dockApps = favoriteApps.slice(0, 7);
  const allAppsSlotIndex = dockApps.length;

  return (
    <div className="relative z-10 h-full w-full flex flex-col justify-between px-6 sm:px-10 md:px-12 pt-20 pb-5 pointer-events-none">
      {/* Upper Stage: Left/Center open for Lord Ram & Sita + iPhone Lock-Screen Depth Clock; Right side holds Frosted Music Player Card + "Up Next" Mini Card */}
      <div className="w-full flex-1 flex items-center justify-end">
        {profile.homeLayout.showMusicWidget && profile.music.showWidgetOnHome && (
          <div className="w-full max-w-[330px] sm:max-w-[356px] flex flex-col gap-3 pointer-events-auto">
            {/* 1. Main Frosted-Glass Music Player Card (Exact Photo 4 right-side design) */}
            <div
              className="rounded-[24px] p-4 sm:p-5 transition-all"
              style={{
                background:
                  'linear-gradient(155deg, rgba(44, 34, 28, 0.56) 0%, rgba(22, 18, 16, 0.68) 100%)',
                backdropFilter: 'blur(26px) saturate(145%)',
                WebkitBackdropFilter: 'blur(26px) saturate(145%)',
                border: '1px solid rgba(255, 255, 255, 0.22)',
                boxShadow:
                  '0 22px 50px rgba(0, 0, 0, 0.55), inset 0 1px 1px rgba(255, 255, 255, 0.25)',
              }}
            >
              {/* Top Row: Album Art + Title/Artist + Heart & Notification Access Bell */}
              <div className="flex items-center gap-3.5">
                <button
                  type="button"
                  onClick={onOpenMusicPlayer}
                  title="Open Full-Screen Golden Music Player"
                  className="tv-focusable w-16 h-16 sm:w-[70px] sm:h-[70px] rounded-2xl overflow-hidden border border-white/25 shadow-lg shrink-0 cursor-pointer group"
                >
                  <img
                    src={activeTrack.artworkSrc}
                    alt={activeTrack.title}
                    referrerPolicy="no-referrer"
                    className="w-full h-full object-cover group-hover:scale-105 transition-transform"
                  />
                </button>

                <button
                  type="button"
                  onClick={onOpenMusicPlayer}
                  className="flex-1 min-w-0 text-left cursor-pointer"
                >
                  <h3 className="text-base sm:text-lg font-bold text-white truncate leading-tight">
                    {activeTrack.title}
                  </h3>
                  <p className="text-xs sm:text-sm text-amber-100/80 truncate mt-0.5">
                    {activeTrack.artist}
                  </p>
                </button>

                <div className="flex items-center gap-1.5 shrink-0">
                  <button
                    type="button"
                    onClick={() => setNotifToast((v) => !v)}
                    title="Android TV Notification Access for Live Media Sessions"
                    aria-label="Notification Access status"
                    className="tv-focusable w-8 h-8 rounded-full bg-white/10 hover:bg-white/20 border border-white/15 flex items-center justify-center text-amber-200/90 cursor-pointer"
                  >
                    <Bell size={14} />
                  </button>
                  <button
                    type="button"
                    onClick={() => setLiked((v) => !v)}
                    aria-label="Favorite track"
                    className="tv-focusable w-8 h-8 rounded-full bg-white/10 hover:bg-white/20 border border-white/15 flex items-center justify-center text-white/90 cursor-pointer"
                  >
                    <Heart
                      size={15}
                      className={liked ? 'text-rose-400 fill-rose-400' : 'text-white/80'}
                    />
                  </button>
                </div>
              </div>

              {notifToast && (
                <div className="mt-2.5 px-3 py-2 rounded-xl bg-black/45 border border-amber-300/30 text-[11px] text-amber-100/95 leading-snug">
                  Android TV Notification Access enabled in APK (`TvMediaNotificationListener`) to sync live Spotify, YouTube Music &amp; JioSaavn sessions.
                </div>
              )}

              {/* Seek Bar with Glowing White Circular Thumb + Timestamps (01:24 / 03:52) */}
              <div className="mt-4">
                <div
                  onClick={(e) => {
                    const rect = e.currentTarget.getBoundingClientRect();
                    const ratio = Math.max(
                      0,
                      Math.min(1, (e.clientX - rect.left) / rect.width)
                    );
                    onSeek(ratio * displayDuration);
                  }}
                  className="relative h-1.5 w-full rounded-full bg-white/20 cursor-pointer flex items-center"
                >
                  <div
                    className="h-full rounded-full bg-white/90"
                    style={{ width: `${progressPercent}%` }}
                  />
                  <div
                    className="w-3.5 h-3.5 rounded-full bg-white shadow-[0_0_10px_#FFFFFF] -ml-1.5"
                    style={{ left: `${progressPercent}%`, position: 'absolute' }}
                  />
                </div>
                <div className="flex items-center justify-between text-[11px] font-medium text-amber-100/75 tabular-nums mt-1.5">
                  <span>{formatMMSS(displayCurrent)}</span>
                  <span>{formatMMSS(displayDuration)}</span>
                </div>
              </div>

              {/* 5 Icon-Only Transport Controls (Shuffle, Prev, Large White Play/Pause Circle, Next, Repeat) */}
              <div className="mt-2.5 flex items-center justify-between px-2">
                <button
                  type="button"
                  onClick={() => setShuffleOn((v) => !v)}
                  aria-label="Shuffle"
                  className={`tv-focusable p-2 rounded-full cursor-pointer transition-colors ${
                    shuffleOn ? 'text-amber-300 bg-white/15' : 'text-white/75 hover:text-white'
                  }`}
                >
                  <Shuffle size={15} />
                </button>

                <button
                  type="button"
                  onClick={onPrevTrack}
                  aria-label="Previous track"
                  className="tv-focusable p-2 rounded-full text-white/90 hover:text-white hover:bg-white/10 cursor-pointer"
                >
                  <SkipBack size={19} className="fill-white/90" />
                </button>

                <button
                  type="button"
                  onClick={onTogglePlay}
                  aria-label={audio.isPlaying ? 'Pause' : 'Play'}
                  className="tv-focusable w-11 h-11 rounded-full bg-white text-slate-950 hover:scale-105 flex items-center justify-center shadow-[0_6px_20px_rgba(255,255,255,0.35)] cursor-pointer transition-transform"
                >
                  {audio.isPlaying ? (
                    <Pause size={20} className="fill-slate-950" />
                  ) : (
                    <Play size={20} className="fill-slate-950 translate-x-[1px]" />
                  )}
                </button>

                <button
                  type="button"
                  onClick={onNextTrack}
                  aria-label="Next track"
                  className="tv-focusable p-2 rounded-full text-white/90 hover:text-white hover:bg-white/10 cursor-pointer"
                >
                  <SkipForward size={19} className="fill-white/90" />
                </button>

                <button
                  type="button"
                  onClick={() => setRepeatOn((v) => !v)}
                  aria-label="Repeat"
                  className={`tv-focusable p-2 rounded-full cursor-pointer transition-colors ${
                    repeatOn ? 'text-amber-300 bg-white/15' : 'text-white/75 hover:text-white'
                  }`}
                >
                  <Repeat size={15} />
                </button>
              </div>
            </div>

            {/* 2. "Up Next" Frosted-Glass Mini Card (Exact Photo 4 lower-right card) */}
            <div
              className="rounded-[20px] px-4 py-3 transition-all"
              style={{
                background:
                  'linear-gradient(155deg, rgba(40, 30, 26, 0.54) 0%, rgba(20, 16, 15, 0.66) 100%)',
                backdropFilter: 'blur(24px) saturate(140%)',
                WebkitBackdropFilter: 'blur(24px) saturate(140%)',
                border: '1px solid rgba(255, 255, 255, 0.2)',
                boxShadow: '0 16px 36px rgba(0, 0, 0, 0.45)',
              }}
            >
              <div className="flex items-center justify-between text-xs mb-2">
                <span className="font-semibold text-amber-50/90">Up Next</span>
                <button
                  type="button"
                  onClick={onOpenMusicPlayer}
                  className="tv-focusable text-amber-100/80 hover:text-white font-medium cursor-pointer"
                >
                  See All →
                </button>
              </div>

              <button
                type="button"
                onClick={() => onSelectTrack(upNextTrack.id, true)}
                className="tv-focusable w-full flex items-center justify-between gap-3 p-1.5 rounded-xl hover:bg-white/10 transition-colors cursor-pointer text-left"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <img
                    src={upNextTrack.artworkSrc}
                    alt={upNextTrack.title}
                    referrerPolicy="no-referrer"
                    className="w-10 h-10 rounded-xl object-cover border border-white/20 shrink-0"
                  />
                  <div className="min-w-0">
                    <div className="text-sm font-bold text-white truncate">
                      {upNextTrack.title}
                    </div>
                    <div className="text-xs text-amber-100/75 truncate">
                      {upNextTrack.artist}
                    </div>
                  </div>
                </div>

                <div className="w-7 h-7 rounded-full bg-white/10 flex items-center justify-center text-white/90 shrink-0">
                  <Play size={13} className="fill-white translate-x-[0.5px]" />
                </div>
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Bottom Section: 3D Frosted-Glass Squircle App Dock + Slider Dots + "Press ▶ to play / pause" Pill */}
      <div className="w-full flex flex-col gap-3 pointer-events-auto mt-4">
        {/* Horizontal Row of 8 3D Frosted-Glass Squircle App Tiles (7 Favorites + 9-Dots "All Apps" Tile) */}
        <div className="w-full flex items-center justify-center sm:justify-between gap-3 sm:gap-4 overflow-x-auto py-2 px-1">
          {dockApps.map((app, index) => {
            const isFocused = focusedFavIndex === index;
            return (
              <button
                key={app.id}
                type="button"
                data-home-fav={index}
                onFocus={() => onFocusFav(index)}
                onMouseEnter={() => onFocusFav(index)}
                onClick={() => onLaunchApp(app)}
                className={`tv-focusable group flex flex-col items-center gap-1.5 shrink-0 cursor-pointer transition-transform duration-200 ${
                  isFocused ? '-translate-y-1.5 scale-[1.04]' : 'hover:-translate-y-1'
                }`}
              >
                <AppIconTile
                  app={app}
                  size={profile.homeLayout.iconSize}
                  shape="squircle"
                  focused={isFocused}
                />
                {profile.homeLayout.showAppLabels && (
                  <span
                    className={`text-xs font-medium tracking-tight max-w-[100px] truncate transition-colors ${
                      isFocused ? 'text-white font-semibold' : 'text-amber-50/85'
                    }`}
                  >
                    {app.customLabel || app.name}
                  </span>
                )}
              </button>
            );
          })}

          {/* Far-Right 8th Tile: 9-Dots "All Apps" 3D Frosted-Glass Squircle Tile (Exact Photo 4 dock end) */}
          <button
            type="button"
            data-home-fav={allAppsSlotIndex}
            onFocus={() => onFocusFav(allAppsSlotIndex)}
            onMouseEnter={() => onFocusFav(allAppsSlotIndex)}
            onClick={onOpenAppsDrawer}
            className={`tv-focusable group flex flex-col items-center gap-1.5 shrink-0 cursor-pointer transition-transform duration-200 ${
              focusedFavIndex === allAppsSlotIndex
                ? '-translate-y-1.5 scale-[1.04]'
                : 'hover:-translate-y-1'
            }`}
          >
            <div
              className="w-28 h-20 rounded-[22px] relative overflow-hidden flex items-center justify-center shrink-0 transition-all duration-200"
              style={{
                background:
                  'radial-gradient(circle at 50% 35%, rgba(255,255,255,0.22) 0%, rgba(24, 24, 34, 0.82) 75%, rgba(14, 15, 22, 0.92) 100%)',
                backdropFilter: 'blur(20px) saturate(140%)',
                WebkitBackdropFilter: 'blur(20px) saturate(140%)',
                border:
                  focusedFavIndex === allAppsSlotIndex
                    ? '2px solid rgba(165, 243, 252, 0.96)'
                    : '1px solid rgba(255, 255, 255, 0.24)',
                boxShadow:
                  focusedFavIndex === allAppsSlotIndex
                    ? '0 0 26px rgba(103, 232, 249, 0.55), 0 14px 32px rgba(0, 0, 0, 0.65), inset 0 1px 1px rgba(255, 255, 255, 0.45)'
                    : '0 10px 24px rgba(0, 0, 0, 0.45), inset 0 1px 1px rgba(255, 255, 255, 0.25)',
              }}
            >
              <div
                className="absolute inset-0 pointer-events-none"
                style={{
                  background:
                    'linear-gradient(155deg, rgba(255,255,255,0.26) 0%, rgba(255,255,255,0.05) 38%, transparent 65%)',
                }}
              />
              {/* 3x3 9-dots All Apps icon */}
              <div className="grid grid-cols-3 gap-1.5 relative z-10">
                {Array.from({ length: 9 }).map((_, i) => (
                  <span
                    key={i}
                    className="w-2 h-2 rounded-full bg-white/90 shadow-[0_0_6px_rgba(255,255,255,0.5)]"
                  />
                ))}
              </div>
            </div>
            {profile.homeLayout.showAppLabels && (
              <span
                className={`text-xs font-medium tracking-tight ${
                  focusedFavIndex === allAppsSlotIndex
                    ? 'text-white font-semibold'
                    : 'text-amber-50/85'
                }`}
              >
                All Apps
              </span>
            )}
          </button>
        </div>

        {/* Bottom Footer Row: Center Pagination Slider Dots ([ ━━━ • • • ]) + Bottom-Right "Press ▶ to play / pause" Pill */}
        <div className="relative w-full flex items-center justify-center min-h-[32px]">
          {/* Center Pagination Slider Dots — Going down and sliding right opens All Apps & Widgets */}
          <div
            className="flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-black/35 backdrop-blur-md border border-white/15"
            role="tablist"
            aria-label="Launcher Page Slider"
          >
            <button
              type="button"
              onClick={() => onNavigateScreen('home')}
              title="Page 1: Home Screen"
              className="tv-focusable w-6 h-1.5 rounded-full bg-white shadow-[0_0_8px_#FFFFFF] cursor-pointer transition-all"
            />
            <button
              type="button"
              onClick={() => onNavigateScreen('apps')}
              title="Page 2: All Apps & Widgets (Slide Right)"
              className="tv-focusable w-1.5 h-1.5 rounded-full bg-white/45 hover:bg-white/80 cursor-pointer transition-all"
            />
            <button
              type="button"
              onClick={() => onNavigateScreen('watchlist')}
              title="Page 3: Watchlist"
              className="tv-focusable w-1.5 h-1.5 rounded-full bg-white/45 hover:bg-white/80 cursor-pointer transition-all"
            />
            <button
              type="button"
              onClick={() => onNavigateScreen('settings')}
              title="Page 4: Launcher Settings"
              className="tv-focusable w-1.5 h-1.5 rounded-full bg-white/45 hover:bg-white/80 cursor-pointer transition-all"
            />
          </div>

          {/* Bottom-Right "Press ▶ to play / pause" Dark Glass Pill (Exact Photo 4 bottom-right) */}
          <button
            type="button"
            onClick={onTogglePlay}
            className="tv-focusable hidden sm:inline-flex items-center gap-2 absolute right-0 px-3.5 py-1.5 rounded-full bg-black/50 hover:bg-black/65 backdrop-blur-md border border-white/15 text-xs text-amber-50/90 cursor-pointer"
          >
            <LayoutGrid size={12} className="hidden" />
            <span>Press</span>
            <Play size={11} className="fill-amber-50 text-amber-50" />
            <span>to play / pause</span>
          </button>
        </div>
      </div>
    </div>
  );
};
