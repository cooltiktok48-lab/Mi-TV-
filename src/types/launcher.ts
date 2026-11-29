export type ActiveScreen = 'home' | 'watchlist' | 'apps' | 'settings';

export type WallpaperCategory =
  | 'cinema'
  | 'family'
  | 'festival'
  | 'music'
  | 'custom';

export type ClockAnchor =
  | 'auto'
  | 'top-right'
  | 'top-left'
  | 'top-center'
  | 'middle-right';

export type ClockSize = 'compact' | 'medium' | 'comfortable';
export type ClockCornerShape = 'pill' | 'squircle' | 'rounded';
export type ClockAnimationStyle = 'fade' | 'slide' | 'minimal';
export type ClockTextStyle = 'crisp' | 'soft' | 'luminous';

export interface ClockSettings {
  visible: boolean;
  size: ClockSize;
  position: ClockAnchor;
  glassOpacity: number; // 0.1 - 0.85
  blurIntensity: number; // 0 - 32 px
  borderOpacity: number; // 0 - 0.5
  cornerShape: ClockCornerShape;
  shadowIntensity: number; // 0 - 1
  glowIntensity: number; // 0 - 1
  textStyle: ClockTextStyle;
  animationStyle: ClockAnimationStyle;
  wallpaperAdaptive: boolean;
  depthCoupled: boolean;
}

export interface WallpaperItem {
  id: string;
  title: string;
  category: WallpaperCategory;
  src: string; // URL or idb:// key resolved at runtime
  isLocal?: boolean;
  localKey?: string;
  favorite: boolean;
  safeClockAnchor: Exclude<ClockAnchor, 'auto'>;
  focalPoint: string; // CSS object-position e.g. "50% 45%"
  depthProfile: 'layered' | 'horizon' | 'studio';
  addedAt: number;
}

export type RotationInterval = 'manual' | '6h' | '12h' | 'daily';
export type WallpaperTransition = 'crossfade' | 'dissolve' | 'depth-shift';
export type WallpaperScaleMode = 'cover' | 'cinematic-crop' | 'contain';

export interface WallpaperSettings {
  activeWallpaperId: string;
  rotationInterval: RotationInterval;
  rotationCategories: WallpaperCategory[];
  lastRotatedAt: number;
  blurPx: number; // 0 - 20
  dimOverlay: number; // 0 - 0.6
  scaleMode: WallpaperScaleMode;
  focalOffsetY: number; // -20 to 20 (%)
  transitionStyle: WallpaperTransition;
  screensaverTimeoutSec: number; // 0 = off, 15, 60, 180, 300, 600
}

export interface DepthSettings {
  enabled: boolean;
  intensity: number; // 0 - 100
  foregroundSeparation: boolean;
  focusResponse: boolean;
}

export interface AppEntry {
  id: string;
  packageName: string; // Real Android TV package identifier
  name: string;
  customLabel?: string;
  category: 'Streaming' | 'Media' | 'Music' | 'Utilities' | 'Custom';
  accentColor: string;
  glyph: string; // SVG glyph identifier
  launchUrl?: string; // Supported web launch destination in browser preview
  customIconKey?: string; // IndexedDB blob key for local custom icon
  isFavorite: boolean;
  isHidden: boolean;
  lastUsedAt?: number;
  isCustomApp?: boolean;
}

export interface AppFolder {
  id: string;
  name: string;
  appIds: string[];
}

export type IconSizeOption = 'compact' | 'standard' | 'large';
export type IconShapeOption = 'squircle' | 'rounded' | 'circle';
export type FocusAnimationOption = 'lift' | 'glow' | 'subtle';
export type OpenAnimationOption = 'zoom' | 'fade' | 'cinematic';
export type DrawerSortOption = 'custom' | 'alphabetical' | 'recent' | 'category';

export interface HomeLayoutSettings {
  iconSize: IconSizeOption;
  iconShape: IconShapeOption;
  showAppLabels: boolean;
  showMusicWidget: boolean;
  dockAlignment: 'left' | 'center';
  focusAnimation: FocusAnimationOption;
  openAnimation: OpenAnimationOption;
}

export interface DrawerSettings {
  columns: 4 | 5 | 6;
  gridSpacing: 'tight' | 'balanced' | 'spacious';
  iconSize: IconSizeOption;
  backdropBlur: number;
  glassOpacity: number;
  showSearchBar: boolean;
  showLabels: boolean;
  sortBy: DrawerSortOption;
}

export type ContentAvailability = 'included' | 'rent' | 'buy' | 'unknown';

export interface WatchlistItem {
  id: string;
  title: string;
  mediaType: 'Movie' | 'Series' | 'Documentary' | 'Live';
  appId: string;
  appName: string;
  deepLinkUrl?: string;
  availability: ContentAvailability;
  year?: string;
  notes?: string;
  addedAt: number;
}

export interface MusicTrack {
  id: string;
  title: string;
  artist: string;
  album: string;
  artworkSrc: string;
  durationSec: number;
  sourceType: 'synth-ambient' | 'local-file';
  localAudioKey?: string;
  synthPreset?: 'nocturne' | 'fjord' | 'velvet';
}

export interface MusicSettings {
  showWidgetOnHome: boolean;
  autoCinematicBackdrop: boolean;
  volume: number; // 0 - 1
  notificationListenerSimulated: boolean;
}

export interface SearchSettings {
  saveHistory: boolean;
  showSuggestions: boolean;
  onScreenKeyboard: boolean;
  history: string[];
}

export interface VoiceSettings {
  micOffMode: boolean;
  speakingRate: number; // 0.7 - 1.4
  assistantVolume: number; // 0 - 1
  confirmImportantActions: boolean;
  glassIntensity: number; // 0.3 - 0.9
}

export interface AppearanceSettings {
  accentTone: 'sapphire' | 'ice' | 'amber' | 'silver';
  glassTransparency: number; // 0.2 - 0.8
  borderVisibility: number; // 0.06 - 0.3
  shadowDepth: 'subtle' | 'cinematic' | 'deep';
  animationsEnabled: boolean;
  fontScale: 'standard' | 'large';
}

export interface LauncherProfile {
  id: string;
  name: string;
  avatarColor: string;
  createdAt: number;
  appearance: AppearanceSettings;
  clock: ClockSettings;
  wallpaper: WallpaperSettings;
  depth: DepthSettings;
  homeLayout: HomeLayoutSettings;
  drawer: DrawerSettings;
  music: MusicSettings;
  search: SearchSettings;
  voice: VoiceSettings;
  apps: AppEntry[];
  favoriteOrder: string[];
  appOrder: string[];
  folders: AppFolder[];
  watchlist: WatchlistItem[];
}

export interface LauncherState {
  activeProfileId: string;
  profiles: LauncherProfile[];
  wallpapers: WallpaperItem[];
  tracks: MusicTrack[];
}
