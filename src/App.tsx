import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Search,
  Mic,
  Settings,
  Wifi,
  Gamepad2,
  ExternalLink,
  X,
} from 'lucide-react';
import {
  ActiveScreen,
  AppEntry,
  DrawerSortOption,
  LauncherProfile,
  LauncherState,
  MusicTrack,
  WallpaperCategory,
  WallpaperItem,
  WatchlistItem,
} from './types/launcher';
import { createProfile } from './data/defaults';
import {
  deleteLocalMediaBlob,
  loadLauncherState,
  resetLauncherStorage,
  saveLauncherState,
  saveLocalMediaBlob,
} from './services/storage';
import { AudioSnapshot, launcherAudioEngine } from './services/audioEngine';
import { WallpaperBackdrop } from './components/WallpaperBackdrop';
import { DynamicIslandClock } from './components/DynamicIslandClock';
import { HomeView } from './components/HomeView';
import { WatchlistView } from './components/WatchlistView';
import { AppsDrawerView } from './components/AppsDrawerView';
import { SettingsSectionId, SettingsView } from './components/SettingsView';
import { MusicPlayerModal } from './components/MusicPlayerModal';
import { SearchModal } from './components/SearchModal';
import {
  PendingVoiceConfirmation,
  VoiceAssistantModal,
  VoiceHistoryEntry,
} from './components/VoiceAssistantModal';
import { ProfileSwitcherModal } from './components/ProfileSwitcherModal';
import { RemoteControlOverlay } from './components/RemoteControlOverlay';

const ROTATION_MS: Record<string, number> = {
  '6h': 6 * 3600 * 1000,
  '12h': 12 * 3600 * 1000,
  daily: 24 * 3600 * 1000,
};

