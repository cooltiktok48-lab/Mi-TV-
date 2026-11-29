import React, { useRef, useState } from 'react';
import {
  Palette,
  Home,
  Image as ImageIcon,
  Grid,
  Users,
  Music,
  Search,
  Mic,
  Settings,
  Wifi,
  Sliders,
  Download,
  Upload,
  RotateCcw,
  FileCode2,
  Terminal,
  AlertCircle,
  Check,
} from 'lucide-react';
import {
  AppearanceSettings,
  ClockAnchor,
  ClockAnimationStyle,
  ClockCornerShape,
  ClockSettings,
  ClockSize,
  ClockTextStyle,
  DepthSettings,
  DrawerSettings,
  FocusAnimationOption,
  HomeLayoutSettings,
  IconShapeOption,
  IconSizeOption,
  LauncherProfile,
  LauncherState,
  MusicSettings,
  OpenAnimationOption,
  SearchSettings,
  VoiceSettings,
  WallpaperCategory,
  WallpaperItem,
  WallpaperSettings,
} from '../types/launcher';
import { WallpaperManagerPanel } from './WallpaperManagerPanel';
import {
  ANDROID_TV_PROJECT_FILES,
  downloadAndroidTvProjectZip,
} from '../androidProject/projectFiles';
import { exportSettingsBackup, parseSettingsBackup } from '../services/storage';

export type SettingsSectionId =
  | 'appearance'
  | 'home'
  | 'wallpapers'
  | 'apps'
  | 'profiles'
  | 'music'
  | 'search'
  | 'voice'
  | 'system';

interface SettingsViewProps {
  initialSection?: SettingsSectionId;
  state: LauncherState;
  profile: LauncherProfile;
  wallpapers: WallpaperItem[];
  onUpdateProfile: (updater: (p: LauncherProfile) => LauncherProfile) => void;
  onApplyWallpaper: (id: string) => void;
  onNextWallpaper: () => void;
  onPrevWallpaper: () => void;
  onToggleFavoriteWallpaper: (id: string) => void;
  onUploadLocalWallpapers: (files: FileList, category: WallpaperCategory) => Promise<void>;
  onDeleteLocalWallpaper: (id: string) => Promise<void>;
  onEnterScreensaver: () => void;
  onOpenProfilesModal: () => void;
  onOpenMusicPlayer: () => void;
  onImportLocalAudio: (files: FileList) => Promise<void>;
  onClearVoiceHistory: () => void;
  onRestoreState: (nextState: LauncherState) => void;
  onResetAllSettings: () => void;
}

const SECTIONS: { id: SettingsSectionId; label: string; icon: React.ReactNode }[] = [
  { id: 'appearance', label: 'Appearance', icon: <Palette size={16} /> },
  { id: 'home', label: 'Home & Clock', icon: <Home size={16} /> },
  { id: 'wallpapers', label: 'Wallpapers', icon: <ImageIcon size={16} /> },
  { id: 'apps', label: 'Apps', icon: <Grid size={16} /> },
  { id: 'profiles', label: 'Profiles', icon: <Users size={16} /> },
  { id: 'music', label: 'Music', icon: <Music size={16} /> },
  { id: 'search', label: 'Search', icon: <Search size={16} /> },
  { id: 'voice', label: 'Voice', icon: <Mic size={16} /> },
  { id: 'system', label: 'System & APK', icon: <Settings size={16} /> },
];

