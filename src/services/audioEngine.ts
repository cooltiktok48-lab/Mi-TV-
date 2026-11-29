import { MusicTrack } from '../types/launcher';
import { loadLocalMediaBlob } from './storage';

type EngineListener = (snapshot: AudioSnapshot) => void;

export interface AudioSnapshot {
  isPlaying: boolean;
  currentTime: number;
  duration: number;
  volume: number;
  trackId: string | null;
  error: string | null;
}

/**
 * Real dual-mode audio engine:
 * 1. Plays local user-selected audio files (.mp3, .wav, .ogg, .flac, .m4a) via HTMLAudioElement.
 * 2. Synthesizes real harmonic cinematic ambient audio via Web Audio API for built-in stems.
 */
class LauncherAudioEngine {
  private audioEl: HTMLAudioElement | null = null;
  private objectUrl: string | null = null;
  private audioCtx: AudioContext | null = null;
  private masterGain: GainNode | null = null;
  private synthOscillators: OscillatorNode[] = [];
  private synthInterval: number | null = null;
  private tickInterval: number | null = null;

  private currentTrack: MusicTrack | null = null;
  private isPlaying = false;
  private currentTime = 0;
  private duration = 180;
  private volume = 0.72;
  private error: string | null = null;
  private listeners = new Set<EngineListener>();
  private onTrackEndedCb: (() => void) | null = null;

  subscribe(listener: EngineListener): () => void {
    this.listeners.add(listener);
    listener(this.getSnapshot());
    return () => {
      this.listeners.delete(listener);
    };
  }

  setOnTrackEnded(cb: () => void) {
    this.onTrackEndedCb = cb;
  }

  getSnapshot(): AudioSnapshot {
    return {
      isPlaying: this.isPlaying,
      currentTime: this.currentTime,
      duration: this.duration,
      volume: this.volume,
      trackId: this.currentTrack?.id ?? null,
      error: this.error,
    };
  }

  private emit() {
    const snap = this.getSnapshot();
    this.listeners.forEach((fn) => fn(snap));
  }

  private stopSynth() {
    if (this.synthInterval !== null) {
      window.clearInterval(this.synthInterval);
      this.synthInterval = null;
    }
    this.synthOscillators.forEach((osc) => {
      try {
        osc.stop();
        osc.disconnect();
      } catch {
        // already stopped
      }
    });
    this.synthOscillators = [];
  }

  private stopHtmlAudio() {
    if (this.audioEl) {
      this.audioEl.pause();
      this.audioEl.removeAttribute('src');
      this.audioEl.load();
    }
    if (this.objectUrl) {
      URL.revokeObjectURL(this.objectUrl);
      this.objectUrl = null;
    }
  }

  private stopTick() {
    if (this.tickInterval !== null) {
      window.clearInterval(this.tickInterval);
      this.tickInterval = null;
    }
  }

  async loadTrack(track: MusicTrack, autoPlay = false): Promise<void> {
    this.stopSynth();
    this.stopHtmlAudio();
    this.stopTick();
    this.currentTrack = track;
    this.currentTime = 0;
    this.duration = track.durationSec || 180;
    this.isPlaying = false;
    this.error = null;

    if (track.sourceType === 'local-file' && track.localAudioKey) {
      try {
        const blob = await loadLocalMediaBlob(track.localAudioKey);
        if (!blob) {
          this.error = 'Local audio file is no longer cached in storage.';
          this.emit();
          return;
        }
        this.objectUrl = URL.createObjectURL(blob);
        if (!this.audioEl) {
          this.audioEl = new Audio();
          this.audioEl.addEventListener('loadedmetadata', () => {
            if (this.audioEl && Number.isFinite(this.audioEl.duration)) {
              this.duration = Math.max(1, Math.floor(this.audioEl.duration));
              this.emit();
            }
          });
          this.audioEl.addEventListener('timeupdate', () => {
            if (this.audioEl) {
              this.currentTime = this.audioEl.currentTime;
              this.emit();
            }
          });
          this.audioEl.addEventListener('ended', () => {
            this.isPlaying = false;
            this.emit();
            this.onTrackEndedCb?.();
          });
        }
        this.audioEl.src = this.objectUrl;
        this.audioEl.volume = this.volume;
      } catch {
        this.error = 'Could not load local audio track.';
      }
    }

    this.emit();
    if (autoPlay && !this.error) {
      await this.play();
    }
  }

  private startSynthAudio(preset: 'nocturne' | 'fjord' | 'velvet') {
    const AudioContextCtor =
      window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!AudioContextCtor) {
      this.error = 'Web Audio API is unavailable in this browser.';
      return;
    }
    if (!this.audioCtx) {
      this.audioCtx = new AudioContextCtor();
    }
    if (this.audioCtx.state === 'suspended') {
      void this.audioCtx.resume();
    }

