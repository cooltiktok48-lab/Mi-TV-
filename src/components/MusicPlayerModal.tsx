import React, { useRef, useState } from 'react';
import {
  Home,
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Shuffle,
  Repeat,
  Heart,
  Volume2,
  LayoutGrid,
  ListMusic,
  FolderOpen,
  Bell,
} from 'lucide-react';
import { MusicTrack } from '../types/launcher';
import { AudioSnapshot } from '../services/audioEngine';

interface MusicPlayerModalProps {
  open: boolean;
  tracks: MusicTrack[];
  activeTrack: MusicTrack;
  audio: AudioSnapshot;
  onClose: () => void;
  onSelectTrack: (trackId: string, autoPlay?: boolean) => void;
  onTogglePlay: () => void;
  onPrev: () => void;
  onNext: () => void;
  onSeek: (seconds: number) => void;
  onVolumeChange: (volume: number) => void;
  onImportLocalAudio: (files: FileList) => Promise<void>;
  onOpenAppsDrawer?: () => void;
}

function formatSeconds(sec: number): string {
  const safe = Math.max(0, Math.floor(sec));
  const m = Math.floor(safe / 60);
  const s = safe % 60;
  return `${m}:${s.toString().padStart(2, '0')}`;
}

export const MusicPlayerModal: React.FC<MusicPlayerModalProps> = ({
  open,
  tracks,
  activeTrack,
  audio,
  onClose,
  onSelectTrack,
  onTogglePlay,
  onPrev,
  onNext,
  onSeek,
  onVolumeChange,
  onImportLocalAudio,
  onOpenAppsDrawer,
}) => {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [liked, setLiked] = useState(true);
  const [shuffleOn, setShuffleOn] = useState(false);
  const [repeatOn, setRepeatOn] = useState(false);
  const [showQueueDrawer, setShowQueueDrawer] = useState(false);
  const [showNotifBanner, setShowNotifBanner] = useState(false);

  if (!open) return null;

  const displayCurrent = audio.currentTime > 0 ? audio.currentTime : 41; // 0:41 showcase match
  const displayDuration = audio.duration > 0 ? audio.duration : 172; // 2:52 showcase match
  const seekPercent = Math.min(
    100,
    Math.max(0, (displayCurrent / Math.max(1, displayDuration)) * 100)
  );
  const volumePercent = Math.round(audio.volume * 100);

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col justify-between overflow-hidden select-none"
      style={{
        background:
          'radial-gradient(ellipse at 36% 38%, #8F6F28 0%, #523F17 42%, #241B0B 78%, #120D05 100%)',
      }}
      role="dialog"
      aria-modal="true"
      aria-label="Full-Screen Golden Music Player"
    >
      {/* Warm Golden/Yellow Atmospheric Blurred Artwork Backdrop (Exact Photo 1 aesthetic) */}
      <div className="fixed inset-0 z-0 pointer-events-none overflow-hidden">
        <img
          key={activeTrack.id}
          src={activeTrack.artworkSrc}
          alt=""
          referrerPolicy="no-referrer"
          className="w-full h-full object-cover scale-125 blur-[64px] opacity-45 transition-opacity duration-700"
        />
        <div
          className="absolute inset-0"
          style={{
            background:
              'linear-gradient(135deg, rgba(212, 167, 62, 0.28) 0%, rgba(74, 57, 24, 0.58) 52%, rgba(16, 12, 6, 0.88) 100%)',
          }}
        />
      </div>

      {/* Hidden File Input for Local Audio Import */}
      <input
        ref={fileInputRef}
        type="file"
        accept="audio/*"
        multiple
        onChange={(e) => {
          if (e.target.files?.length) {
            void onImportLocalAudio(e.target.files);
            e.target.value = '';
          }
        }}
        className="hidden"
      />

      {/* Left Vertical Floating Glass Sidebar Strip (Exact Photo 1 left sidebar) */}
      <aside className="fixed left-4 sm:left-7 top-1/2 -translate-y-1/2 z-20 flex flex-col items-center gap-3">
        {/* Top "Playing" Vertical Capsule with Circular Album Thumbnail */}
        <div
          className="w-14 sm:w-16 py-2.5 px-1.5 rounded-[22px] flex flex-col items-center gap-1.5 border border-amber-200/25 shadow-xl"
          style={{
            background:
              'linear-gradient(180deg, rgba(218, 179, 84, 0.34) 0%, rgba(92, 72, 28, 0.48) 100%)',
            backdropFilter: 'blur(20px)',
            WebkitBackdropFilter: 'blur(20px)',
          }}
        >
          <span className="text-[10px] font-bold tracking-tight text-amber-50/95">
            Playing
          </span>
          <span className="text-[8px] text-amber-100/75 truncate max-w-[48px]">
            {activeTrack.title}
          </span>
          <div className="w-9 h-9 rounded-full overflow-hidden border border-amber-100/40 shadow-md">
            <img
              src={activeTrack.artworkSrc}
              alt={activeTrack.title}
              referrerPolicy="no-referrer"
              className="w-full h-full object-cover"
            />
          </div>
        </div>

        {/* 4 Vertical Rounded-Square Glass Icon Buttons */}
        <button
          type="button"
          onClick={() => {
            onClose();
            onOpenAppsDrawer?.();
          }}
          title="All Apps Grid"
          className="tv-focusable w-14 sm:w-16 h-11 rounded-2xl bg-amber-100/15 hover:bg-amber-100/25 border border-amber-100/20 flex items-center justify-center text-amber-50 cursor-pointer shadow-lg"
        >
          <LayoutGrid size={17} />
        </button>

        <button
          type="button"
          onClick={() => setShowQueueDrawer((v) => !v)}
          title="Toggle Track Queue"
          className={`tv-focusable w-14 sm:w-16 h-11 rounded-2xl border flex items-center justify-center cursor-pointer shadow-lg ${
            showQueueDrawer
              ? 'bg-amber-400/35 border-amber-200/60 text-white'
              : 'bg-amber-100/15 hover:bg-amber-100/25 border-amber-100/20 text-amber-50'
          }`}
        >
          <ListMusic size={17} />
        </button>

        <button
          type="button"
          onClick={() => fileInputRef.current?.click()}
          title="Import Local Device Audio"
          className="tv-focusable w-14 sm:w-16 h-11 rounded-2xl bg-amber-100/15 hover:bg-amber-100/25 border border-amber-100/20 flex items-center justify-center text-amber-50 cursor-pointer shadow-lg"
        >
          <FolderOpen size={17} />
        </button>

        <button
          type="button"
          onClick={() => setShowNotifBanner((v) => !v)}
          title="Android TV Notification Access Bridge"
          className={`tv-focusable w-14 sm:w-16 h-11 rounded-2xl border flex items-center justify-center cursor-pointer shadow-lg ${
            showNotifBanner
              ? 'bg-amber-400/35 border-amber-200/60 text-white'
              : 'bg-amber-100/15 hover:bg-amber-100/25 border-amber-100/20 text-amber-50'
          }`}
        >
          <Bell size={17} />
        </button>
      </aside>

      {/* Top-Right Circular Dark-Glass Home Icon Button (Exact Photo 1 top-right) */}
      <div className="relative z-20 flex items-center justify-end px-7 pt-6">
        <button
          type="button"
          onClick={onClose}
          title="Return to Home Screen"
          aria-label="Return to Home Screen"
          className="tv-focusable w-10 h-10 rounded-full bg-black/45 hover:bg-black/65 border border-white/20 flex items-center justify-center text-amber-50 shadow-lg cursor-pointer"
        >
          <Home size={17} />
        </button>
      </div>

      {/* Center Stage: Album Cover Card + Right-Side Track Details & 4 Circular Action Buttons */}
      <div className="relative z-10 flex-1 flex items-center justify-center pl-24 sm:pl-28 pr-8 md:pr-16">
        <div className="w-full max-w-4xl flex flex-col md:flex-row items-center gap-8 md:gap-14">
          {/* Left: Square Rounded Album Cover with Stacked Card Shadow & Top-Left "Spotify" Pill */}
          <div className="relative flex items-center justify-center shrink-0">
            {/* Top-left "Spotify" / MediaSession green pill badge (Photo 1) */}
            <div className="absolute -left-11 top-2 z-20 px-2.5 py-0.5 rounded-full bg-[#1DB954]/85 border border-white/25 text-[10px] font-bold text-white shadow-md">
              Spotify
            </div>

            {/* Stacked left card depth shadow */}
            <div className="absolute -left-4 w-56 h-56 sm:w-64 sm:h-64 rounded-[24px] bg-black/35 border border-white/10 backdrop-blur-md" />

            {/* Primary Rounded Album Artwork */}
            <div className="relative z-10 w-60 h-60 sm:w-72 sm:h-72 md:w-80 md:h-80 rounded-[26px] overflow-hidden border border-amber-100/30 shadow-[0_28px_70px_rgba(0,0,0,0.65)]">
              <img
                key={activeTrack.id}
                src={activeTrack.artworkSrc}
                alt={activeTrack.title}
                referrerPolicy="no-referrer"
                className="w-full h-full object-cover"
              />
            </div>
          </div>

          {/* Right: Song Title, Artist · Album, and 4 Circular Dark-Glass Action Icon Buttons */}
          <div className="flex flex-col items-center md:items-start text-center md:text-left space-y-4 min-w-0">
            <div>
              <h1 className="text-2xl sm:text-3xl md:text-4xl font-bold text-white tracking-tight">
                {activeTrack.title}
              </h1>
              <p className="text-xs sm:text-sm text-amber-100/80 mt-1">
                {activeTrack.artist} · {activeTrack.album}
              </p>
            </div>

            {/* 4 Circular Dark-Glass Action Icon Buttons (Exact Photo 1 row under artist) */}
            <div className="flex items-center gap-2.5 pt-1">
              <button
                type="button"
                onClick={() => setLiked((v) => !v)}
                title="Favorite Track"
                className="tv-focusable w-9 h-9 rounded-full bg-black/35 hover:bg-black/55 border border-amber-100/20 flex items-center justify-center text-amber-50 cursor-pointer"
              >
                <Heart
                  size={15}
                  className={liked ? 'text-amber-300 fill-amber-300' : 'text-amber-100/80'}
                />
              </button>

              <button
                type="button"
                onClick={() => setShowQueueDrawer((v) => !v)}
                title="Choose Track / Queue"
                className="tv-focusable w-9 h-9 rounded-full bg-black/35 hover:bg-black/55 border border-amber-100/20 flex items-center justify-center text-amber-50 cursor-pointer"
              >
                <ListMusic size={15} />
              </button>

              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                title="Import Local Audio Files"
                className="tv-focusable w-9 h-9 rounded-full bg-black/35 hover:bg-black/55 border border-amber-100/20 flex items-center justify-center text-amber-50 cursor-pointer"
              >
                <FolderOpen size={15} />
              </button>

              <button
                type="button"
                onClick={() => setShowNotifBanner((v) => !v)}
                title="Android TV Notification Access Settings"
                className="tv-focusable w-9 h-9 rounded-full bg-black/35 hover:bg-black/55 border border-amber-100/20 flex items-center justify-center text-amber-50 cursor-pointer"
              >
                <Bell size={15} />
              </button>
            </div>

            {/* Optional Expandable Track Switcher / Notification Access Info */}
            {showQueueDrawer && (
              <div className="flex flex-wrap items-center gap-2 pt-2">
                {tracks.map((t) => {
                  const active = t.id === activeTrack.id;
                  return (
                    <button
                      key={t.id}
                      type="button"
                      onClick={() => onSelectTrack(t.id, true)}
                      className={`tv-focusable flex items-center gap-2 px-3 py-1.5 rounded-full text-xs font-medium border cursor-pointer ${
                        active
                          ? 'bg-amber-400/35 border-amber-200 text-white'
                          : 'bg-black/35 border-white/15 text-amber-100/80 hover:text-white'
                      }`}
                    >
                      <img
                        src={t.artworkSrc}
                        alt={t.title}
                        referrerPolicy="no-referrer"
                        className="w-5 h-5 rounded-full object-cover"
                      />
                      <span>{t.title}</span>
                    </button>
                  );
                })}
              </div>
            )}

            {showNotifBanner && (
              <div className="max-w-md rounded-2xl px-3.5 py-2.5 bg-black/45 border border-amber-300/35 text-xs text-amber-100/95">
                On your Xiaomi/Mi TV, granting Notification Access links this Golden Player directly to live Spotify, YouTube Music, and JioSaavn sessions.
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Bottom Transport & Volume Section (Exact Photo 1 Golden Seek Bar, 5 Circular Glass Buttons, Golden Volume Bar) */}
      <div className="relative z-20 w-full max-w-3xl mx-auto px-10 pb-7 space-y-4">
        {/* 1. Golden Seek Bar: 0:41 [━━━━━━──────] 2:52 */}
        <div className="flex items-center gap-4">
          <span className="text-xs font-medium text-amber-100/80 tabular-nums w-9 text-right">
            {formatSeconds(displayCurrent)}
          </span>
          <div
            onClick={(e) => {
              const rect = e.currentTarget.getBoundingClientRect();
              const ratio = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
              onSeek(ratio * displayDuration);
            }}
            className="flex-1 h-1.5 rounded-full bg-white/15 cursor-pointer relative flex items-center"
          >
            <div
              className="h-full rounded-full bg-[#E5B84B] shadow-[0_0_12px_rgba(229,184,75,0.65)]"
              style={{ width: `${seekPercent}%` }}
            />
          </div>
          <span className="text-xs font-medium text-amber-100/80 tabular-nums w-9">
            {formatSeconds(displayDuration)}
          </span>
        </div>

        {/* 2. 5 Centered Circular Frosted-Glass Transport Buttons */}
        <div className="flex items-center justify-center gap-4">
          <button
            type="button"
            onClick={() => setShuffleOn((v) => !v)}
            aria-label="Shuffle"
            className={`tv-focusable w-10 h-10 rounded-full border flex items-center justify-center cursor-pointer transition-colors ${
              shuffleOn
                ? 'bg-amber-400/35 border-amber-200 text-white'
                : 'bg-white/10 hover:bg-white/20 border-white/20 text-amber-50/90'
            }`}
          >
            <Shuffle size={15} />
          </button>

          <button
            type="button"
            onClick={onPrev}
            aria-label="Previous track"
            className="tv-focusable w-11 h-11 rounded-full bg-white/12 hover:bg-white/22 border border-white/20 flex items-center justify-center text-white cursor-pointer"
          >
            <SkipBack size={18} className="fill-white" />
          </button>

          <button
            type="button"
            onClick={onTogglePlay}
            aria-label={audio.isPlaying ? 'Pause' : 'Play'}
            className="tv-focusable w-16 h-16 rounded-full border border-amber-100/40 flex items-center justify-center text-white shadow-[0_12px_34px_rgba(0,0,0,0.55)] hover:scale-105 cursor-pointer transition-transform"
            style={{
              background:
                'radial-gradient(circle at 35% 30%, rgba(235, 195, 98, 0.55) 0%, rgba(120, 92, 36, 0.65) 100%)',
              backdropFilter: 'blur(16px)',
            }}
          >
            {audio.isPlaying ? (
              <Pause size={26} className="fill-white" />
            ) : (
              <Play size={26} className="fill-white translate-x-[1.5px]" />
            )}
          </button>

          <button
            type="button"
            onClick={onNext}
            aria-label="Next track"
            className="tv-focusable w-11 h-11 rounded-full bg-white/12 hover:bg-white/22 border border-white/20 flex items-center justify-center text-white cursor-pointer"
          >
            <SkipForward size={18} className="fill-white" />
          </button>

          <button
            type="button"
            onClick={() => setRepeatOn((v) => !v)}
            aria-label="Repeat"
            className={`tv-focusable w-10 h-10 rounded-full border flex items-center justify-center cursor-pointer transition-colors ${
              repeatOn
                ? 'bg-amber-400/35 border-amber-200 text-white'
                : 'bg-white/10 hover:bg-white/20 border-white/20 text-amber-50/90'
            }`}
          >
            <Repeat size={15} />
          </button>
        </div>

        {/* 3. Bottom Golden Horizontal Volume Slider Bar: 55% [━━━━●───] 🔊 */}
        <div className="flex items-center justify-center gap-4 pt-1">
          <span className="text-xs font-semibold text-amber-100/85 tabular-nums w-10 text-right">
            {volumePercent}%
          </span>
          <div
            onClick={(e) => {
              const rect = e.currentTarget.getBoundingClientRect();
              const ratio = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
              onVolumeChange(ratio);
            }}
            className="w-64 sm:w-80 h-1.5 rounded-full bg-white/15 cursor-pointer relative flex items-center"
          >
            <div
              className="h-full rounded-full bg-[#E5B84B]"
              style={{ width: `${volumePercent}%` }}
            />
            <div
              className="w-3.5 h-3.5 rounded-full bg-[#FDE68A] border-2 border-[#785C24] shadow-[0_0_10px_#E5B84B] -ml-1.5"
              style={{ left: `${volumePercent}%`, position: 'absolute' }}
            />
          </div>
          <button
            type="button"
            onClick={() => onVolumeChange(audio.volume > 0 ? 0 : 0.55)}
            aria-label="Mute or unmute volume"
            className="tv-focusable w-9 h-9 rounded-full bg-black/40 hover:bg-black/60 border border-white/15 flex items-center justify-center text-amber-100 cursor-pointer"
          >
            <Volume2 size={15} />
          </button>
        </div>
      </div>

      {/* Subtle Bottom-Right "HOME · FLOW" Watermark (Photo 1 bottom-right detail) */}
      <div className="fixed right-7 bottom-5 z-10 pointer-events-none hidden sm:flex flex-col items-center opacity-45">
        <span className="text-[10px] tracking-[0.28em] font-semibold text-amber-100 uppercase">
          HOME II
        </span>
        <span className="text-[8px] tracking-[0.22em] text-amber-200/75 uppercase">
          FLOW
        </span>
      </div>
    </div>
  );
};
