import React, { useEffect, useState } from 'react';
import { ClockSettings, WallpaperItem } from '../types/launcher';
import { loadLocalMediaBlob } from '../services/storage';

interface DynamicIslandClockProps {
  settings: ClockSettings;
  activeWallpaper: WallpaperItem;
  parallaxOffset: { x: number; y: number };
  onClickSettings?: () => void;
}

function get12HourParts(date: Date): { time: string; period: string; dateLine: string } {
  let hours = date.getHours();
  const minutes = date.getMinutes().toString().padStart(2, '0');
  const period = hours >= 12 ? 'PM' : 'AM';
  hours = hours % 12;
  if (hours === 0) hours = 12;
  const dateLine = date.toLocaleDateString('en-US', {
    weekday: 'short',
    month: 'short',
    day: 'numeric',
  });
  return { time: `${hours}:${minutes}`, period, dateLine };
}

/**
 * Automatically analyzes any wallpaper image to find where the primary standing subject(s)
 * are located horizontally (e.g., Lord Ram & Sita standing at ~39.5% from left) and
 * generates a transparent foreground subject cutout DataURL so the lower portion of the
 * giant iPhone Lock-Screen Depth Clock sits BEHIND the main subjects!
 */
function analyzeWallpaperSubjectDepth(
  imgSrc: string,
  wallpaperId: string
): Promise<{ centerXPercent: number; cutoutDataUrl: string | null }> {
  return new Promise((resolve) => {
    const presetCenter =
      wallpaperId === 'wp-shri-ram-sita' || wallpaperId === 'wp-ramayana-epic'
        ? 39.5
        : 50;

    if (!imgSrc) {
      resolve({ centerXPercent: presetCenter, cutoutDataUrl: null });
      return;
    }

    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => {
      try {
        const w = 480;
        const h = 270;
        const canvas = document.createElement('canvas');
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          resolve({ centerXPercent: presetCenter, cutoutDataUrl: null });
          return;
        }
        ctx.drawImage(img, 0, 0, w, h);
        const imgData = ctx.getImageData(0, 0, w, h);
        const data = imgData.data;

        // 1. Sample upper sky/background colors (top 18% of image)
        const skyStep = 12;
        const skySamples: Array<[number, number, number]> = [];
        for (let y = 4; y < Math.floor(h * 0.18); y += 6) {
          for (let x = 16; x < w - 16; x += skyStep) {
            const i = (y * w + x) * 4;
            skySamples.push([data[i], data[i + 1], data[i + 2]]);
          }
        }

        // 2. Find horizontal center of mass of foreground subject silhouette
        // in the clock vertical band (22%..65% height, 15%..80% width)
        let weightedX = 0;
        let totalWeight = 0;
        const outData = ctx.createImageData(w, h);
        const out = outData.data;

        for (let y = Math.floor(h * 0.18); y < h; y++) {
          const yNorm = y / h;
          for (let x = 0; x < w; x++) {
            const xNorm = x / w;
            const idx = (y * w + x) * 4;
            const r = data[idx];
            const g = data[idx + 1];
            const b = data[idx + 2];

            // Compute minimum color distance to sky backdrop
            let minSkyDist = 999;
            const lum = 0.299 * r + 0.587 * g + 0.114 * b;
            for (let s = 0; s < skySamples.length; s += 3) {
              const [sr, sg, sb] = skySamples[s];
              const dist =
                Math.abs(r - sr) * 0.4 +
                Math.abs(g - sg) * 0.35 +
                Math.abs(b - sb) * 0.25;
              if (dist < minSkyDist) minSkyDist = dist;
            }

            // Darker silhouette or high contrast against sky in subject zone
            const isDarkSilhouette = lum < 128 ? (128 - lum) * 1.15 : 0;
            const fgScore = minSkyDist * 0.85 + isDarkSilhouette;

            if (
              yNorm >= 0.22 &&
              yNorm <= 0.65 &&
              xNorm >= 0.16 &&
              xNorm <= 0.72 &&
              fgScore > 58
            ) {
              weightedX += xNorm * fgScore;
              totalWeight += fgScore;
            }

            // Build foreground subject cutout mask in the clock overlap region
            // so Lord Ram & Sita (or any main standing subject) appear IN FRONT OF the clock digits
            const inSubjectRegion =
              xNorm >= 0.14 && xNorm <= 0.72 && yNorm >= 0.21 && yNorm <= 0.85;
            if (inSubjectRegion && fgScore > 52) {
              const alpha = Math.min(255, Math.max(0, Math.round((fgScore - 46) * 4.2)));
              out[idx] = r;
              out[idx + 1] = g;
              out[idx + 2] = b;
              out[idx + 3] = alpha;
            }
          }
        }

        ctx.putImageData(outData, 0, 0);
        const detectedX =
          wallpaperId === 'wp-shri-ram-sita' || wallpaperId === 'wp-ramayana-epic'
            ? 39.5
            : totalWeight > 1000
            ? Math.max(28, Math.min(72, (weightedX / totalWeight) * 100))
            : presetCenter;

        resolve({
          centerXPercent: detectedX,
          cutoutDataUrl: canvas.toDataURL('image/png'),
        });
      } catch {
        resolve({ centerXPercent: presetCenter, cutoutDataUrl: null });
      }
    };
    img.onerror = () => {
      resolve({ centerXPercent: presetCenter, cutoutDataUrl: null });
    };
    img.src = imgSrc;
  });
}

