import React, { useEffect, useState } from 'react';
import { DepthSettings, WallpaperItem, WallpaperSettings } from '../types/launcher';
import { loadLocalMediaBlob } from '../services/storage';

interface WallpaperBackdropProps {
  wallpaper: WallpaperItem;
  settings: WallpaperSettings;
  depth: DepthSettings;
  parallaxOffset: { x: number; y: number };
  screensaverActive: boolean;
  dimOverride?: number;
  blurOverride?: number;
}

export const WallpaperBackdrop: React.FC<WallpaperBackdropProps> = ({
  wallpaper,
  settings,
  depth,
  parallaxOffset,
  screensaverActive,
  dimOverride,
  blurOverride,
}) => {
  const [resolvedSrc, setResolvedSrc] = useState<string>(wallpaper.src);
  const [imgError, setImgError] = useState(false);

  useEffect(() => {
    let active = true;
    let objectUrl: string | null = null;
    setImgError(false);

    if (wallpaper.isLocal && wallpaper.localKey) {
      loadLocalMediaBlob(wallpaper.localKey)
        .then((blob) => {
          if (!active) return;
          if (blob) {
            objectUrl = URL.createObjectURL(blob);
            setResolvedSrc(objectUrl);
          } else {
            setImgError(true);
          }
        })
        .catch(() => {
          if (active) setImgError(true);
        });
    } else {
      setResolvedSrc(wallpaper.src);
    }

    return () => {
      active = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [wallpaper.id, wallpaper.src, wallpaper.isLocal, wallpaper.localKey]);

  const intensityFactor = depth.enabled ? depth.intensity / 100 : 0;
  // Restrained, stable 2.5D parallax bounds (never shaking or nauseating on large TV screens)
  const translateX = parallaxOffset.x * 16 * intensityFactor;
  const translateY = parallaxOffset.y * 10 * intensityFactor;
  const scaleBase =
    settings.scaleMode === 'cinematic-crop'
      ? 1.12
      : depth.enabled
      ? 1.05 + intensityFactor * 0.03
      : 1.0;

  const blurPx = blurOverride !== undefined ? blurOverride : settings.blurPx;
  const dimAlpha = screensaverActive
    ? 0.04
    : dimOverride !== undefined
    ? dimOverride
    : settings.dimOverlay;

  const [fx, fy] = wallpaper.focalPoint.split(' ');
  const parsedY = parseFloat(fy || '50') + settings.focalOffsetY;
  const objectPosition = `${fx || '50%'} ${Math.max(0, Math.min(100, parsedY))}%`;

  const transitionMs =
    settings.transitionStyle === 'dissolve'
      ? 900
      : settings.transitionStyle === 'depth-shift'
      ? 720
      : 550;

  return (
    <div className="fixed inset-0 z-0 overflow-hidden bg-[#05070C] select-none pointer-events-none">
      {/* Primary Background Plane */}
      <div
        className="absolute inset-0 will-change-transform"
        style={{
          transform: `translate3d(${translateX}px, ${translateY}px, 0) scale(${scaleBase})`,
          transition: `transform 620ms cubic-bezier(0.16, 1, 0.3, 1), filter ${transitionMs}ms ease`,
          filter: blurPx > 0 ? `blur(${blurPx}px)` : undefined,
        }}
      >
        {!imgError && resolvedSrc ? (
          <img
            key={wallpaper.id}
            src={resolvedSrc}
            alt={wallpaper.title}
            referrerPolicy="no-referrer"
            onError={() => setImgError(true)}
            className={`w-full h-full ${
              settings.scaleMode === 'contain' ? 'object-contain' : 'object-cover'
            } transition-opacity duration-700`}
            style={{ objectPosition }}
          />
        ) : (
          <div
            className="w-full h-full"
            style={{
              background:
                'radial-gradient(ellipse at 30% 25%, #172554 0%, #090D16 55%, #05070C 100%)',
            }}
          />
        )}
      </div>

      {/* Subtle 2.5D Atmospheric Foreground Depth Layer (only when depth separation is active) */}
      {depth.enabled && depth.foregroundSeparation && (
        <div
          className="absolute inset-0 will-change-transform"
          style={{
            transform: `translate3d(${translateX * -0.45}px, ${translateY * -0.45}px, 0)`,
            transition: 'transform 680ms cubic-bezier(0.16, 1, 0.3, 1)',
            background:
              wallpaper.depthProfile === 'studio'
                ? 'radial-gradient(circle at 50% 45%, transparent 45%, rgba(5,7,12,0.42) 100%)'
                : 'radial-gradient(ellipse at 50% 38%, transparent 50%, rgba(5,7,12,0.36) 100%)',
          }}
        />
      )}

      {/* Measured contrast scrim for TV UI readability — lifts cleanly during Wallpaper-Only Screensaver */}
      <div
        className="absolute inset-0 transition-opacity duration-700"
        style={{
          opacity: screensaverActive ? 0 : 1,
          background: `linear-gradient(180deg, rgba(5,7,12,${0.48 + dimAlpha * 0.4}) 0%, rgba(5,7,12,${dimAlpha}) 42%, rgba(5,7,12,${0.76 + dimAlpha * 0.3}) 100%)`,
        }}
      />
    </div>
  );
};
