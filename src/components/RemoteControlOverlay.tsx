import React from 'react';
import {
  ChevronUp,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Home,
  ArrowLeft,
  Mic,
  Monitor,
  Music,
  X,
} from 'lucide-react';

interface RemoteControlOverlayProps {
  open: boolean;
  onClose: () => void;
  onPressKey: (key: string) => void;
  onHome: () => void;
  onBack: () => void;
  onVoice: () => void;
  onScreensaver: () => void;
  onMusic: () => void;
}

export const RemoteControlOverlay: React.FC<RemoteControlOverlayProps> = ({
  open,
  onClose,
  onPressKey,
  onHome,
  onBack,
  onVoice,
  onScreensaver,
  onMusic,
}) => {
  if (!open) return null;

  return (
    <div className="fixed bottom-6 right-6 z-50 w-52 rounded-[32px] bg-[#0B101B]/92 backdrop-blur-2xl border border-white/15 p-4 shadow-[0_24px_60px_rgba(0,0,0,0.7)] space-y-4">
      <div className="flex items-center justify-between px-1">
        <span className="text-xs font-medium text-slate-300">Mi TV Remote</span>
        <button
          type="button"
          onClick={onClose}
          aria-label="Hide remote overlay"
          className="p-1 rounded-lg text-slate-400 hover:text-white hover:bg-white/10 cursor-pointer"
        >
          <X size={14} />
        </button>
      </div>

      {/* D-Pad Ring */}
      <div className="relative w-36 h-36 mx-auto rounded-full bg-white/[0.06] border border-white/12 flex items-center justify-center">
        <button
          type="button"
          onClick={() => onPressKey('ArrowUp')}
          aria-label="D-Pad Up"
          className="absolute top-1.5 left-1/2 -translate-x-1/2 p-2 rounded-full text-slate-200 hover:bg-white/15 cursor-pointer"
        >
          <ChevronUp size={18} />
        </button>
        <button
          type="button"
          onClick={() => onPressKey('ArrowDown')}
          aria-label="D-Pad Down"
          className="absolute bottom-1.5 left-1/2 -translate-x-1/2 p-2 rounded-full text-slate-200 hover:bg-white/15 cursor-pointer"
        >
          <ChevronDown size={18} />
        </button>
        <button
          type="button"
          onClick={() => onPressKey('ArrowLeft')}
          aria-label="D-Pad Left"
          className="absolute left-1.5 top-1/2 -translate-y-1/2 p-2 rounded-full text-slate-200 hover:bg-white/15 cursor-pointer"
        >
          <ChevronLeft size={18} />
        </button>
        <button
          type="button"
          onClick={() => onPressKey('ArrowRight')}
          aria-label="D-Pad Right"
          className="absolute right-1.5 top-1/2 -translate-y-1/2 p-2 rounded-full text-slate-200 hover:bg-white/15 cursor-pointer"
        >
          <ChevronRight size={18} />
        </button>

        <button
          type="button"
          onClick={() => onPressKey('Enter')}
          className="w-14 h-14 rounded-full bg-white/15 hover:bg-white/25 border border-white/20 text-xs font-semibold text-white cursor-pointer"
        >
          OK
        </button>
      </div>

      {/* Navigation & Media Keys */}
      <div className="grid grid-cols-3 gap-2">
        <button
          type="button"
          onClick={onBack}
          title="Back (Esc)"
          className="py-2 rounded-xl bg-white/8 hover:bg-white/16 text-slate-200 flex items-center justify-center cursor-pointer"
        >
          <ArrowLeft size={15} />
        </button>
        <button
          type="button"
          onClick={onHome}
          title="Home"
          className="py-2 rounded-xl bg-white/8 hover:bg-white/16 text-slate-200 flex items-center justify-center cursor-pointer"
        >
          <Home size={15} />
        </button>
        <button
          type="button"
          onClick={onVoice}
          title="Voice (V)"
          className="py-2 rounded-xl bg-blue-600/35 hover:bg-blue-600/55 text-blue-100 flex items-center justify-center cursor-pointer"
        >
          <Mic size={15} />
        </button>
      </div>

      <div className="grid grid-cols-2 gap-2">
        <button
          type="button"
          onClick={onMusic}
          className="py-2 rounded-xl bg-white/6 hover:bg-white/14 text-[11px] text-slate-200 inline-flex items-center justify-center gap-1.5 cursor-pointer"
        >
          <Music size={13} />
          <span>Player</span>
        </button>
        <button
          type="button"
          onClick={onScreensaver}
          className="py-2 rounded-xl bg-white/6 hover:bg-white/14 text-[11px] text-slate-200 inline-flex items-center justify-center gap-1.5 cursor-pointer"
        >
          <Monitor size={13} />
          <span>Idle Art</span>
        </button>
      </div>
    </div>
  );
};
