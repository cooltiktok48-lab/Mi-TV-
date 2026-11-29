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
  Sparkles,
} from 'lucide-react';
import { AppEntry, IconShapeOption, IconSizeOption } from '../types/launcher';
import { loadLocalMediaBlob } from '../services/storage';

interface AppIconTileProps {
  app: AppEntry;
  size: IconSizeOption;
  shape: IconShapeOption;
  customIconUrl?: string | null;
}

const SIZE_MAP: Record<IconSizeOption, { box: string; icon: number }> = {
  compact: { box: 'w-14 h-14', icon: 24 },
  standard: { box: 'w-16 h-16', icon: 28 },
  large: { box: 'w-20 h-20', icon: 34 },
};

const SHAPE_MAP: Record<IconShapeOption, string> = {
  squircle: 'rounded-[22px]',
  rounded: 'rounded-xl',
  circle: 'rounded-full',
};

function renderGlyph(glyph: string, size: number) {
  const props = { size, strokeWidth: 1.75, className: 'text-white/95' };
  switch (glyph) {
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

export const AppIconTile: React.FC<AppIconTileProps> = ({ app, size, shape, customIconUrl }) => {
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
      className={`${dims.box} ${radius} relative overflow-hidden flex items-center justify-center border border-white/15 shadow-lg shrink-0 select-none`}
      style={{
        background: resolvedUrl && !imgFailed
          ? '#0B101B'
          : `radial-gradient(circle at 28% 20%, ${app.accentColor}CC, #0B101B 85%)`,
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
          <div
            className="absolute inset-0 opacity-25 pointer-events-none"
            style={{
              background: 'linear-gradient(145deg, rgba(255,255,255,0.45) 0%, transparent 55%)',
            }}
          />
          {renderGlyph(app.glyph, dims.icon)}
        </>
      )}
    </div>
  );
};