export const SettingsView: React.FC<SettingsViewProps> = ({
  initialSection = 'appearance',
  state,
  profile,
  wallpapers,
  onUpdateProfile,
  onApplyWallpaper,
  onNextWallpaper,
  onPrevWallpaper,
  onToggleFavoriteWallpaper,
  onUploadLocalWallpapers,
  onDeleteLocalWallpaper,
  onEnterScreensaver,
  onOpenProfilesModal,
  onOpenMusicPlayer,
  onImportLocalAudio,
  onClearVoiceHistory,
  onRestoreState,
  onResetAllSettings,
}) => {
  const [section, setSection] = useState<SettingsSectionId>(initialSection);
  const [quickSettingsNotice, setQuickSettingsNotice] = useState<string | null>(null);
  const [selectedCodePath, setSelectedCodePath] = useState<string>(ANDROID_TV_PROJECT_FILES[5].path);
  const [zipDownloading, setZipDownloading] = useState(false);
  const [backupNotice, setBackupNotice] = useState<string | null>(null);
  const [confirmReset, setConfirmReset] = useState(false);

  const backupInputRef = useRef<HTMLInputElement | null>(null);
  const musicInputRef = useRef<HTMLInputElement | null>(null);

  const patchAppearance = (patch: Partial<AppearanceSettings>) =>
    onUpdateProfile((p) => ({ ...p, appearance: { ...p.appearance, ...patch } }));

  const patchClock = (patch: Partial<ClockSettings>) =>
    onUpdateProfile((p) => ({ ...p, clock: { ...p.clock, ...patch } }));

  const patchHomeLayout = (patch: Partial<HomeLayoutSettings>) =>
    onUpdateProfile((p) => ({ ...p, homeLayout: { ...p.homeLayout, ...patch } }));

  const patchWallpaper = (patch: Partial<WallpaperSettings>) =>
    onUpdateProfile((p) => ({ ...p, wallpaper: { ...p.wallpaper, ...patch } }));

  const patchDepth = (patch: Partial<DepthSettings>) =>
    onUpdateProfile((p) => ({ ...p, depth: { ...p.depth, ...patch } }));

  const patchDrawer = (patch: Partial<DrawerSettings>) =>
    onUpdateProfile((p) => ({ ...p, drawer: { ...p.drawer, ...patch } }));

  const patchMusic = (patch: Partial<MusicSettings>) =>
    onUpdateProfile((p) => ({ ...p, music: { ...p.music, ...patch } }));

  const patchSearch = (patch: Partial<SearchSettings>) =>
    onUpdateProfile((p) => ({ ...p, search: { ...p.search, ...patch } }));

  const patchVoice = (patch: Partial<VoiceSettings>) =>
    onUpdateProfile((p) => ({ ...p, voice: { ...p.voice, ...patch } }));

  const handleDownloadBackup = () => {
    const content = exportSettingsBackup(state);
    const blob = new Blob([content], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `mi-cinematic-launcher-backup-${new Date().toISOString().slice(0, 10)}.json`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
    setBackupNotice('Settings backup JSON downloaded.');
  };

  const handleImportBackup = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const text = await file.text();
      const parsed = parseSettingsBackup(text);
      if (!parsed) {
        setBackupNotice('Invalid backup file format.');
      } else {
        onRestoreState(parsed);
        setBackupNotice('Launcher settings and profiles restored.');
      }
    } catch {
      setBackupNotice('Failed to read backup file.');
    }
    e.target.value = '';
  };

  const handleDownloadAndroidZip = async () => {
    setZipDownloading(true);
    try {
      await downloadAndroidTvProjectZip();
    } finally {
      setZipDownloading(false);
    }
  };

  const selectedAndroidFile =
    ANDROID_TV_PROJECT_FILES.find((f) => f.path === selectedCodePath) ?? ANDROID_TV_PROJECT_FILES[0];

  const hiddenApps = profile.apps.filter((a) => a.isHidden);

  return (
    <div className="relative z-10 h-full w-full overflow-hidden px-6 md:px-12 pt-24 pb-8">
      <div
        className="max-w-7xl mx-auto h-full rounded-[28px] overflow-hidden grid grid-cols-1 md:grid-cols-12"
        style={{
          backgroundColor: `rgba(8, 12, 22, ${Math.min(0.92, profile.appearance.glassTransparency + 0.36)})`,
          backdropFilter: 'blur(28px) saturate(135%)',
          WebkitBackdropFilter: 'blur(28px) saturate(135%)',
          border: `1px solid rgba(255, 255, 255, ${profile.appearance.borderVisibility})`,
        }}
      >
        {/* Left Navigation Column */}
        <aside className="md:col-span-3 border-b md:border-b-0 md:border-r border-white/10 p-4 md:p-5 overflow-x-auto md:overflow-y-auto flex md:flex-col gap-1.5 shrink-0">
          <div className="hidden md:block px-3 pb-3 mb-2 border-b border-white/10">
            <h1 className="text-lg font-semibold text-white tracking-tight">Launcher Settings</h1>
            <p className="text-xs text-slate-400 mt-0.5">Profile: {profile.name}</p>
          </div>
          {SECTIONS.map((s) => {
            const active = section === s.id;
            return (
              <button
                key={s.id}
                type="button"
                onClick={() => setSection(s.id)}
                className={`tv-focusable flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-sm font-medium whitespace-nowrap shrink-0 cursor-pointer transition-colors ${
                  active
                    ? 'bg-blue-600/25 text-white border border-blue-400/40'
                    : 'text-slate-300 hover:text-white hover:bg-white/6 border border-transparent'
                }`}
              >
                <span className={active ? 'text-blue-300' : 'text-slate-400'}>{s.icon}</span>
                <span>{s.label}</span>
              </button>
            );
          })}
        </aside>

        {/* Right Detail Panel */}
        <div className="md:col-span-9 p-6 md:p-8 overflow-y-auto space-y-6">
          {/* 1. APPEARANCE */}
          {section === 'appearance' && (
            <div className="space-y-6">
              <div>
                <h2 className="text-xl font-semibold text-white">Appearance</h2>
                <p className="text-xs text-slate-400 mt-1">
                  Configure frosted-glass density, borders, shadows, typography scale, and motion.
                </p>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
                <label className="block space-y-2 rounded-2xl p-4 bg-white/[0.04] border border-white/10">
                  <div className="flex justify-between text-xs text-slate-300">
                    <span>Glass Panel Transparency</span>
                    <span className="font-mono tabular-nums">
                      {Math.round(profile.appearance.glassTransparency * 100)}%
                    </span>
                  </div>
                  <input
                    type="range"
                    min={0.2}
                    max={0.8}
                    step={0.02}
                    value={profile.appearance.glassTransparency}
                    onChange={(e) => patchAppearance({ glassTransparency: Number(e.target.value) })}
                    className="w-full accent-blue-400 cursor-pointer"
                  />
                </label>

                <label className="block space-y-2 rounded-2xl p-4 bg-white/[0.04] border border-white/10">
                  <div className="flex justify-between text-xs text-slate-300">
                    <span>Glass Hairline Border Opacity</span>
                    <span className="font-mono tabular-nums">
                      {Math.round(profile.appearance.borderVisibility * 100)}%
                    </span>
                  </div>
                  <input
                    type="range"
                    min={0.06}
                    max={0.3}
                    step={0.01}
                    value={profile.appearance.borderVisibility}
                    onChange={(e) => patchAppearance({ borderVisibility: Number(e.target.value) })}
                    className="w-full accent-blue-400 cursor-pointer"
                  />
                </label>

                <div className="rounded-2xl p-4 bg-white/[0.04] border border-white/10 space-y-2">
                  <span className="text-xs text-slate-300">Accent Tone</span>
                  <div className="flex gap-2">
                    {(['sapphire', 'ice', 'amber', 'silver'] as const).map((tone) => (
                      <button
                        key={tone}
                        type="button"
                        onClick={() => patchAppearance({ accentTone: tone })}
                        className={`tv-focusable px-3 py-1.5 rounded-lg text-xs capitalize cursor-pointer ${
                          profile.appearance.accentTone === tone
                            ? 'bg-white text-slate-950 font-semibold'
                            : 'bg-white/8 text-slate-300'
                        }`}
                      >
                        {tone}
                      </button>
                    ))}
                  </div>
                </div>

                <div className="rounded-2xl p-4 bg-white/[0.04] border border-white/10 space-y-2">
                  <span className="text-xs text-slate-300">Shadow &amp; Motion</span>
                  <div className="flex flex-wrap gap-2">
                    <button
                      type="button"
                      onClick={() =>
                        patchAppearance({
                          animationsEnabled: !profile.appearance.animationsEnabled,
                        })
                      }
                      className={`tv-focusable px-3.5 py-1.5 rounded-lg text-xs cursor-pointer ${
                        profile.appearance.animationsEnabled
                          ? 'bg-blue-600 text-white'
                          : 'bg-white/8 text-slate-300'
                      }`}
                    >
                      Smooth Transitions: {profile.appearance.animationsEnabled ? 'On' : 'Off'}
                    </button>
                    <button
                      type="button"
                      onClick={() =>
                        patchAppearance({
                          fontScale:
                            profile.appearance.fontScale === 'standard' ? 'large' : 'standard',
                        })
                      }
                      className="tv-focusable px-3.5 py-1.5 rounded-lg bg-white/8 text-xs text-white cursor-pointer"
                    >
                      TV Text Scale: {profile.appearance.fontScale === 'large' ? 'Large' : 'Standard'}
                    </button>
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* 2. HOME SCREEN & DYNAMIC ISLAND CLOCK */}
          {section === 'home' && (
            <div className="space-y-6">
              <div>
                <h2 className="text-xl font-semibold text-white">Home Screen &amp; Dynamic Island Clock</h2>
                <p className="text-xs text-slate-400 mt-1">
                  12-hour AM/PM frosted-glass clock pill with adaptive subject-safe positioning (no date, day, or clutter widgets).
                </p>
              </div>

              {/* Clock Configuration Card */}
              <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-4">
                <div className="flex items-center justify-between">
                  <h3 className="text-sm font-semibold text-white">Dynamic Island Clock Pill</h3>
                  <button
                    type="button"
                    onClick={() => patchClock({ visible: !profile.clock.visible })}
                    className={`tv-focusable px-3.5 py-1.5 rounded-xl text-xs font-medium cursor-pointer ${
                      profile.clock.visible ? 'bg-blue-600 text-white' : 'bg-white/10 text-slate-300'
                    }`}
                  >
                    {profile.clock.visible ? 'Visible' : 'Hidden'}
                  </button>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
                  <label className="block space-y-1.5">
                    <span className="text-xs text-slate-300">Placement</span>
                    <select
                      value={profile.clock.position}
                      onChange={(e) => patchClock({ position: e.target.value as ClockAnchor })}
                      className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                    >
                      <option value="auto">Adaptive (Wallpaper-Aware Safe Zone)</option>
                      <option value="top-right">Top Right</option>
                      <option value="top-left">Top Left</option>
                      <option value="top-center">Top Center</option>
                      <option value="middle-right">Middle Right</option>
                    </select>
                  </label>

                  <label className="block space-y-1.5">
                    <span className="text-xs text-slate-300">Clock Size</span>
                    <select
                      value={profile.clock.size}
                      onChange={(e) => patchClock({ size: e.target.value as ClockSize })}
                      className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                    >
                      <option value="compact">Compact</option>
                      <option value="medium">Medium (Default)</option>
                      <option value="comfortable">Comfortable</option>
                    </select>
                  </label>

                  <label className="block space-y-1.5">
                    <span className="text-xs text-slate-300">Corner Shape</span>
                    <select
                      value={profile.clock.cornerShape}
                      onChange={(e) =>
                        patchClock({ cornerShape: e.target.value as ClockCornerShape })
                      }
                      className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                    >
                      <option value="pill">Dynamic Island Pill</option>
                      <option value="squircle">Squircle</option>
                      <option value="rounded">Rounded Panel</option>
                    </select>
                  </label>

                  <label className="block space-y-1.5">
                    <span className="text-xs text-slate-300">Text Appearance</span>
                    <select
                      value={profile.clock.textStyle}
                      onChange={(e) => patchClock({ textStyle: e.target.value as ClockTextStyle })}
                      className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                    >
                      <option value="crisp">Crisp White</option>
                      <option value="soft">Soft Frost</option>
                      <option value="luminous">Subtle Luminous</option>
                    </select>
                  </label>

                  <label className="block space-y-1.5">
                    <span className="text-xs text-slate-300">Time Change Animation</span>
                    <select
                      value={profile.clock.animationStyle}
                      onChange={(e) =>
                        patchClock({ animationStyle: e.target.value as ClockAnimationStyle })
                      }
                      className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                    >
                      <option value="slide">Smooth Slide</option>
                      <option value="fade">Gentle Fade</option>
                      <option value="minimal">Minimal</option>
                    </select>
                  </label>

                  <div className="flex flex-col justify-end gap-1.5">
                    <button
                      type="button"
                      onClick={() => patchClock({ depthCoupled: !profile.clock.depthCoupled })}
                      className={`tv-focusable px-3 py-2 rounded-xl text-xs border cursor-pointer ${
                        profile.clock.depthCoupled
                          ? 'bg-blue-600/20 border-blue-400/50 text-white'
                          : 'bg-white/5 border-white/12 text-slate-300'
                      }`}
                    >
                      2.5D Depth Coupling: {profile.clock.depthCoupled ? 'On' : 'Off'}
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 pt-2">
                  <label className="block space-y-1">
                    <div className="flex justify-between text-[11px] text-slate-300">
                      <span>Glass Opacity</span>
                      <span className="font-mono tabular-nums">
                        {Math.round(profile.clock.glassOpacity * 100)}%
                      </span>
                    </div>
                    <input
                      type="range"
                      min={0.12}
                      max={0.85}
                      step={0.02}
                      value={profile.clock.glassOpacity}
                      onChange={(e) => patchClock({ glassOpacity: Number(e.target.value) })}
                      className="w-full accent-blue-400"
                    />
                  </label>

                  <label className="block space-y-1">
                    <div className="flex justify-between text-[11px] text-slate-300">
                      <span>Blur Intensity</span>
                      <span className="font-mono tabular-nums">{profile.clock.blurIntensity}px</span>
                    </div>
                    <input
                      type="range"
                      min={0}
                      max={32}
                      value={profile.clock.blurIntensity}
                      onChange={(e) => patchClock({ blurIntensity: Number(e.target.value) })}
                      className="w-full accent-blue-400"
                    />
                  </label>

                  <label className="block space-y-1">
                    <div className="flex justify-between text-[11px] text-slate-300">
                      <span>Shadow Intensity</span>
                      <span className="font-mono tabular-nums">
                        {Math.round(profile.clock.shadowIntensity * 100)}%
                      </span>
                    </div>
                    <input
                      type="range"
                      min={0}
                      max={1}
                      step={0.05}
                      value={profile.clock.shadowIntensity}
                      onChange={(e) => patchClock({ shadowIntensity: Number(e.target.value) })}
                      className="w-full accent-blue-400"
                    />
                  </label>

                  <label className="block space-y-1">
                    <div className="flex justify-between text-[11px] text-slate-300">
                      <span>Restrained Glow</span>
                      <span className="font-mono tabular-nums">
                        {Math.round(profile.clock.glowIntensity * 100)}%
                      </span>
                    </div>
                    <input
                      type="range"
                      min={0}
                      max={1}
                      step={0.05}
                      value={profile.clock.glowIntensity}
                      onChange={(e) => patchClock({ glowIntensity: Number(e.target.value) })}
                      className="w-full accent-blue-400"
                    />
                  </label>
                </div>
              </div>

              {/* Favorites Dock & Home Layout */}
              <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-4">
                <h3 className="text-sm font-semibold text-white">Home Favorites Dock &amp; Widgets</h3>
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                  <label className="block space-y-1.5">
                    <span className="text-xs text-slate-300">Icon Size</span>
                    <select
                      value={profile.homeLayout.iconSize}
                      onChange={(e) =>
                        patchHomeLayout({ iconSize: e.target.value as IconSizeOption })
                      }
                      className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                    >
                      <option value="compact">Compact</option>
                      <option value="standard">Standard</option>
                      <option value="large">Large TV</option>
                    </select>
                  </label>

                  <label className="block space-y-1.5">
                    <span className="text-xs text-slate-300">Icon Shape</span>
                    <select
                      value={profile.homeLayout.iconShape}
                      onChange={(e) =>
                        patchHomeLayout({ iconShape: e.target.value as IconShapeOption })
                      }
                      className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                    >
                      <option value="squircle">Squircle</option>
                      <option value="rounded">Rounded Square</option>
                      <option value="circle">Circle</option>
                    </select>
                  </label>

                  <label className="block space-y-1.5">
                    <span className="text-xs text-slate-300">Focus Animation</span>
                    <select
                      value={profile.homeLayout.focusAnimation}
                      onChange={(e) =>
                        patchHomeLayout({
                          focusAnimation: e.target.value as FocusAnimationOption,
                        })
                      }
                      className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                    >
                      <option value="lift">Cinematic Lift</option>
                      <option value="glow">Subtle Scale &amp; Glow</option>
                      <option value="subtle">Minimal Highlight</option>
                    </select>
                  </label>

                  <label className="block space-y-1.5">
                    <span className="text-xs text-slate-300">App Open Transition</span>
                    <select
                      value={profile.homeLayout.openAnimation}
                      onChange={(e) =>
                        patchHomeLayout({
                          openAnimation: e.target.value as OpenAnimationOption,
                        })
                      }
                      className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                    >
                      <option value="cinematic">Cinematic Dissolve</option>
                      <option value="zoom">Smooth Zoom</option>
                      <option value="fade">Fade</option>
                    </select>
                  </label>
                </div>

                <div className="flex flex-wrap gap-3">
                  <button
                    type="button"
                    onClick={() =>
                      patchHomeLayout({ showAppLabels: !profile.homeLayout.showAppLabels })
                    }
                    className={`tv-focusable px-3.5 py-2 rounded-xl text-xs border cursor-pointer ${
                      profile.homeLayout.showAppLabels
                        ? 'bg-blue-600/20 border-blue-400/50 text-white'
                        : 'bg-white/5 border-white/12 text-slate-300'
                    }`}
                  >
                    App Labels on Home: {profile.homeLayout.showAppLabels ? 'Visible' : 'Hidden'}
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      patchHomeLayout({ showMusicWidget: !profile.homeLayout.showMusicWidget })
                    }
                    className={`tv-focusable px-3.5 py-2 rounded-xl text-xs border cursor-pointer ${
                      profile.homeLayout.showMusicWidget
                        ? 'bg-blue-600/20 border-blue-400/50 text-white'
                        : 'bg-white/5 border-white/12 text-slate-300'
                    }`}
                  >
                    Compact Music Widget: {profile.homeLayout.showMusicWidget ? 'Shown' : 'Hidden'}
                  </button>
                </div>
              </div>
            </div>
          )}

          {/* 3. WALLPAPERS */}
          {section === 'wallpapers' && (
            <WallpaperManagerPanel
              wallpapers={wallpapers}
              wallpaperSettings={profile.wallpaper}
              depthSettings={profile.depth}
              onApplyWallpaper={onApplyWallpaper}
              onNextWallpaper={onNextWallpaper}
              onPrevWallpaper={onPrevWallpaper}
              onToggleFavorite={onToggleFavoriteWallpaper}
              onUploadLocalWallpapers={onUploadLocalWallpapers}
              onDeleteLocalWallpaper={onDeleteLocalWallpaper}
              onUpdateWallpaperSettings={patchWallpaper}
              onUpdateDepthSettings={patchDepth}
              onEnterScreensaver={onEnterScreensaver}
            />
          )}

          {/* 4. APPS DRAWER SETTINGS */}
          {section === 'apps' && (
            <div className="space-y-6">
              <div>
                <h2 className="text-xl font-semibold text-white">Apps &amp; Drawer</h2>
                <p className="text-xs text-slate-400 mt-1">
                  Configure the full-screen app drawer layout, icon sizing, and hidden applications.
                </p>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 rounded-2xl p-5 bg-white/[0.04] border border-white/10">
                <label className="block space-y-1.5">
                  <span className="text-xs text-slate-300">Grid Columns</span>
                  <select
                    value={profile.drawer.columns}
                    onChange={(e) => patchDrawer({ columns: Number(e.target.value) as 4 | 5 | 6 })}
                    className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                  >
                    <option value={4}>4 Columns (Spacious)</option>
                    <option value={5}>5 Columns (Balanced)</option>
                    <option value={6}>6 Columns (Compact)</option>
                  </select>
                </label>

                <label className="block space-y-1.5">
                  <span className="text-xs text-slate-300">Grid Spacing</span>
                  <select
                    value={profile.drawer.gridSpacing}
                    onChange={(e) =>
                      patchDrawer({
                        gridSpacing: e.target.value as DrawerSettings['gridSpacing'],
                      })
                    }
                    className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                  >
                    <option value="tight">Tight</option>
                    <option value="balanced">Balanced</option>
                    <option value="spacious">Spacious</option>
                  </select>
                </label>

                <label className="block space-y-1.5">
                  <span className="text-xs text-slate-300">Drawer Icon Size</span>
                  <select
                    value={profile.drawer.iconSize}
                    onChange={(e) => patchDrawer({ iconSize: e.target.value as IconSizeOption })}
                    className="tv-focusable w-full px-3 py-2 rounded-xl bg-[#0D1424] border border-white/15 text-xs text-white"
                  >
                    <option value="compact">Compact</option>
                    <option value="standard">Standard</option>
                    <option value="large">Large</option>
                  </select>
                </label>
              </div>

              <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-3">
                <h3 className="text-sm font-semibold text-white">
                  Hidden Applications ({hiddenApps.length})
                </h3>
                {hiddenApps.length === 0 ? (
                  <p className="text-xs text-slate-400">
                    No hidden apps in this profile. Hide any app from the Apps drawer.
                  </p>
                ) : (
                  <div className="flex flex-wrap gap-2">
                    {hiddenApps.map((app) => (
                      <button
                        key={app.id}
                        type="button"
                        onClick={() =>
                          onUpdateProfile((p) => ({
                            ...p,
                            apps: p.apps.map((a) =>
                              a.id === app.id ? { ...a, isHidden: false } : a
                            ),
                          }))
                        }
                        className="tv-focusable px-3 py-1.5 rounded-xl bg-white/10 hover:bg-white/20 text-xs text-white cursor-pointer"
                      >
                        Restore {app.customLabel || app.name}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            </div>
          )}

          {/* 5. PROFILES */}
          {section === 'profiles' && (
            <div className="space-y-6">
              <div>
                <h2 className="text-xl font-semibold text-white">Family Profiles</h2>
                <p className="text-xs text-slate-400 mt-1">
                  Manage household profiles. Every profile isolates favorites, app icons, wallpaper collections, clock style, and layout settings.
                </p>
              </div>
              <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 flex flex-wrap items-center justify-between gap-4">
                <div>
                  <div className="text-sm font-semibold text-white">
                    Active Profile: {profile.name}
                  </div>
                  <div className="text-xs text-slate-400 mt-1">
                    {state.profiles.length} total {state.profiles.length === 1 ? 'profile' : 'profiles'} saved locally · Last active profile automatically restored on launch.
                  </div>
                </div>
                <button
                  type="button"
                  onClick={onOpenProfilesModal}
                  className="tv-focusable px-4 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-500 text-xs font-medium text-white cursor-pointer"
                >
                  Manage &amp; Switch Profiles
                </button>
              </div>
            </div>
          )}

          {/* 6. MUSIC */}
          {section === 'music' && (
            <div className="space-y-6">
              <div>
                <h2 className="text-xl font-semibold text-white">Music Widget &amp; Full-Screen Player</h2>
                <p className="text-xs text-slate-400 mt-1">
                  Configure playback integration, local audio library import, and Android TV Notification Listener access.
                </p>
              </div>

              <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-4">
                <div className="flex flex-wrap gap-3">
                  <button
                    type="button"
                    onClick={() => patchMusic({ showWidgetOnHome: !profile.music.showWidgetOnHome })}
                    className={`tv-focusable px-4 py-2 rounded-xl text-xs font-medium border cursor-pointer ${
                      profile.music.showWidgetOnHome
                        ? 'bg-blue-600/20 border-blue-400/50 text-white'
                        : 'bg-white/5 border-white/12 text-slate-300'
                    }`}
                  >
                    Home Music Widget: {profile.music.showWidgetOnHome ? 'Enabled' : 'Disabled'}
                  </button>

                  <button
                    type="button"
                    onClick={onOpenMusicPlayer}
                    className="tv-focusable px-4 py-2 rounded-xl bg-white/12 hover:bg-white/20 text-xs font-medium text-white cursor-pointer"
                  >
                    Open Full-Screen Music Player
                  </button>

                  <input
                    ref={musicInputRef}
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
                    onClick={() => musicInputRef.current?.click()}
                    className="tv-focusable inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-500 text-xs font-medium text-white cursor-pointer"
                  >
                    <Upload size={14} />
                    <span>Import Local Audio Tracks</span>
                  </button>
                </div>

                <div className="rounded-xl p-4 bg-[#0A0F1C] border border-white/10 space-y-1.5">
                  <div className="text-xs font-semibold text-white">
                    Android TV Notification Access &amp; MediaSession API
                  </div>
                  <p className="text-xs text-slate-300 leading-relaxed">
                    On Android 9+ TV, reading album artwork and controlling external apps (Spotify, YouTube Music, Plexamp) requires granting <span className="font-mono text-slate-200">BIND_NOTIFICATION_LISTENER_SERVICE</span>. The included <span className="font-mono text-slate-200">TvMediaSessionBridge.kt</span> checks enabled status, opens <span className="font-mono text-slate-200">Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS</span>, refreshes immediately on resume, and explains clearly when no session is active.
                  </p>
                </div>
              </div>
            </div>
          )}

          {/* 7. SEARCH */}
          {section === 'search' && (
            <div className="space-y-6">
              <div>
                <h2 className="text-xl font-semibold text-white">Search Preferences</h2>
                <p className="text-xs text-slate-400 mt-1">
                  Control on-screen remote keyboard, suggestions, and local search history.
                </p>
              </div>
              <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 flex flex-wrap gap-3">
                <button
                  type="button"
                  onClick={() => patchSearch({ saveHistory: !profile.search.saveHistory })}
                  className={`tv-focusable px-4 py-2 rounded-xl text-xs border cursor-pointer ${
                    profile.search.saveHistory
                      ? 'bg-blue-600/20 border-blue-400/50 text-white'
                      : 'bg-white/5 border-white/12 text-slate-300'
                  }`}
                >
                  Save Search History: {profile.search.saveHistory ? 'On' : 'Off'}
                </button>
                <button
                  type="button"
                  onClick={() =>
                    patchSearch({ onScreenKeyboard: !profile.search.onScreenKeyboard })
                  }
                  className={`tv-focusable px-4 py-2 rounded-xl text-xs border cursor-pointer ${
                    profile.search.onScreenKeyboard
                      ? 'bg-blue-600/20 border-blue-400/50 text-white'
                      : 'bg-white/5 border-white/12 text-slate-300'
                  }`}
                >
                  Remote On-Screen Keyboard: {profile.search.onScreenKeyboard ? 'On' : 'Off'}
                </button>
                <button
                  type="button"
                  onClick={() => patchSearch({ history: [] })}
                  className="tv-focusable px-4 py-2 rounded-xl bg-white/10 hover:bg-white/18 text-xs text-white cursor-pointer"
                >
                  Clear Search History ({profile.search.history.length})
                </button>
              </div>
            </div>
          )}

          {/* 8. VOICE */}
          {section === 'voice' && (
            <div className="space-y-6">
              <div>
                <h2 className="text-xl font-semibold text-white">Voice Assistant &amp; Privacy</h2>
                <p className="text-xs text-slate-400 mt-1">
                  No hidden recording. Conversation history stays strictly temporary and clears when closed.
                </p>
              </div>
              <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-5">
                <div className="flex flex-wrap gap-3">
                  <button
                    type="button"
                    onClick={() => patchVoice({ micOffMode: !profile.voice.micOffMode })}
                    className={`tv-focusable px-4 py-2 rounded-xl text-xs font-medium border cursor-pointer ${
                      profile.voice.micOffMode
                        ? 'bg-red-500/20 border-red-400/50 text-red-100'
                        : 'bg-white/8 border-white/12 text-white'
                    }`}
                  >
                    Microphone Off Privacy Mode: {profile.voice.micOffMode ? 'Active (Mic Blocked)' : 'Off'}
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      patchVoice({
                        confirmImportantActions: !profile.voice.confirmImportantActions,
                      })
                    }
                    className={`tv-focusable px-4 py-2 rounded-xl text-xs border cursor-pointer ${
                      profile.voice.confirmImportantActions
                        ? 'bg-blue-600/20 border-blue-400/50 text-white'
                        : 'bg-white/5 border-white/12 text-slate-300'
                    }`}
                  >
                    Confirm Important Commands: {profile.voice.confirmImportantActions ? 'On' : 'Off'}
                  </button>
                  <button
                    type="button"
                    onClick={onClearVoiceHistory}
                    className="tv-focusable px-4 py-2 rounded-xl bg-white/10 hover:bg-white/18 text-xs text-white cursor-pointer"
                  >
                    Clear Session Voice History
                  </button>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  <label className="block space-y-1.5">
                    <div className="flex justify-between text-xs text-slate-300">
                      <span>Speaking Speed</span>
                      <span className="font-mono tabular-nums">{profile.voice.speakingRate.toFixed(1)}x</span>
                    </div>
                    <input
                      type="range"
                      min={0.7}
                      max={1.4}
                      step={0.1}
                      value={profile.voice.speakingRate}
                      onChange={(e) => patchVoice({ speakingRate: Number(e.target.value) })}
                      className="w-full accent-blue-400"
                    />
                  </label>
                  <label className="block space-y-1.5">
                    <div className="flex justify-between text-xs text-slate-300">
                      <span>Assistant Speech Volume</span>
                      <span className="font-mono tabular-nums">
                        {Math.round(profile.voice.assistantVolume * 100)}%
                      </span>
                    </div>
                    <input
                      type="range"
                      min={0}
                      max={1}
                      step={0.05}
                      value={profile.voice.assistantVolume}
                      onChange={(e) => patchVoice({ assistantVolume: Number(e.target.value) })}
                      className="w-full accent-blue-400"
                    />
                  </label>
                </div>
              </div>
            </div>
          )}

          {/* 9. SYSTEM, QUICK SETTINGS (NO BLUETOOTH), BACKUP, & ANDROID TV KOTLIN PROJECT */}
          {section === 'system' && (
            <div className="space-y-6">
              <div>
                <h2 className="text-xl font-semibold text-white">System, Quick Settings &amp; Android TV Build</h2>
                <p className="text-xs text-slate-400 mt-1">
                  Quick TV intents (Wi-Fi and Android System Settings only), backup/restore, ADB default Home setup, and the complete Kotlin Android TV project.
                </p>
              </div>

              {/* Quick Settings (Explicitly Wi-Fi + Android Settings ONLY — NO Bluetooth shortcut) */}
              <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-3">
                <h3 className="text-sm font-semibold text-white">Quick Settings</h3>
                <div className="flex flex-wrap gap-3">
                  <button
                    type="button"
                    onClick={() =>
                      setQuickSettingsNotice(
                        'On Xiaomi/Mi Android TV, QuickSettingsBridge.kt launches Settings.ACTION_WIFI_SETTINGS. Web browsers cannot open native Android OS Wi-Fi menus directly.'
                      )
                    }
                    className="tv-focusable inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-white/10 hover:bg-white/18 text-xs font-medium text-white cursor-pointer"
                  >
                    <Wifi size={15} className="text-blue-300" />
                    <span>Wi-Fi Settings</span>
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      setQuickSettingsNotice(
                        'On Xiaomi/Mi Android TV, QuickSettingsBridge.kt launches Settings.ACTION_SETTINGS. Web browsers cannot open native Android System Settings directly.'
                      )
                    }
                    className="tv-focusable inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-white/10 hover:bg-white/18 text-xs font-medium text-white cursor-pointer"
                  >
                    <Sliders size={15} className="text-blue-300" />
                    <span>Android System Settings</span>
                  </button>
                </div>
                {quickSettingsNotice && (
                  <p className="text-xs text-blue-200 bg-blue-500/12 border border-blue-400/25 rounded-xl p-3">
                    {quickSettingsNotice}
                  </p>
                )}
              </div>

              {/* Complete Android TV Kotlin Project & Honest APK Compilation Notice */}
              <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-4">
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                  <div className="flex items-center gap-2.5">
                    <FileCode2 size={18} className="text-blue-400 shrink-0" />
                    <div>
                      <h3 className="text-sm font-semibold text-white">
                        Complete Kotlin Android TV Source Project (API 28+ / Mi TV)
                      </h3>
                      <p className="text-xs text-slate-400">
                        Includes Gradle 8.7 config, AndroidManifest, Leanback Home activity, MediaSession bridge, WorkManager daily rotation, and GitHub Actions APK workflow.
                      </p>
                    </div>
                  </div>
                  <button
                    type="button"
                    disabled={zipDownloading}
                    onClick={handleDownloadAndroidZip}
                    className="tv-focusable inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-500 text-xs font-semibold text-white whitespace-nowrap shrink-0 cursor-pointer"
                  >
                    <Download size={14} />
                    <span>{zipDownloading ? 'Packaging ZIP...' : 'Download Android TV Project (.zip)'}</span>
                  </button>
                </div>

                {/* Honest Platform Explanation (No fake APK links!) */}
                <div className="rounded-xl p-4 bg-amber-500/10 border border-amber-400/25 flex items-start gap-3">
                  <AlertCircle size={17} className="text-amber-300 shrink-0 mt-0.5" />
                  <div className="text-xs text-amber-100/90 space-y-1 leading-relaxed">
                    <p>
                      <strong className="text-white">Why no pre-compiled .apk binary is attached directly here:</strong> This sandbox runs Node.js without JDK 17 or the Android SDK toolchain. Rather than providing a fake APK link, the complete real Gradle + Kotlin project is included below and downloadable as a ZIP.
                    </p>
                    <p>
                      <strong className="text-white">How to build your real APK in 2 minutes:</strong> Push the downloaded ZIP contents to GitHub — the included <span className="font-mono">.github/workflows/build-apk.yml</span> compiles and publishes real <span className="font-mono">app-debug.apk</span> and <span className="font-mono">app-release-unsigned.apk</span> artifacts automatically, or open directly in Android Studio.
                    </p>
                  </div>
                </div>

                {/* Source File Explorer */}
                <div className="grid grid-cols-1 lg:grid-cols-12 gap-3">
                  <div className="lg:col-span-4 max-h-72 overflow-y-auto space-y-1 pr-1">
                    {ANDROID_TV_PROJECT_FILES.map((file) => {
                      const active = file.path === selectedAndroidFile.path;
                      return (
                        <button
                          key={file.path}
                          type="button"
                          onClick={() => setSelectedCodePath(file.path)}
                          className={`tv-focusable w-full text-left px-3 py-2 rounded-xl text-[11px] font-mono truncate cursor-pointer ${
                            active
                              ? 'bg-blue-600/25 text-white border border-blue-400/40'
                              : 'bg-white/[0.03] text-slate-300 hover:bg-white/8 border border-transparent'
                          }`}
                        >
                          {file.path}
                        </button>
                      );
                    })}
                  </div>
                  <div className="lg:col-span-8 rounded-xl bg-[#05070C] border border-white/10 overflow-hidden flex flex-col">
                    <div className="px-3.5 py-2 border-b border-white/10 flex items-center justify-between gap-2 text-[11px]">
                      <span className="font-mono text-blue-300 truncate">{selectedAndroidFile.path}</span>
                      <span className="text-slate-400 truncate hidden sm:inline">{selectedAndroidFile.summary}</span>
                    </div>
                    <pre className="p-3.5 text-[11px] font-mono text-slate-200 overflow-auto max-h-64 leading-relaxed">
                      {selectedAndroidFile.content}
                    </pre>
                  </div>
                </div>
              </div>

              {/* USB Debugging / ADB & Safe Recovery */}
              <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-3">
                <div className="flex items-center gap-2">
                  <Terminal size={16} className="text-blue-400" />
                  <h3 className="text-sm font-semibold text-white">
                    Xiaomi / Mi Android TV (API 28) — ADB Install &amp; Safe Default Home Recovery
                  </h3>
                </div>
                <pre className="p-3.5 rounded-xl bg-[#05070C] border border-white/10 text-[11px] font-mono text-slate-200 overflow-x-auto leading-relaxed">
{`# 1. Connect over network ADB (after enabling USB Debugging in Mi TV Developer Options)
adb connect <MI_TV_IP>:5555
adb install -r app-debug.apk

# 2. Set Mi Cinematic Launcher as Default Home (keeps stock launcher intact for recovery)
adb shell cmd package set-home-activity com.micinematic.launcher/.MainActivity

# 3. Grant Notification Listener access for live Spotify / YouTube Music control
adb shell cmd notification allow_listener com.micinematic.launcher/com.micinematic.launcher.media.TvMediaNotificationListener

# 4. Safe Recovery — Return to stock Android TV / Mi launcher anytime:
adb shell pm enable com.google.android.tvlauncher`}
                </pre>
              </div>

              {/* Backup / Restore / Reset */}
              <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-3">
                <h3 className="text-sm font-semibold text-white">Backup, Restore &amp; Reset</h3>
                <div className="flex flex-wrap items-center gap-3">
                  <button
                    type="button"
                    onClick={handleDownloadBackup}
                    className="tv-focusable inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-white/10 hover:bg-white/18 text-xs font-medium text-white cursor-pointer"
                  >
                    <Download size={14} />
                    <span>Export Backup JSON</span>
                  </button>

                  <input
                    ref={backupInputRef}
                    type="file"
                    accept="application/json"
                    onChange={handleImportBackup}
                    className="hidden"
                  />
                  <button
                    type="button"
                    onClick={() => backupInputRef.current?.click()}
                    className="tv-focusable inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-white/10 hover:bg-white/18 text-xs font-medium text-white cursor-pointer"
                  >
                    <Upload size={14} />
                    <span>Restore Backup</span>
                  </button>

                  {!confirmReset ? (
                    <button
                      type="button"
                      onClick={() => setConfirmReset(true)}
                      className="tv-focusable inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-red-500/15 hover:bg-red-500/25 border border-red-400/30 text-xs font-medium text-red-200 cursor-pointer"
                    >
                      <RotateCcw size={14} />
                      <span>Reset Launcher Settings</span>
                    </button>
                  ) : (
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => {
                          onResetAllSettings();
                          setConfirmReset(false);
                          setBackupNotice('All launcher settings reset to defaults.');
                        }}
                        className="tv-focusable inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-red-600 text-xs font-semibold text-white cursor-pointer"
                      >
                        <Check size={14} />
                        <span>Confirm Reset</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => setConfirmReset(false)}
                        className="tv-focusable px-3 py-2 rounded-xl bg-white/10 text-xs text-slate-200 cursor-pointer"
                      >
                        Cancel
                      </button>
                    </div>
                  )}
                </div>
                {backupNotice && <p className="text-xs text-blue-300">{backupNotice}</p>}
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
