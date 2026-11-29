import React, { useEffect, useState } from 'react';
import {
  Play,
  Film,
  Clapperboard,
  Server,
  Music,
  Library,
  Star,
  Tv,
  Disc,
  Box,
  Headphones,
  Folder,
  Gamepad2,
  Sparkles,
} from 'lucide-react';
import { AppEntry, IconShapeOption, IconSizeOption } from '../types/launcher';
import { loadLocalMediaBlob } from '../services/storage';

interface AppIconTileProps {
  app: AppEntry;
  size: IconSizeOption;
  shape: IconShapeOption;
  customIconUrl?: string | null;
  focused?: boolean;
}

const SIZE_MAP: Record<IconSizeOption, { box: string; icon: number }> = {
  compact: { box: 'w-20 h-16', icon: 24 },
  standard: { box: 'w-28 h-20', icon: 28 },
  large: { box: 'w-32 h-24', icon: 34 },
};

const SHAPE_MAP: Record<IconShapeOption, string> = {
  squircle: 'rounded-[22px]',
  rounded: 'rounded-2xl',
  circle: 'rounded-full',
};

function renderBrandEmblem(app: AppEntry, iconSize: number) {
  const lower = app.name.toLowerCase();

  if (lower.includes('youtube') && !lower.includes('music')) {
    return (
      <div className="flex flex-col items-center gap-1">
        <div className="w-11 h-7 rounded-lg bg-[#FF0000] shadow-[0_4px_14px_rgba(255,0,0,0.55)] flex items-center justify-center">
          <Play size={15} className="text-white fill-white translate-x-[1px]" />
        </div>
        <span className="text-[11px] font-bold tracking-tight text-white/95">YouTube</span>
      </div>
    );
  }

  if (lower.includes('netflix')) {
    return (
      <div className="flex flex-col items-center justify-center">
        <span
          className="text-3xl font-black tracking-tighter text-[#E50914] drop-shadow-[0_4px_14px_rgba(229,9,20,0.65)]"
          style={{ fontFamily: 'Impact, "Arial Black", sans-serif' }}
        >
          N
        </span>
      </div>
    );
  }

  if (lower.includes('prime')) {
    return (
      <div className="flex flex-col items-center justify-center gap-0.5">
        <span className="text-xs font-extrabold tracking-tight text-white">prime video</span>
        <div className="w-9 h-1.5 rounded-full bg-[#00A8E1] shadow-[0_0_10px_#00A8E1]" />
      </div>
    );
  }

  if (lower.includes('disney')) {
    return (
      <div className="flex flex-col items-center justify-center gap-0.5">
        <span className="text-xs font-bold tracking-tight text-blue-100">Disney+</span>
        <span className="text-[10px] font-semibold text-amber-300/95">hotstar</span>
      </div>
    );
  }

  if (lower.includes('jiohotstar') || lower.includes('jio')) {
    return (
      <div className="flex flex-col items-center justify-center gap-0.5">
        <div className="w-7 h-7 rounded-xl bg-gradient-to-tr from-pink-600 via-purple-600 to-amber-400 flex items-center justify-center shadow-md">
          <Star size={15} className="text-white fill-amber-200" />
        </div>
        <span className="text-[10px] font-bold text-white/95">JioHotstar</span>
      </div>
    );
  }

  if (lower.includes('zee5')) {
    return (
      <div className="flex items-center justify-center gap-1">
        <span className="text-sm font-black tracking-tight text-white">ZEE5</span>
      </div>
    );
  }

  if (lower.includes('game')) {
    return (
      <div className="flex flex-col items-center justify-center gap-1">
        <Gamepad2 size={24} className="text-cyan-300 drop-shadow-[0_0_10px_rgba(103,232,249,0.5)]" />
      </div>
    );
  }

  const props = { size: iconSize, strokeWidth: 1.8, className: 'text-white/95' };
  switch (app.glyph) {
    case 'play-tv':
      return <Play {...props} />;
    case 'film':
      return <Film {...props} />;
    case 'clapper':
      return <Clapperboard {...props} />;
    case 'server':
      return <Server {...props} />;
    case 'music':
      return <Music {...props} />;
    case 'library':
      return <Library {...props} />;
    case 'star':
      return <Star {...props} />;
    case 'tv':
      return <Tv {...props} />;
    case 'disc':
      return <Disc {...props} />;
    case 'box':
      return <Box {...props} />;
    case 'headphones':
      return <Headphones {...props} />;
    case 'folder':
      return <Folder {...props} />;
    default:
      return <Sparkles {...props} />;
  }
}

export const AppIconTile: React.FC<AppIconTileProps> = ({
  app,
  size,
  shape,
  customIconUrl,
  focused = false,
}) => {
  const [resolvedUrl, setResolvedUrl] = useState<string | null>(customIconUrl ?? null);
  const [imgFailed, setImgFailed] = useState(false);

  useEffect(() => {
    let active = true;
    let createdUrl: string | null = null;

    if (customIconUrl) {
      setResolvedUrl(customIconUrl);
      setImgFailed(false);
      return;
    }

    if (!app.customIconKey) {
      setResolvedUrl(null);
      setImgFailed(false);
      return;
    }

    loadLocalMediaBlob(app.customIconKey)
      .then((blob) => {
        if (!active) return;
        if (blob) {
          createdUrl = URL.createObjectURL(blob);
          setResolvedUrl(createdUrl);
          setImgFailed(false);
        } else {
          setResolvedUrl(null);
        }
      })
      .catch(() => {
        if (active) setResolvedUrl(null);
      });

    return () => {
      active = false;
      if (createdUrl) URL.revokeObjectURL(createdUrl);
    };
  }, [app.customIconKey, customIconUrl]);

  const dims = SIZE_MAP[size];
  const radius = SHAPE_MAP[shape];

  return (
    <div
      className={`${dims.box} ${radius} relative overflow-hidden flex items-center justify-center shrink-0 select-none transition-all duration-200`}
      style={{
        background:
          resolvedUrl && !imgFailed
            ? '#0B101B'
            : `radial-gradient(circle at 50% 35%, ${app.accentColor}44 0%, rgba(20, 24, 34, 0.82) 72%, rgba(12, 15, 22, 0.92) 100%)`,
        backdropFilter: 'blur(20px) saturate(140%)',
        WebkitBackdropFilter: 'blur(20px) saturate(140%)',
        border: focused
          ? '2px solid rgba(165, 243, 252, 0.96)'
          : '1px solid rgba(255, 255, 255, 0.22)',
        boxShadow: focused
          ? `0 0 26px rgba(103, 232, 249, 0.55), 0 14px 32px rgba(0, 0, 0, 0.65), inset 0 1px 1px rgba(255, 255, 255, 0.45)`
          : '0 10px 24px rgba(0, 0, 0, 0.45), inset 0 1px 1px rgba(255, 255, 255, 0.25)',
      }}
    >
      {resolvedUrl && !imgFailed ? (
        <img
          src={resolvedUrl}
          alt={app.customLabel || app.name}
          referrerPolicy="no-referrer"
          onError={() => setImgFailed(true)}
          className="w-full h-full object-cover"
        />
      ) : (
        <>
          {/* 3D tvOS Frosted Glass Upper Specular Bevel Highlight (Photo 3 & 4) */}
          <div
            className="absolute inset-0 pointer-events-none"
            style={{
              background:
                'linear-gradient(155deg, rgba(255,255,255,0.26) 0%, rgba(255,255,255,0.05) 38%, transparent 65%)',
            }}
          />
          <div className="relative z-10">{renderBrandEmblem(app, dims.icon)}</div>
        </>
      )}
    </div>
  );
};
