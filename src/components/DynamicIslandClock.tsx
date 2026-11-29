import React, { useEffect, useState } from 'react';
import { ClockSettings, WallpaperItem } from '../types/launcher';

interface DynamicIslandClockProps {
  settings: ClockSettings;
  activeWallpaper: WallpaperItem;
  parallaxOffset: { x: number; y: number };
  onClickSettings?: () => void;
}

function get12HourParts(date: Date): { time: string; period: string } {
  let hours = date.getHours();
  const minutes = date.getMinutes().toString().padStart(2, '0');
  const period = hours >= 12 ? 'PM' : 'AM';
  hours = hours % 12;
  if (hours === 0) hours = 12;
  return { time: `${hours}:${minutes}`, period };
}

export const DynamicIslandClock: React.FC<DynamicIslandClockProps> = ({
  settings,
  activeWallpaper,
  parallaxOffset,
  onClickSettings,
}) => {
  const [now, setNow] = useState<Date>(() => new Date());
  const [tickKey, setTickKey] = useState(0);

  useEffect(() => {
    const interval = window.setInterval(() => {
      const next = new Date();
      setNow((prev) => {
        if (prev.getMinutes() !== next.getMinutes()) {
          setTickKey((k) => k + 1);
        }
        return next;
      });
    }, 1000);
    return () => window.clearInterval(interval);
  }, []);

  if (!settings.visible) return null;

  const { time, period } = get12HourParts(now);

  // Adaptive wallpaper-aware placement avoids important subjects, faces, and bottom favorites dock
  const effectiveAnchor =
    settings.position === 'auto' ? activeWallpaper.safeClockAnchor : settings.position;

  const positionClass: Record<Exclude<ClockSettings['position'], 'auto'>, string> = {
    'top-right': 'top-20 right-12',
    'top-left': 'top-20 left-12',
    'top-center': 'top-20 left-1/2 -translate-x-1/2',
    'middle-right': 'top-1/3 right-12 -translate-y-1/2',
  };

  const sizeClass: Record<ClockSettings['size'], string> = {
    compact: 'px-4 py-2 text-lg',
    medium: 'px-5 py-2.5 text-2xl',
    comfortable: 'px-6 py-3 text-3xl',
  };

  const radiusClass: Record<ClockSettings['cornerShape'], string> = {
    pill: 'rounded-full',
    squircle: 'rounded-[22px]',
    rounded: 'rounded-2xl',
  };

  const textToneClass: Record<ClockSettings['textStyle'], string> = {
    crisp: 'text-white font-semibold',
    soft: 'text-slate-100/90 font-medium',
    luminous: 'text-blue-50 font-semibold drop-shadow-[0_0_12px_rgba(147,197,253,0.45)]',
  };

  const depthShiftX = settings.depthCoupled ? parallaxOffset.x * -5 : 0;
  const depthShiftY = settings.depthCoupled ? parallaxOffset.y * -4 : 0;

  const adaptiveTint =
    settings.wallpaperAdaptive && activeWallpaper.category === 'festival'
      ? `rgba(24, 18, 14, ${settings.glassOpacity})`
      : `rgba(10, 15, 28, ${settings.glassOpacity})`;

  return (
    <button
      type="button"
      onClick={onClickSettings}
      title="Dynamic Island Clock — Click to customize in Settings"
      aria-label={`Current time ${time} ${period}`}
      className={`fixed z-20 ${positionClass[effectiveAnchor]} ${sizeClass[settings.size]} ${radiusClass[settings.cornerShape]} tv-focusable flex items-baseline gap-1.5 select-none cursor-pointer`}
      style={{
        backgroundColor: adaptiveTint,
        backdropFilter: `blur(${settings.blurIntensity}px) saturate(140%)`,
        WebkitBackdropFilter: `blur(${settings.blurIntensity}px) saturate(140%)`,
        border: `1px solid rgba(255, 255, 255, ${settings.borderOpacity})`,
        boxShadow: `0 16px 38px rgba(0, 0, 0, ${settings.shadowIntensity * 0.65}), 0 0 ${Math.round(
          settings.glowIntensity * 32
        )}px rgba(96, 165, 250, ${settings.glowIntensity * 0.35})`,
        transform: `translate3d(${depthShiftX}px, ${depthShiftY}px, 0)`,
        transition:
          'transform 520ms cubic-bezier(0.16, 1, 0.3, 1), background-color 300ms ease, box-shadow 300ms ease',
      }}
    >
      <span
        key={tickKey}
        className={`tabular-nums tracking-tight ${textToneClass[settings.textStyle]} ${
          settings.animationStyle === 'slide'
            ? 'animate-[fadeSlide_260ms_ease-out]'
            : settings.animationStyle === 'fade'
            ? 'animate-[fadeIn_260ms_ease-out]'
            : ''
        }`}
        style={{ fontFamily: 'var(--font-display)' }}
      >
        {time}
      </span>
      <span className="text-[0.58em] font-medium tracking-wider text-slate-300/85 tabular-nums">
        {period}
      </span>
    </button>
  );
};