export default function App() {
  const [state, setState] = useState<LauncherState>(() => loadLauncherState());
  const [activeScreen, setActiveScreen] = useState<ActiveScreen>('home');
  const [settingsInitialSection, setSettingsInitialSection] =
    useState<SettingsSectionId>('appearance');

  // Modals & Overlays
  const [musicPlayerOpen, setMusicPlayerOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [voiceOpen, setVoiceOpen] = useState(false);
  const [profilesOpen, setProfilesOpen] = useState(false);
  const [remoteOpen, setRemoteOpen] = useState(false);
  const [screensaverActive, setScreensaverActive] = useState(false);

  // Launch transition toast/sheet (avoids iframe-blocked window.open)
  const [launchingItem, setLaunchingItem] = useState<{
    title: string;
    subtitle: string;
    url?: string;
    packageName?: string;
  } | null>(null);

  // Audio state
  const [activeTrackId, setActiveTrackId] = useState<string>(
    () => loadLauncherState().tracks[0]?.id ?? 'track-satranga'
  );
  const [audioSnap, setAudioSnap] = useState<AudioSnapshot>(() =>
    launcherAudioEngine.getSnapshot()
  );

  // Voice temporary session history (never persisted permanently by default)
  const [voiceHistory, setVoiceHistory] = useState<VoiceHistoryEntry[]>([]);

  // Focus & 2.5D Parallax state
  const [focusedFavIndex, setFocusedFavIndex] = useState(0);
  const [pointerParallax, setPointerParallax] = useState({ x: 0, y: 0 });
  const lastActivityRef = useRef<number>(Date.now());

  // Persist launcher state automatically on every change
  useEffect(() => {
    saveLauncherState(state);
  }, [state]);

  const activeProfile: LauncherProfile = useMemo(
    () =>
      state.profiles.find((p) => p.id === state.activeProfileId) ??
      state.profiles[0],
    [state.profiles, state.activeProfileId]
  );

  const activeWallpaper: WallpaperItem = useMemo(
    () =>
      state.wallpapers.find(
        (w) => w.id === activeProfile.wallpaper.activeWallpaperId
      ) ?? state.wallpapers[0],
    [state.wallpapers, activeProfile.wallpaper.activeWallpaperId]
  );

  const activeTrack: MusicTrack = useMemo(
    () =>
      state.tracks.find((t) => t.id === activeTrackId) ?? state.tracks[0],
    [state.tracks, activeTrackId]
  );

  const favoriteApps: AppEntry[] = useMemo(() => {
    const byId = new Map(activeProfile.apps.map((a) => [a.id, a]));
    const ordered: AppEntry[] = [];
    for (const id of activeProfile.favoriteOrder) {
      const app = byId.get(id);
      if (app && app.isFavorite && !app.isHidden) ordered.push(app);
    }
    for (const app of activeProfile.apps) {
      if (app.isFavorite && !app.isHidden && !ordered.some((o) => o.id === app.id)) {
        ordered.push(app);
      }
    }
    return ordered;
  }, [activeProfile.apps, activeProfile.favoriteOrder]);

  const updateActiveProfile = useCallback(
    (updater: (profile: LauncherProfile) => LauncherProfile) => {
      setState((prev) => ({
        ...prev,
        profiles: prev.profiles.map((p) =>
          p.id === prev.activeProfileId ? updater(p) : p
        ),
      }));
    },
    []
  );

  // Audio engine initialization & subscription
  useEffect(() => {
    const unsub = launcherAudioEngine.subscribe(setAudioSnap);
    return unsub;
  }, []);

  useEffect(() => {
    if (activeTrack && launcherAudioEngine.getSnapshot().trackId !== activeTrack.id) {
      void launcherAudioEngine.loadTrack(activeTrack, false);
    }
  }, [activeTrack]);

  useEffect(() => {
    launcherAudioEngine.setVolume(activeProfile.music.volume);
  }, [activeProfile.music.volume]);

  const handleSelectTrack = useCallback(
    (trackId: string, autoPlay = true) => {
      const target = state.tracks.find((t) => t.id === trackId);
      if (!target) return;
      setActiveTrackId(trackId);
      void launcherAudioEngine.loadTrack(target, autoPlay);
    },
    [state.tracks]
  );

  const handleNextTrack = useCallback(() => {
    const idx = state.tracks.findIndex((t) => t.id === activeTrackId);
    const next = state.tracks[(idx + 1) % state.tracks.length];
    if (next) handleSelectTrack(next.id, true);
  }, [state.tracks, activeTrackId, handleSelectTrack]);

  const handlePrevTrack = useCallback(() => {
    const idx = state.tracks.findIndex((t) => t.id === activeTrackId);
    const prev = state.tracks[(idx - 1 + state.tracks.length) % state.tracks.length];
    if (prev) handleSelectTrack(prev.id, true);
  }, [state.tracks, activeTrackId, handleSelectTrack]);

  useEffect(() => {
    launcherAudioEngine.setOnTrackEnded(() => {
      handleNextTrack();
    });
  }, [handleNextTrack]);

  // Wallpaper switching & balanced daily automatic rotation
  const applyWallpaper = useCallback(
    (wallpaperId: string) => {
      updateActiveProfile((p) => ({
        ...p,
        wallpaper: {
          ...p.wallpaper,
          activeWallpaperId: wallpaperId,
          lastRotatedAt: Date.now(),
        },
      }));
    },
    [updateActiveProfile]
  );

  const rotateWallpaperBalanced = useCallback(
    (direction: 1 | -1) => {
      const enabledCats = activeProfile.wallpaper.rotationCategories;
      const pool = state.wallpapers.filter((w) => enabledCats.includes(w.category));
      const list = pool.length > 0 ? pool : state.wallpapers;
      if (list.length === 0) return;

      const currentIdx = list.findIndex((w) => w.id === activeWallpaper.id);
      if (direction === 1 && enabledCats.length > 1) {
        // Balanced rotation prefers advancing to a different enabled category when available
        const otherCat = list.find(
          (w, i) => i > currentIdx && w.category !== activeWallpaper.category
        );
        if (otherCat) {
          applyWallpaper(otherCat.id);
          return;
        }
      }
      const nextIdx =
        currentIdx === -1
          ? 0
          : (currentIdx + direction + list.length) % list.length;
      applyWallpaper(list[nextIdx].id);
    },
    [activeProfile.wallpaper.rotationCategories, state.wallpapers, activeWallpaper, applyWallpaper]
  );

  // Automatic scheduled rotation check
  useEffect(() => {
    const interval = activeProfile.wallpaper.rotationInterval;
    if (interval === 'manual') return;
    const periodMs = ROTATION_MS[interval] ?? ROTATION_MS.daily;

    const checkRotation = () => {
      if (Date.now() - activeProfile.wallpaper.lastRotatedAt >= periodMs) {
        rotateWallpaperBalanced(1);
      }
    };
    checkRotation();
    const timer = window.setInterval(checkRotation, 60_000);
    return () => window.clearInterval(timer);
  }, [
    activeProfile.wallpaper.rotationInterval,
    activeProfile.wallpaper.lastRotatedAt,
    rotateWallpaperBalanced,
  ]);

  // Idle Wallpaper-Only Screensaver Watcher
  useEffect(() => {
    const resetIdle = () => {
      lastActivityRef.current = Date.now();
    };
    window.addEventListener('pointerdown', resetIdle, { passive: true });
    window.addEventListener('keydown', resetIdle);

    const watcher = window.setInterval(() => {
      const timeoutSec = activeProfile.wallpaper.screensaverTimeoutSec;
      if (timeoutSec <= 0 || screensaverActive) return;
      if (Date.now() - lastActivityRef.current >= timeoutSec * 1000) {
        setScreensaverActive(true);
      }
    }, 1000);

    return () => {
      window.removeEventListener('pointerdown', resetIdle);
      window.removeEventListener('keydown', resetIdle);
      window.clearInterval(watcher);
    };
  }, [activeProfile.wallpaper.screensaverTimeoutSec, screensaverActive]);

  // Subtle pointer drift for 2.5D parallax (restrained, never jittery)
  const handlePointerMove = useCallback(
    (e: React.PointerEvent<HTMLDivElement>) => {
      if (!activeProfile.depth.enabled) return;
      const nx = (e.clientX / window.innerWidth - 0.5) * 2;
      const ny = (e.clientY / window.innerHeight - 0.5) * 2;
      setPointerParallax({ x: -nx * 0.45, y: -ny * 0.35 });
    },
    [activeProfile.depth.enabled]
  );

  // Combined stable 2.5D parallax vector (focus-responsive + gentle drift)
  const combinedParallax = useMemo(() => {
    if (!activeProfile.depth.enabled) return { x: 0, y: 0 };
    const favShift =
      activeProfile.depth.focusResponse && favoriteApps.length > 1
        ? ((focusedFavIndex / (favoriteApps.length - 1)) - 0.5) * -0.9
        : 0;
    return {
      x: favShift + pointerParallax.x * 0.5,
      y: pointerParallax.y * 0.5,
    };
  }, [
    activeProfile.depth.enabled,
    activeProfile.depth.focusResponse,
    favoriteApps.length,
    focusedFavIndex,
    pointerParallax,
  ]);

  // App launching (records recency + opens clean launch bridge)
  const handleLaunchApp = useCallback(
    (app: AppEntry) => {
      updateActiveProfile((p) => ({
        ...p,
        apps: p.apps.map((a) =>
          a.id === app.id ? { ...a, lastUsedAt: Date.now() } : a
        ),
      }));
      setLaunchingItem({
        title: app.customLabel || app.name,
        subtitle: app.launchUrl
          ? 'Ready to open in a browser tab (or via native Android TV Leanback intent on Mi TV).'
          : 'Android TV system application — launches via PackageManager.getLeanbackLaunchIntentForPackage() on Mi TV.',
        url: app.launchUrl,
        packageName: app.packageName,
      });
    },
    [updateActiveProfile]
  );

  const handleOpenWatchlistItem = useCallback((item: WatchlistItem) => {
    setLaunchingItem({
      title: item.title,
      subtitle: `Opening in ${item.appName} (${item.mediaType}).`,
      url: item.deepLinkUrl,
    });
  }, []);

  // Custom local wallpaper upload (IndexedDB — local only)
  const handleUploadLocalWallpapers = useCallback(
    async (files: FileList, category: WallpaperCategory) => {
      const added: WallpaperItem[] = [];
      for (const file of Array.from(files)) {
        const id = `wp-local-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
        const localKey = `blob_${id}`;
        await saveLocalMediaBlob(localKey, file);
        added.push({
          id,
          title: file.name.replace(/\.[^.]+$/, '') || 'Local Wallpaper',
          category,
          src: '',
          isLocal: true,
          localKey,
          favorite: false,
          safeClockAnchor: 'top-right',
          focalPoint: '50% 50%',
          depthProfile: 'layered',
          addedAt: Date.now(),
        });
      }
      if (added.length > 0) {
        setState((prev) => ({
          ...prev,
          wallpapers: [...added, ...prev.wallpapers],
          profiles: prev.profiles.map((p) =>
            p.id === prev.activeProfileId
              ? {
                  ...p,
                  wallpaper: {
                    ...p.wallpaper,
                    activeWallpaperId: added[0].id,
                    lastRotatedAt: Date.now(),
                  },
                }
              : p
          ),
        }));
      }
    },
    []
  );

  const handleDeleteLocalWallpaper = useCallback(async (id: string) => {
    const target = state.wallpapers.find((w) => w.id === id);
    if (!target?.isLocal) return;
    if (target.localKey) {
      await deleteLocalMediaBlob(target.localKey);
    }
    setState((prev) => {
      const remaining = prev.wallpapers.filter((w) => w.id !== id);
      const fallbackId = remaining[0]?.id ?? 'wp-cinema-noir';
      return {
        ...prev,
        wallpapers: remaining,
        profiles: prev.profiles.map((p) =>
          p.wallpaper.activeWallpaperId === id
            ? { ...p, wallpaper: { ...p.wallpaper, activeWallpaperId: fallbackId } }
            : p
        ),
      };
    });
  }, [state.wallpapers]);

  // Custom local app icon upload (IndexedDB — local only)
  const handleUploadCustomIcon = useCallback(
    async (appId: string, file: File) => {
      const key = `icon_${activeProfile.id}_${appId}_${Date.now()}`;
      await saveLocalMediaBlob(key, file);
      updateActiveProfile((p) => ({
        ...p,
        apps: p.apps.map((a) => (a.id === appId ? { ...a, customIconKey: key } : a)),
      }));
    },
    [activeProfile.id, updateActiveProfile]
  );

  const handleRestoreOriginalIcon = useCallback(
    async (appId: string) => {
      const target = activeProfile.apps.find((a) => a.id === appId);
      if (target?.customIconKey) {
        await deleteLocalMediaBlob(target.customIconKey);
      }
      updateActiveProfile((p) => ({
        ...p,
        apps: p.apps.map((a) =>
          a.id === appId ? { ...a, customIconKey: undefined } : a
        ),
      }));
    },
    [activeProfile.apps, updateActiveProfile]
  );

  // Import local audio tracks into IndexedDB
  const handleImportLocalAudio = useCallback(
    async (files: FileList) => {
      const newTracks: MusicTrack[] = [];
      for (const file of Array.from(files)) {
        const id = `track-local-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
        const key = `audio_${id}`;
        await saveLocalMediaBlob(key, file);
        newTracks.push({
          id,
          title: file.name.replace(/\.[^.]+$/, '') || 'Local Audio Track',
          artist: 'Local Device Storage',
          album: 'Imported Audio',
          artworkSrc: '/src/assets/images/album_cover_nocturne_1795972140506.jpg',
          durationSec: 180,
          sourceType: 'local-file',
          localAudioKey: key,
        });
      }
      if (newTracks.length > 0) {
        setState((prev) => ({
          ...prev,
          tracks: [...newTracks, ...prev.tracks],
        }));
        setActiveTrackId(newTracks[0].id);
        void launcherAudioEngine.loadTrack(newTracks[0], true);
      }
    },
    []
  );

  // Voice Command Router
  const handleExecuteVoiceCommand = useCallback(
    (
      rawCommand: string
    ): { reply: string; needsConfirmation?: PendingVoiceConfirmation } => {
      const cmd = rawCommand.toLowerCase();
      let reply = `I heard "${rawCommand}". Try "open settings", "next wallpaper", "play music", "open apps", or "screensaver".`;
      let needsConfirmation: PendingVoiceConfirmation | undefined;

      if (cmd.includes('screensaver') || cmd.includes('idle')) {
        setVoiceOpen(false);
        setScreensaverActive(true);
        reply = 'Starting wallpaper-only screensaver.';
      } else if (cmd.includes('next wallpaper') || cmd.includes('change wallpaper')) {
        rotateWallpaperBalanced(1);
        reply = 'Switched to the next cinematic wallpaper.';
      } else if (cmd.includes('previous wallpaper')) {
        rotateWallpaperBalanced(-1);
        reply = 'Restored the previous wallpaper.';
      } else if (cmd.includes('play music') || cmd.includes('resume music')) {
        void launcherAudioEngine.play();
        reply = `Playing ${activeTrack.title}.`;
      } else if (cmd.includes('pause music') || cmd.includes('stop music')) {
        launcherAudioEngine.pause();
        reply = 'Paused music playback.';
      } else if (cmd.includes('music player') || cmd.includes('open music')) {
        setVoiceOpen(false);
        setMusicPlayerOpen(true);
        reply = 'Opening full-screen music player.';
      } else if (cmd.includes('settings')) {
        setVoiceOpen(false);
        setActiveScreen('settings');
        reply = 'Opening launcher settings.';
      } else if (cmd.includes('watchlist')) {
        setVoiceOpen(false);
        setActiveScreen('watchlist');
        reply = 'Opening your watchlist.';
      } else if (cmd.includes('apps') || cmd.includes('drawer')) {
        setVoiceOpen(false);
        setActiveScreen('apps');
        reply = 'Opening all apps.';
      } else if (cmd.includes('home')) {
        setVoiceOpen(false);
        setActiveScreen('home');
        reply = 'Returning to Home.';
      } else if (cmd.includes('reset')) {
        reply = 'Resetting all launcher settings requires confirmation.';
        needsConfirmation = {
          description: 'Reset all launcher profiles and settings back to defaults',
          onConfirm: () => {
            const fresh = resetLauncherStorage();
            setState(fresh);
            setActiveScreen('home');
          },
        };
      } else {
        // Check if command matches an app name
        const matchedApp = activeProfile.apps.find((a) =>
          cmd.includes((a.customLabel || a.name).toLowerCase())
        );
        if (matchedApp) {
          setVoiceOpen(false);
          handleLaunchApp(matchedApp);
          reply = `Launching ${matchedApp.customLabel || matchedApp.name}.`;
        }
      }

      const timeStr = new Date().toLocaleTimeString([], {
        hour: 'numeric',
        minute: '2-digit',
      });
      setVoiceHistory((prev) => [
        {
          id: `vh-${Date.now()}`,
          spoken: rawCommand,
          response: reply,
          timestamp: timeStr,
        },
        ...prev.slice(0, 14),
      ]);

      return { reply, needsConfirmation };
    },
    [activeProfile.apps, activeTrack.title, handleLaunchApp, rotateWallpaperBalanced]
  );

  // TV Remote / Keyboard D-Pad Global Navigation
  const handleBackAction = useCallback(() => {
    if (screensaverActive) {
      setScreensaverActive(false);
      return;
    }
    if (launchingItem) {
      setLaunchingItem(null);
      return;
    }
    if (musicPlayerOpen) {
      setMusicPlayerOpen(false);
      return;
    }
    if (searchOpen) {
      setSearchOpen(false);
      return;
    }
    if (voiceOpen) {
      setVoiceOpen(false);
      return;
    }
    if (profilesOpen) {
      setProfilesOpen(false);
      return;
    }
    if (activeScreen !== 'home') {
      setActiveScreen('home');
    }
  }, [
    screensaverActive,
    launchingItem,
    musicPlayerOpen,
    searchOpen,
    voiceOpen,
    profilesOpen,
    activeScreen,
  ]);

  const dispatchRemoteKey = useCallback(
    (key: string) => {
      lastActivityRef.current = Date.now();
      if (screensaverActive) {
        setScreensaverActive(false);
        return;
      }

      if (key === 'Escape') {
        handleBackAction();
        return;
      }

      // On Home with no modal open, D-Pad Left/Right glides across favorite apps smoothly
      const anyModalOpen =
        musicPlayerOpen || searchOpen || voiceOpen || profilesOpen || Boolean(launchingItem);

      if (activeScreen === 'home' && !anyModalOpen) {
        const dockTotal = Math.min(7, favoriteApps.length) + 1; // 7 favorites + 8th All Apps tile
        if (key === 'ArrowRight') {
          const next = (focusedFavIndex + 1) % dockTotal;
          setFocusedFavIndex(next);
          document.querySelector<HTMLElement>(`[data-home-fav="${next}"]`)?.focus();
          return;
        }
        if (key === 'ArrowLeft') {
          const prev = (focusedFavIndex - 1 + dockTotal) % dockTotal;
          setFocusedFavIndex(prev);
          document.querySelector<HTMLElement>(`[data-home-fav="${prev}"]`)?.focus();
          return;
        }
      }

      // Generic D-Pad focus cycle across visible .tv-focusable elements
      if (key === 'ArrowRight' || key === 'ArrowDown' || key === 'ArrowLeft' || key === 'ArrowUp') {
        const focusables = Array.from(
          document.querySelectorAll<HTMLElement>('.tv-focusable:not([disabled])')
        ).filter((el) => el.offsetParent !== null);
        if (focusables.length === 0) return;
        const idx = focusables.indexOf(document.activeElement as HTMLElement);
        const step = key === 'ArrowRight' || key === 'ArrowDown' ? 1 : -1;
        const nextIdx = idx === -1 ? 0 : (idx + step + focusables.length) % focusables.length;
        focusables[nextIdx]?.focus();
        return;
      }

      if (key === 'Enter') {
        const activeEl = document.activeElement as HTMLElement | null;
        const dockFavCount = Math.min(7, favoriteApps.length);
        if (activeEl && activeEl !== document.body) {
          activeEl.click();
        } else if (activeScreen === 'home' && !anyModalOpen) {
          if (focusedFavIndex === dockFavCount) {
            setActiveScreen('apps');
          } else if (favoriteApps[focusedFavIndex]) {
            handleLaunchApp(favoriteApps[focusedFavIndex]);
          }
        }
      }
    },
    [
      screensaverActive,
      handleBackAction,
      musicPlayerOpen,
      searchOpen,
      voiceOpen,
      profilesOpen,
      launchingItem,
      activeScreen,
      favoriteApps,
      focusedFavIndex,
      handleLaunchApp,
    ]
  );

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (screensaverActive) {
        e.preventDefault();
        setScreensaverActive(false);
        lastActivityRef.current = Date.now();
        return;
      }

      const tag = (e.target as HTMLElement | null)?.tagName;
      const isTyping = tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT';

      if (e.key === 'Escape') {
        e.preventDefault();
        handleBackAction();
        return;
      }

      if (isTyping) return;

      if (e.key === 'Backspace') {
        e.preventDefault();
        handleBackAction();
        return;
      }

      if (
        e.key === 'ArrowUp' ||
        e.key === 'ArrowDown' ||
        e.key === 'ArrowLeft' ||
        e.key === 'ArrowRight'
      ) {
        e.preventDefault();
        dispatchRemoteKey(e.key);
        return;
      }

      if (e.key === 's' || e.key === 'S') {
        setScreensaverActive(true);
      } else if (e.key === 'm' || e.key === 'M') {
        setMusicPlayerOpen((v) => !v);
      } else if (e.key === 'v' || e.key === 'V') {
        setVoiceOpen((v) => !v);
      } else if (e.key === '/' || e.key === 'f' || e.key === 'F') {
        e.preventDefault();
        setSearchOpen(true);
      } else if (e.key === 'r' || e.key === 'R') {
        setRemoteOpen((v) => !v);
      } else if (e.key === ']') {
        rotateWallpaperBalanced(1);
      } else if (e.key === '[') {
        rotateWallpaperBalanced(-1);
      }
    };

    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [screensaverActive, handleBackAction, dispatchRemoteKey, rotateWallpaperBalanced]);

  const navItems: { id: ActiveScreen; label: string }[] = [
    { id: 'home', label: 'Home' },
    { id: 'watchlist', label: 'Watchlist' },
    { id: 'apps', label: 'Apps' },
    { id: 'settings', label: 'Settings' },
  ];

  return (
    <div
      onPointerMove={handlePointerMove}
      onClick={() => {
        if (screensaverActive) {
          setScreensaverActive(false);
          lastActivityRef.current = Date.now();
        }
      }}
      className={`relative h-screen w-screen overflow-hidden select-none ${
        activeProfile.appearance.fontScale === 'large' ? 'text-[17px]' : 'text-[15px]'
      }`}
    >
      {/* Full-Screen Cinematic Wallpaper + Stable 2.5D Depth Engine */}
      <WallpaperBackdrop
        wallpaper={activeWallpaper}
        settings={activeProfile.wallpaper}
        depth={activeProfile.depth}
        parallaxOffset={combinedParallax}
        screensaverActive={screensaverActive}
        blurOverride={
          activeScreen === 'home'
            ? activeProfile.wallpaper.blurPx
            : Math.max(activeProfile.wallpaper.blurPx, 10)
        }
        dimOverride={activeScreen === 'home' ? undefined : 0.34}
      />

      {/* ALL LAUNCHER CHROME HIDES COMPLETELY DURING WALLPAPER-ONLY IDLE SCREENSAVER */}
      <div
        className={`relative z-10 h-full w-full transition-opacity duration-500 ${
          screensaverActive ? 'opacity-0 pointer-events-none' : 'opacity-100'
        }`}
      >
        {/* Minimal Icon-Only Top Bar (Exact Photo 4 Top Header: Left MI Logo, Right Search | Settings | Wi-Fi | Mic | Time) */}
        <header className="fixed top-0 inset-x-0 z-30 flex items-center justify-between gap-4 px-6 sm:px-10 md:px-12 py-4">
          {/* Top-Left: Geometric MI Mark + Contextual Sub-Screen Pills when not on Home */}
          <div className="flex items-center gap-4">
            <button
              type="button"
              onClick={() => setActiveScreen('home')}
              title="MI Cinematic Home"
              className="tv-focusable inline-flex items-center gap-2 px-2.5 py-1 rounded-xl hover:bg-white/10 cursor-pointer"
            >
              <span
                className="text-xl sm:text-2xl font-black tracking-tighter text-white drop-shadow-[0_2px_10px_rgba(0,0,0,0.5)]"
                style={{ fontFamily: 'var(--font-display)' }}
              >
                MI
              </span>
            </button>

            {activeScreen !== 'home' && (
              <nav
                aria-label="Launcher Pages"
                className="flex items-center gap-1.5 px-2 py-1 rounded-full bg-black/35 backdrop-blur-md border border-white/15"
              >
                {navItems.map((item) => {
                  const active = activeScreen === item.id;
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => setActiveScreen(item.id)}
                      className={`tv-focusable px-3 py-1 rounded-full text-xs font-semibold cursor-pointer transition-colors ${
                        active
                          ? 'bg-white text-slate-950'
                          : 'text-amber-50/80 hover:text-white'
                      }`}
                    >
                      {item.label}
                    </button>
                  );
                })}
              </nav>
            )}
          </div>

          {/* Top-Right: Icon-Only Cluster (Search | Settings | Wi-Fi | Mic | 8:45 PM) matching Photo 4 */}
          <div className="flex items-center gap-2 sm:gap-3 shrink-0">
            <button
              type="button"
              onClick={() => setSearchOpen(true)}
              aria-label="Search"
              title="Search (/)"
              className="tv-focusable p-2 rounded-full text-amber-50/90 hover:text-white hover:bg-white/15 cursor-pointer transition-colors"
            >
              <Search size={18} />
            </button>

            <button
              type="button"
              onClick={() =>
                setActiveScreen((cur) => (cur === 'settings' ? 'home' : 'settings'))
              }
              aria-label="Launcher Settings"
              title="Launcher Settings"
              className={`tv-focusable p-2 rounded-full cursor-pointer transition-colors ${
                activeScreen === 'settings'
                  ? 'bg-white/20 text-white'
                  : 'text-amber-50/90 hover:text-white hover:bg-white/15'
              }`}
            >
              <Settings size={18} />
            </button>

            <button
              type="button"
              onClick={() => {
                setSettingsInitialSection('system');
                setActiveScreen('settings');
              }}
              aria-label="Wi-Fi & Network Settings"
              title="Wi-Fi & Android TV System Settings"
              className="tv-focusable p-2 rounded-full text-amber-50/90 hover:text-white hover:bg-white/15 cursor-pointer transition-colors"
            >
              <Wifi size={18} />
            </button>

            <button
              type="button"
              onClick={() => setVoiceOpen(true)}
              aria-label="Voice Assistant"
              title="Voice Assistant (V)"
              className="tv-focusable p-2 rounded-full text-amber-50/90 hover:text-white hover:bg-white/15 cursor-pointer transition-colors"
            >
              <Mic size={18} />
            </button>

            <button
              type="button"
              onClick={() => setRemoteOpen((v) => !v)}
              aria-label="Toggle TV remote simulator"
              title="On-Screen TV Remote (R)"
              className={`tv-focusable hidden sm:inline-flex p-2 rounded-full cursor-pointer transition-colors ${
                remoteOpen
                  ? 'bg-amber-400/30 text-white'
                  : 'text-amber-50/85 hover:text-white hover:bg-white/15'
              }`}
            >
              <Gamepad2 size={18} />
            </button>

            {/* Compact Top-Right Clock Readout (e.g. "8:45 PM" in Photo 4) */}
            <button
              type="button"
              onClick={() => setProfilesOpen(true)}
              title={`Active Profile: ${activeProfile.name} — Click to switch profiles`}
              className="tv-focusable ml-1 text-xs sm:text-sm font-semibold tracking-tight text-amber-50/95 hover:text-white tabular-nums cursor-pointer"
            >
              {new Date().toLocaleTimeString([], {
                hour: 'numeric',
                minute: '2-digit',
              })}
            </button>
          </div>
        </header>

        {/* iPhone Lock-Screen Depth Clock + Dynamic Island Behind Subjects (Home Only) */}
        {activeScreen === 'home' && !screensaverActive && (
          <DynamicIslandClock
            settings={activeProfile.clock}
            activeWallpaper={activeWallpaper}
            parallaxOffset={combinedParallax}
            onClickSettings={() => {
              setSettingsInitialSection('home');
              setActiveScreen('settings');
            }}
          />
        )}

        {/* Active Screen Stage */}
        {activeScreen === 'home' && (
          <HomeView
            profile={activeProfile}
            favoriteApps={favoriteApps}
            tracks={state.tracks}
            activeTrack={activeTrack}
            audio={audioSnap}
            focusedFavIndex={focusedFavIndex}
            onFocusFav={setFocusedFavIndex}
            onLaunchApp={handleLaunchApp}
            onReorderFavorite={(appId, dir) => {
              updateActiveProfile((p) => {
                const currentFavs = favoriteApps.map((a) => a.id);
                const idx = currentFavs.indexOf(appId);
                if (idx === -1) return p;
                const swapIdx = idx + dir;
                if (swapIdx < 0 || swapIdx >= currentFavs.length) return p;
                const next = [...currentFavs];
                [next[idx], next[swapIdx]] = [next[swapIdx], next[idx]];
                return { ...p, favoriteOrder: next };
              });
            }}
            onOpenAppsDrawer={() => setActiveScreen('apps')}
            onOpenMusicPlayer={() => setMusicPlayerOpen(true)}
            onTogglePlay={() => void launcherAudioEngine.togglePlay()}
            onPrevTrack={handlePrevTrack}
            onNextTrack={handleNextTrack}
            onSelectTrack={handleSelectTrack}
            onSeek={(sec) => launcherAudioEngine.seek(sec)}
            onNavigateScreen={setActiveScreen}
          />
        )}

        {activeScreen === 'watchlist' && (
          <WatchlistView
            items={activeProfile.watchlist}
            apps={activeProfile.apps.filter((a) => !a.isHidden)}
            glassOpacity={activeProfile.appearance.glassTransparency}
            borderOpacity={activeProfile.appearance.borderVisibility}
            onAddItem={(item) =>
              updateActiveProfile((p) => ({
                ...p,
                watchlist: [
                  { ...item, id: `wl-${Date.now()}`, addedAt: Date.now() },
                  ...p.watchlist,
                ],
              }))
            }
            onRemoveItem={(id) =>
              updateActiveProfile((p) => ({
                ...p,
                watchlist: p.watchlist.filter((w) => w.id !== id),
              }))
            }
            onOpenItem={handleOpenWatchlistItem}
          />
        )}

        {activeScreen === 'apps' && (
          <AppsDrawerView
            profile={activeProfile}
            onLaunchApp={handleLaunchApp}
            onToggleFavorite={(appId) =>
              updateActiveProfile((p) => {
                const target = p.apps.find((a) => a.id === appId);
                if (!target) return p;
                const nextFav = !target.isFavorite;
                return {
                  ...p,
                  apps: p.apps.map((a) =>
                    a.id === appId ? { ...a, isFavorite: nextFav } : a
                  ),
                  favoriteOrder: nextFav
                    ? [...p.favoriteOrder.filter((id) => id !== appId), appId]
                    : p.favoriteOrder.filter((id) => id !== appId),
                };
              })
            }
            onToggleHidden={(appId) =>
              updateActiveProfile((p) => ({
                ...p,
                apps: p.apps.map((a) =>
                  a.id === appId ? { ...a, isHidden: !a.isHidden } : a
                ),
              }))
            }
            onRenameApp={(appId, customLabel) =>
              updateActiveProfile((p) => ({
                ...p,
                apps: p.apps.map((a) =>
                  a.id === appId
                    ? { ...a, customLabel: customLabel || undefined }
                    : a
                ),
              }))
            }
            onUploadCustomIcon={handleUploadCustomIcon}
            onRestoreOriginalIcon={handleRestoreOriginalIcon}
            onAddCustomApp={(name, packageName, launchUrl, category) =>
              updateActiveProfile((p) => {
                const id = `app-custom-${Date.now()}`;
                const entry: AppEntry = {
                  id,
                  packageName,
                  name,
                  category,
                  accentColor: '#2563EB',
                  glyph: 'tv',
                  launchUrl: launchUrl || undefined,
                  isFavorite: false,
                  isHidden: false,
                  isCustomApp: true,
                };
                return {
                  ...p,
                  apps: [...p.apps, entry],
                  appOrder: [...p.appOrder, id],
                };
              })
            }
            onCreateFolder={(name) =>
              updateActiveProfile((p) => ({
                ...p,
                folders: [
                  ...p.folders,
                  { id: `folder-${Date.now()}`, name, appIds: [] },
                ],
              }))
            }
            onRenameFolder={(folderId, name) =>
              updateActiveProfile((p) => ({
                ...p,
                folders: p.folders.map((f) =>
                  f.id === folderId ? { ...f, name } : f
                ),
              }))
            }
            onDeleteFolder={(folderId) =>
              updateActiveProfile((p) => ({
                ...p,
                folders: p.folders.filter((f) => f.id !== folderId),
              }))
            }
            onToggleAppInFolder={(folderId, appId) =>
              updateActiveProfile((p) => ({
                ...p,
                folders: p.folders.map((f) => {
                  if (f.id !== folderId) return f;
                  const exists = f.appIds.includes(appId);
                  return {
                    ...f,
                    appIds: exists
                      ? f.appIds.filter((id) => id !== appId)
                      : [...f.appIds, appId],
                  };
                }),
              }))
            }
            onChangeSort={(sortBy: DrawerSortOption) =>
              updateActiveProfile((p) => ({
                ...p,
                drawer: { ...p.drawer, sortBy },
              }))
            }
          />
        )}

        {activeScreen === 'settings' && (
          <SettingsView
            key={settingsInitialSection}
            initialSection={settingsInitialSection}
            state={state}
            profile={activeProfile}
            wallpapers={state.wallpapers}
            onUpdateProfile={updateActiveProfile}
            onApplyWallpaper={applyWallpaper}
            onNextWallpaper={() => rotateWallpaperBalanced(1)}
            onPrevWallpaper={() => rotateWallpaperBalanced(-1)}
            onToggleFavoriteWallpaper={(id) =>
              setState((prev) => ({
                ...prev,
                wallpapers: prev.wallpapers.map((w) =>
                  w.id === id ? { ...w, favorite: !w.favorite } : w
                ),
              }))
            }
            onUploadLocalWallpapers={handleUploadLocalWallpapers}
            onDeleteLocalWallpaper={handleDeleteLocalWallpaper}
            onEnterScreensaver={() => setScreensaverActive(true)}
            onOpenProfilesModal={() => setProfilesOpen(true)}
            onOpenMusicPlayer={() => setMusicPlayerOpen(true)}
            onImportLocalAudio={handleImportLocalAudio}
            onClearVoiceHistory={() => setVoiceHistory([])}
            onRestoreState={(nextState) => setState(nextState)}
            onResetAllSettings={() => {
              const fresh = resetLauncherStorage();
              setState(fresh);
            }}
          />
        )}

        {/* Full-Screen Music Player */}
        <MusicPlayerModal
          open={musicPlayerOpen}
          tracks={state.tracks}
          activeTrack={activeTrack}
          audio={audioSnap}
          onClose={() => setMusicPlayerOpen(false)}
          onSelectTrack={handleSelectTrack}
          onTogglePlay={() => void launcherAudioEngine.togglePlay()}
          onPrev={handlePrevTrack}
          onNext={handleNextTrack}
          onSeek={(sec) => launcherAudioEngine.seek(sec)}
          onVolumeChange={(vol) => {
            launcherAudioEngine.setVolume(vol);
            updateActiveProfile((p) => ({
              ...p,
              music: { ...p.music, volume: vol },
            }));
          }}
          onImportLocalAudio={handleImportLocalAudio}
          onOpenAppsDrawer={() => setActiveScreen('apps')}
        />

        {/* Search Overlay */}
        <SearchModal
          open={searchOpen}
          profile={activeProfile}
          wallpapers={state.wallpapers}
          onClose={() => setSearchOpen(false)}
          onLaunchApp={handleLaunchApp}
          onOpenWatchlistItem={handleOpenWatchlistItem}
          onApplyWallpaper={applyWallpaper}
          onSaveHistory={(q) =>
            updateActiveProfile((p) => ({
              ...p,
              search: {
                ...p.search,
                history: [q, ...p.search.history.filter((h) => h !== q)].slice(0, 8),
              },
            }))
          }
          onClearHistory={() =>
            updateActiveProfile((p) => ({
              ...p,
              search: { ...p.search, history: [] },
            }))
          }
          onTriggerVoice={() => setVoiceOpen(true)}
        />

        {/* Voice Assistant Overlay */}
        <VoiceAssistantModal
          open={voiceOpen}
          settings={activeProfile.voice}
          history={voiceHistory}
          onClose={() => setVoiceOpen(false)}
          onToggleMicOff={() =>
            updateActiveProfile((p) => ({
              ...p,
              voice: { ...p.voice, micOffMode: !p.voice.micOffMode },
            }))
          }
          onClearHistory={() => setVoiceHistory([])}
          onExecuteCommand={handleExecuteVoiceCommand}
        />

        {/* Family Profiles Overlay */}
        <ProfileSwitcherModal
          open={profilesOpen}
          profiles={state.profiles}
          activeProfileId={state.activeProfileId}
          onClose={() => setProfilesOpen(false)}
          onSelectProfile={(id) =>
            setState((prev) => ({ ...prev, activeProfileId: id }))
          }
          onCreateProfile={(name, color) => {
            const newProf = createProfile(
              `profile-${Date.now()}`,
              name,
              color,
              state.wallpapers[state.profiles.length % state.wallpapers.length]?.id ??
                'wp-cinema-noir'
            );
            setState((prev) => ({
              ...prev,
              activeProfileId: newProf.id,
              profiles: [...prev.profiles, newProf],
            }));
          }}
          onRenameProfile={(id, name) =>
            setState((prev) => ({
              ...prev,
              profiles: prev.profiles.map((p) =>
                p.id === id ? { ...p, name } : p
              ),
            }))
          }
          onDeleteProfile={(id) =>
            setState((prev) => {
              if (prev.profiles.length <= 1) return prev;
              const remaining = prev.profiles.filter((p) => p.id !== id);
              return {
                ...prev,
                profiles: remaining,
                activeProfileId:
                  prev.activeProfileId === id
                    ? remaining[0].id
                    : prev.activeProfileId,
              };
            })
          }
        />

        {/* Optional Mi TV Remote Overlay */}
        <RemoteControlOverlay
          open={remoteOpen}
          onClose={() => setRemoteOpen(false)}
          onPressKey={dispatchRemoteKey}
          onHome={() => {
            setMusicPlayerOpen(false);
            setSearchOpen(false);
            setVoiceOpen(false);
            setProfilesOpen(false);
            setActiveScreen('home');
          }}
          onBack={handleBackAction}
          onVoice={() => setVoiceOpen(true)}
          onScreensaver={() => setScreensaverActive(true)}
          onMusic={() => setMusicPlayerOpen(true)}
        />

        {/* Clean App / Content Launch Bridge Modal (No iframe-blocked window.open) */}
        {launchingItem && (
          <div className="fixed inset-0 z-50 bg-black/65 backdrop-blur-lg flex items-center justify-center p-6">
            <div className="w-full max-w-md rounded-[26px] bg-[#0B101B] border border-white/15 p-6 space-y-4 shadow-2xl">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <h2 className="text-lg font-semibold text-white">
                    {launchingItem.title}
                  </h2>
                  {launchingItem.packageName && (
                    <p className="text-xs font-mono text-blue-300 mt-0.5">
                      {launchingItem.packageName}
                    </p>
                  )}
                </div>
                <button
                  type="button"
                  onClick={() => setLaunchingItem(null)}
                  aria-label="Close launch dialog"
                  className="tv-focusable p-1.5 rounded-lg text-slate-400 hover:text-white hover:bg-white/10 cursor-pointer"
                >
                  <X size={16} />
                </button>
              </div>
              <p className="text-xs text-slate-300 leading-relaxed">
                {launchingItem.subtitle}
              </p>
              <div className="flex items-center justify-end gap-2.5 pt-2">
                <button
                  type="button"
                  onClick={() => setLaunchingItem(null)}
                  className="tv-focusable px-4 py-2 rounded-xl bg-white/10 hover:bg-white/18 text-xs text-white cursor-pointer"
                >
                  Stay in Launcher
                </button>
                {launchingItem.url && (
                  <a
                    href={launchingItem.url}
                    target="_blank"
                    rel="noopener noreferrer"
                    onClick={() => setLaunchingItem(null)}
                    className="tv-focusable inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-500 text-xs font-medium text-white"
                  >
                    <ExternalLink size={14} />
                    <span>Open App</span>
                  </a>
                )}
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
