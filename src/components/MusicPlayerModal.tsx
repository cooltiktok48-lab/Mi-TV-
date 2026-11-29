import React, { useRef } from 'react';
import {
  X,
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Volume2,
  Upload,
  ShieldAlert,
  Music2,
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
}) => {
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col justify-between overflow-y-auto bg-[#05070C]"
      role="dialog"
      aria-modal="true"
      aria-label="Full-Screen Music Player"
    >
      {/* Cinematic Blurred Artwork Background */}
      <div className="fixed inset-0 z-0 pointer-events-none overflow-hidden">
        <img
          key={activeTrack.id}
          src={activeTrack.artworkSrc}
          alt=""
          referrerPolicy="no-referrer"
          className="w-full h-full object-cover scale-110 blur-3xl opacity-35 transition-opacity duration-700"
        />
        <div className="absolute inset-0 bg-gradient-to-b from-[#05070C]/80 via-[#05070C]/60 to-[#05070C]/95" />
      </div>

      {/* Top Bar */}
      <div className="relative z-10 flex items-center justify-between px-8 md:px-14 pt-8 pb-4">
        <div className="flex items-center gap-3">
          <Music2 size={20} className="text-blue-400" />
          <span className="text-base font-semibold text-white tracking-tight">
            Now Playing
          </span>
        </div>

        <div className="flex items-center gap-3">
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
          <button
            type="button"
            onClick={() => fileInputRef.current?.click()}
            className="tv-focusable inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-white/10 hover:bg-white/18 text-xs font-medium text-white cursor-pointer"
          >
            <Upload size={14} />
            <span>Import Local Audio</span>
          </button>

          <button
            type="button"
            onClick={onClose}
            aria-label="Close music player"
            className="tv-focusable p-2.5 rounded-xl bg-white/10 hover:bg-white/20 text-white cursor-pointer"
          >
            <X size={18} />
          </button>
        </div>
      </div>

      {/* Center Stage: Large Album Artwork + Controls */}
      <div className="relative z-10 max-w-6xl w-full mx-auto px-8 md:px-14 py-6 grid grid-cols-1 lg:grid-cols-12 gap-10 items-center">
        {/* Album Artwork */}
        <div className="lg:col-span-5 flex justify-center">
          <div className="w-72 h-72 sm:w-80 sm:h-80 md:w-96 md:h-96 rounded-[28px] overflow-hidden border border-white/15 shadow-[0_30px_90px_rgba(0,0,0,0.65)]">
            <img
              key={activeTrack.id}
              src={activeTrack.artworkSrc}
              alt={activeTrack.title}
              referrerPolicy="no-referrer"
              className="w-full h-full object-cover"
            />
          </div>
        </div>

        {/* Track Info, Seek Bar, Remote Controls */}
        <div className="lg:col-span-7 space-y-6">
          <div>
            <p className="text-xs font-medium text-blue-300/90">
              {activeTrack.sourceType === 'local-file'
                ? 'Local Audio File'
                : 'Built-In Web Audio Ambient Stem'}
              {' · '}
              {audio.isPlaying ? 'Playing' : 'Paused'}
            </p>
            <h2 className="text-3xl md:text-4xl font-semibold text-white tracking-tight mt-2">
              {activeTrack.title}
            </h2>
            <p className="text-base text-slate-300 mt-1.5">
              {activeTrack.artist} · {activeTrack.album}
            </p>
          </div>

          {audio.error && (
            <div className="rounded-xl p-3.5 bg-amber-500/12 border border-amber-400/30 text-xs text-amber-200">
              {audio.error}
            </div>
          )}

          {/* Seek Bar */}
          <div className="space-y-2">
            <input
              type="range"
              min={0}
              max={Math.max(1, audio.duration)}
              step={0.5}
              value={Math.min(audio.duration, audio.currentTime)}
              onChange={(e) => onSeek(Number(e.target.value))}
              aria-label="Seek playback position"
              className="tv-focusable w-full accent-blue-400 cursor-pointer h-1.5 rounded-full bg-white/15"
            />
            <div className="flex items-center justify-between text-xs text-slate-400 font-mono tabular-nums">
              <span>{formatSeconds(audio.currentTime)}</span>
              <span>{formatSeconds(audio.duration)}</span>
            </div>
          </div>

          {/* Primary TV Remote Playback Controls */}
          <div className="flex flex-wrap items-center justify-between gap-6">
            <div className="flex items-center gap-4">
              <button
                type="button"
                onClick={onPrev}
                aria-label="Previous track"
                className="tv-focusable p-3.5 rounded-2xl bg-white/10 hover:bg-white/20 text-white cursor-pointer"
              >
                <SkipBack size={22} />
              </button>
              <button
                type="button"
                onClick={onTogglePlay}
                aria-label={audio.isPlaying ? 'Pause' : 'Play'}
                className="tv-focusable w-16 h-16 rounded-full bg-white text-slate-950 hover:bg-blue-50 flex items-center justify-center shadow-xl cursor-pointer"
              >
                {audio.isPlaying ? (
                  <Pause size={26} />
                ) : (
                  <Play size={26} className="translate-x-[2px]" />
                )}
              </button>
              <button
                type="button"
                onClick={onNext}
                aria-label="Next track"
                className="tv-focusable p-3.5 rounded-2xl bg-white/10 hover:bg-white/20 text-white cursor-pointer"
              >
                <SkipForward size={22} />
              </button>
            </div>

            <div className="flex items-center gap-3 min-w-[180px]">
              <Volume2 size={18} className="text-slate-300 shrink-0" />
              <input
                type="range"
                min={0}
                max={1}
                step={0.02}
                value={audio.volume}
                onChange={(e) => onVolumeChange(Number(e.target.value))}
                aria-label="Playback volume"
                className="tv-focusable flex-1 accent-blue-400 cursor-pointer"
              />
              <span className="text-xs font-mono tabular-nums text-slate-400 w-9 text-right">
                {Math.round(audio.volume * 100)}%
              </span>
            </div>
          </div>

          {/* Honest Android TV MediaSession Integration Notice */}
          <div className="rounded-2xl p-4 bg-white/[0.04] border border-white/10 flex items-start gap-3">
            <ShieldAlert size={18} className="text-blue-400 shrink-0 mt-0.5" />
            <div className="text-xs text-slate-300/90 leading-relaxed">
              <span className="font-medium text-white">Android TV External App Sessions:</span>{' '}
              In the Kotlin Android TV build, <span className="font-mono text-slate-200">TvMediaSessionBridge.kt</span> connects to active Spotify, YouTube Music, and Plexamp sessions after granting Notification Access. Web browsers cannot read other native apps&apos; OS media sessions, so this preview runs real local HTML5 &amp; Web Audio playback.
            </div>
          </div>
        </div>
      </div>

      {/* Bottom Queue Strip */}
      <div className="relative z-10 max-w-6xl w-full mx-auto px-8 md:px-14 pb-10 pt-2">
        <div className="text-xs font-medium text-slate-400 mb-3">Queue ({tracks.length})</div>
        <div className="flex items-center gap-3 overflow-x-auto pb-2">
          {tracks.map((track) => {
            const selected = track.id === activeTrack.id;
            return (
              <button
                key={track.id}
                type="button"
                onClick={() => onSelectTrack(track.id, true)}
                className={`tv-focusable flex items-center gap-3 px-3.5 py-2.5 rounded-2xl border shrink-0 max-w-[260px] text-left cursor-pointer ${
                  selected
                    ? 'bg-white/15 border-blue-400/60 text-white'
                    : 'bg-white/[0.04] border-white/10 text-slate-300 hover:bg-white/10'
                }`}
              >
                <img
                  src={track.artworkSrc}
                  alt={track.title}
                  referrerPolicy="no-referrer"
                  className="w-10 h-10 rounded-lg object-cover shrink-0"
                />
                <div className="min-w-0">
                  <div className="text-xs font-semibold truncate">{track.title}</div>
                  <div className="text-[11px] text-slate-400 truncate">{track.artist}</div>
                </div>
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
};