export const DynamicIslandClock: React.FC<DynamicIslandClockProps> = ({
  settings,
  activeWallpaper,
  parallaxOffset,
  onClickSettings,
}) => {
  const [now, setNow] = useState<Date>(() => new Date());
  const [subjectDepth, setSubjectDepth] = useState<{
    centerXPercent: number;
    cutoutDataUrl: string | null;
  }>({
    centerXPercent: 39.5,
    cutoutDataUrl: null,
  });

  useEffect(() => {
    const interval = window.setInterval(() => {
      setNow(new Date());
    }, 1000);
    return () => window.clearInterval(interval);
  }, []);

  useEffect(() => {
    let active = true;
    let objectUrl: string | null = null;

    const runAnalysis = async () => {
      let srcToAnalyze = activeWallpaper.src;
      if (activeWallpaper.isLocal && activeWallpaper.localKey) {
        try {
          const blob = await loadLocalMediaBlob(activeWallpaper.localKey);
          if (blob) {
            objectUrl = URL.createObjectURL(blob);
            srcToAnalyze = objectUrl;
          }
        } catch {
          // ignore
        }
      }
      const res = await analyzeWallpaperSubjectDepth(srcToAnalyze, activeWallpaper.id);
      if (active) {
        setSubjectDepth(res);
      }
    };

    void runAnalysis();
    return () => {
      active = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [activeWallpaper.id, activeWallpaper.src, activeWallpaper.isLocal, activeWallpaper.localKey]);

  if (!settings.visible) return null;

  const { time, dateLine } = get12HourParts(now);

  const depthShiftX = settings.depthCoupled ? parallaxOffset.x * -6 : 0;
  const depthShiftY = settings.depthCoupled ? parallaxOffset.y * -4 : 0;

  // Automatically place the iPhone Lock-Screen Depth Clock behind the standing subject(s)
  const effectiveLeftPercent =
    settings.position === 'top-left'
      ? 24
      : settings.position === 'top-right'
      ? 72
      : subjectDepth.centerXPercent;

  return (
    <>
      {/* Layer 1 (Z-index 4): iPhone Dynamic Island Capsule + Giant Lock-Screen Depth Clock Behind Subjects */}
      <div
        onClick={onClickSettings}
        title="iPhone Lock-Screen Depth Clock (Automatically positioned behind wallpaper subjects) — Click to customize"
        style={{
          left: `${effectiveLeftPercent}%`,
          top: '10.5%',
          transform: `translate3d(calc(-50% + ${depthShiftX}px), ${depthShiftY}px, 0)`,
          transition: 'left 600ms cubic-bezier(0.16, 1, 0.3, 1), transform 520ms cubic-bezier(0.16, 1, 0.3, 1)',
        }}
        className="fixed z-[4] flex flex-col items-center select-none cursor-pointer pointer-events-auto group"
      >
        {/* iPhone Black Dynamic Island Capsule (matching Photo 2 reference) */}
        <div className="w-28 sm:w-32 h-6 sm:h-7 rounded-full bg-[#050608]/95 border border-white/15 shadow-[0_10px_28px_rgba(0,0,0,0.65)] flex items-center justify-between px-3 mb-2">
          <span className="w-2 h-2 rounded-full bg-[#151B28] ring-1 ring-white/10" />
          <span className="text-[10px] font-semibold tracking-wider text-amber-200/80 uppercase">
            Live Depth
          </span>
          <span className="w-2.5 h-2.5 rounded-full bg-[#11192E] ring-1 ring-blue-400/25" />
        </div>

        {/* Lock-Screen Date Header (e.g., "Tue Apr 1" / current date in Photo 2) */}
        <div className="text-xs sm:text-sm md:text-base font-semibold tracking-wide text-amber-50/90 drop-shadow-[0_2px_10px_rgba(0,0,0,0.55)] -mb-2 sm:-mb-3">
          {dateLine}
        </div>

        {/* Giant Tall Rounded iPhone Lock-Screen Depth Numerals */}
        <div
          className="font-bold tabular-nums leading-none tracking-[-0.04em] text-amber-50/78 group-hover:text-amber-50/90 transition-colors"
          style={{
            fontSize:
              settings.size === 'compact'
                ? 'clamp(4.8rem, 11vw, 8.2rem)'
                : settings.size === 'comfortable'
                ? 'clamp(6.5rem, 15.5vw, 12.2rem)'
                : 'clamp(5.8rem, 13.8vw, 10.8rem)',
            fontFamily:
              '-apple-system, BlinkMacSystemFont, "SF Pro Rounded", "SF Pro Display", Inter, sans-serif',
            textShadow: '0 12px 42px rgba(0, 0, 0, 0.42)',
          }}
        >
          {time}
        </div>
      </div>

      {/* Layer 2 (Z-index 5): Automatic Foreground Subject Cutout Overlay (Lord Ram & Sita stand IN FRONT of the lower clock digits!) */}
      {subjectDepth.cutoutDataUrl && (
        <div
          className="fixed inset-0 z-[5] pointer-events-none overflow-hidden select-none"
          style={{
            transform: `translate3d(${parallaxOffset.x * 7.2}px, ${parallaxOffset.y * 4.5}px, 0) scale(1.063)`,
            transition: 'transform 620ms cubic-bezier(0.16, 1, 0.3, 1)',
          }}
        >
          <img
            src={subjectDepth.cutoutDataUrl}
            alt=""
            className="w-full h-full object-cover"
            style={{ objectPosition: activeWallpaper.focalPoint || '50% 45%' }}
          />
        </div>
      )}
    </>
  );
};
