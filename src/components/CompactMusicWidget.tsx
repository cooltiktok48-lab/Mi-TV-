import React from 'react';
import { Pause, Play, SkipBack, SkipForward, Maximize2 } from 'lucide-react';
import { MusicTrack } from '../types/launcher';
import { AudioSnapshot } from '../services/audioEngine';

interface CompactMusicWidgetProps {
  track: MusicTrack;
  audio: AudioSnapshot;
  glassOpacity: number;
  borderOpacity: number;
  onTogglePlay: () => void;
  onPrev: () => void;
  onNext: () => void;
  onOpenFullPlayer: () => void;
}

export const CompactMusicWidget: React.FC<CompactMusicWidgetProps> = ({
  track,
  audio,
  glassOpacity,
  borderOpacity,
  onTogglePlay,
  onPrev,
  onNext,
  onOpenFullPlayer,
}) => {
  const progressPct = audio.duration > 0 ? Math.min(100, (audio.currentTime / audio.duration) * 100) : 0;

  return (
    <div
      className="w-[332px] max-w-full rounded-[22px] p-3.5 flex items-center gap-3.5 transition-transform duration-200 hover:scale-[1.01]"
      style={{
        backgroundColor: `rgba(11, 16, 28, ${Math.min(0.78, glassOpacity + 0.14)})`,
        backdropFilter: 'blur(24px) saturate(140%)',
        WebkitBackdropFilter: 'blur(24px) saturate(140%)',
        border: `1px solid rgba(255, 255, 255, ${borderOpacity})`,
        boxShadow: '0 20px 44px rgba(0, 0, 0, 0.45)',
      }}
    >
      {/* Album artwork — clicking opens Full-Screen Music Player */}
      <button
        type="button"
        onClick={onOpenFullPlayer}
        className="tv-focusable relative w-14 h-14 rounded-xl overflow-hidden shrink-0 border border-white/10 group cursor-pointer"
        aria-label="Open full-screen music player"
      >
        <img
          src={track.artworkSrc}
          alt={track.title}
          referrerPolicy="no-referrer"
          className="w-full h-full object-cover transition-transform duration-300 group-hover:scale-105"
        />
        <div className="absolute inset-0 bg-black/40 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center">
          <Maximize2 size={16} className="text-white" />
        </div>
      </button>

      {/* Metadata + Controls */}
      <div className="min-w-0 flex-1">
        <button
          type="button"
          onClick={onOpenFullPlayer}
          className="tv-focusable text-left w-full rounded-md px-0.5 cursor-pointer"
        >
          <div className="text-sm font-semibold text-white truncate leading-snug">
            {track.title}
          </div>
          <div className="text-xs text-slate-300/80 truncate mt-0.5">
            {track.artist} · {audio.isPlaying ? 'Playing' : 'Paused'}
          </div>
        </button>

        {/* Subtle progress bar */}
        <div className="mt-2 h-1 w-full rounded-full bg-white/10 overflow-hidden">
          <div
            className="h-full bg-blue-400/90 rounded-full transition-[width] duration-300"
            style={{ width: `${progressPct}%` }}
          />
        </div>

        {/* Transport buttons */}
        <div className="mt-2 flex items-center justify-between">
          <div className="flex items-center gap-1">
            <button
              type="button"
              onClick={onPrev}
              aria-label="Previous track"
              className="tv-focusable p-1.5 rounded-lg text-slate-300 hover:text-white hover:bg-white/10 cursor-pointer"
            >
              <SkipBack size={15} />
            </button>
            <button
              type="button"
              onClick={onTogglePlay}
              aria-label={audio.isPlaying ? 'Pause' : 'Play'}
              className="tv-focusable p-1.5 rounded-lg bg-white/15 text-white hover:bg-white/25 cursor-pointer"
            >
              {audio.isPlaying ? <Pause size={15} /> : <Play size={15} className="translate-x-[1px]" />}
            </button>
            <button
              type="button"
              onClick={onNext}
              aria-label="Next track"
              className="tv-focusable p-1.5 rounded-lg text-slate-300 hover:text-white hover:bg-white/10 cursor-pointer"
            >
              <SkipForward size={15} />
            </button>
          </div>

          <button
            type="button"
            onClick={onOpenFullPlayer}
            className="tv-focusable text-[11px] font-medium text-blue-300/90 hover:text-white px-2 py-1 rounded-md hover:bg-white/10 whitespace-nowrap shrink-0 cursor-pointer"
          >
            Expand
          </button>
        </div>
      </div>
    </div>
  );
};