    const ctx = this.audioCtx;
    const master = ctx.createGain();
    master.gain.setValueAtTime(0.001, ctx.currentTime);
    master.gain.exponentialRampToValueAtTime(Math.max(0.01, this.volume * 0.14), ctx.currentTime + 0.8);

    const filter = ctx.createBiquadFilter();
    filter.type = 'lowpass';
    filter.frequency.setValueAtTime(preset === 'velvet' ? 620 : preset === 'fjord' ? 480 : 540, ctx.currentTime);
    filter.Q.setValueAtTime(1.4, ctx.currentTime);

    filter.connect(master);
    master.connect(ctx.destination);
    this.masterGain = master;

    const chordSets: Record<'nocturne' | 'fjord' | 'velvet', number[][]> = {
      nocturne: [
        [130.81, 196.0, 246.94, 293.66], // Cmaj9
        [110.0, 164.81, 220.0, 261.63],  // Am7
        [146.83, 220.0, 261.63, 329.63], // Dm9
        [98.0, 146.83, 196.0, 246.94],   // G6
      ],
      fjord: [
        [146.83, 220.0, 277.18, 329.63], // Dmaj9
        [123.47, 185.0, 246.94, 293.66], // Bm7
        [98.0, 146.83, 220.0, 246.94],   // Gmaj9
        [110.0, 164.81, 220.0, 277.18],  // A
      ],
      velvet: [
        [116.54, 174.61, 220.0, 261.63], // Bbmaj9
        [98.0, 146.83, 196.0, 233.08],   // Gm7
        [130.81, 196.0, 233.08, 293.66], // Cm9
        [87.31, 130.81, 174.61, 220.0],  // Fmaj7
      ],
    };

    const chords = chordSets[preset];
    let chordIndex = Math.floor(this.currentTime / 6) % chords.length;

    const initialChord = chords[chordIndex];
    this.synthOscillators = initialChord.map((freq, idx) => {
      const osc = ctx.createOscillator();
      osc.type = idx % 2 === 0 ? 'sine' : 'triangle';
      osc.frequency.setValueAtTime(freq, ctx.currentTime);
      osc.detune.setValueAtTime((idx - 1.5) * 4.5, ctx.currentTime);
      osc.connect(filter);
      osc.start();
      return osc;
    });

    this.synthInterval = window.setInterval(() => {
      if (!this.audioCtx || this.synthOscillators.length === 0) return;
      chordIndex = (chordIndex + 1) % chords.length;
      const nextChord = chords[chordIndex];
      const now = this.audioCtx.currentTime;
      this.synthOscillators.forEach((osc, i) => {
        osc.frequency.exponentialRampToValueAtTime(nextChord[i], now + 1.8);
      });
    }, 6000);
  }

  async play(): Promise<void> {
    if (!this.currentTrack) return;
    this.error = null;

    if (this.currentTrack.sourceType === 'local-file') {
      if (!this.audioEl) return;
      try {
        await this.audioEl.play();
        this.isPlaying = true;
      } catch {
        this.error = 'Playback blocked by browser policy. Press Play again to start audio.';
        this.isPlaying = false;
      }
      this.emit();
      return;
    }

    // Real Web Audio ambient synthesizer playback
    this.stopSynth();
    this.startSynthAudio(this.currentTrack.synthPreset ?? 'nocturne');
    this.isPlaying = true;
    this.stopTick();
    this.tickInterval = window.setInterval(() => {
      if (!this.isPlaying) return;
      this.currentTime += 0.5;
      if (this.currentTime >= this.duration) {
        this.currentTime = 0;
        this.pause();
        this.onTrackEndedCb?.();
        return;
      }
      this.emit();
    }, 500);
    this.emit();
  }

  pause(): void {
    if (this.currentTrack?.sourceType === 'local-file') {
      this.audioEl?.pause();
    } else {
      this.stopSynth();
      this.stopTick();
    }
    this.isPlaying = false;
    this.emit();
  }

  async togglePlay(): Promise<void> {
    if (this.isPlaying) {
      this.pause();
    } else {
      await this.play();
    }
  }

  seek(seconds: number): void {
    const clamped = Math.max(0, Math.min(this.duration, seconds));
    this.currentTime = clamped;
    if (this.currentTrack?.sourceType === 'local-file' && this.audioEl) {
      this.audioEl.currentTime = clamped;
    }
    this.emit();
  }

  setVolume(vol: number): void {
    this.volume = Math.max(0, Math.min(1, vol));
    if (this.audioEl) {
      this.audioEl.volume = this.volume;
    }
    if (this.masterGain && this.audioCtx) {
      this.masterGain.gain.setTargetAtTime(Math.max(0.001, this.volume * 0.14), this.audioCtx.currentTime, 0.1);
    }
    this.emit();
  }
}

export const launcherAudioEngine = new LauncherAudioEngine();
