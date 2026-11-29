import React, { useEffect, useRef, useState } from 'react';
import { Mic, MicOff, X, Trash2, Send, ShieldCheck, AlertTriangle } from 'lucide-react';
import { VoiceSettings } from '../types/launcher';

export interface VoiceHistoryEntry {
  id: string;
  spoken: string;
  response: string;
  timestamp: string;
}

export interface PendingVoiceConfirmation {
  description: string;
  onConfirm: () => void;
}

interface VoiceAssistantModalProps {
  open: boolean;
  settings: VoiceSettings;
  history: VoiceHistoryEntry[];
  onClose: () => void;
  onToggleMicOff: () => void;
  onClearHistory: () => void;
  onExecuteCommand: (
    commandText: string
  ) => { reply: string; needsConfirmation?: PendingVoiceConfirmation };
}

interface BrowserSpeechRecognition {
  lang: string;
  interimResults: boolean;
  continuous: boolean;
  onstart: (() => void) | null;
  onend: (() => void) | null;
  onerror: ((e: { error: string }) => void) | null;
  onresult: ((e: { results: ArrayLike<ArrayLike<{ transcript: string }> & { isFinal: boolean }> }) => void) | null;
  start: () => void;
  stop: () => void;
}

export const VoiceAssistantModal: React.FC<VoiceAssistantModalProps> = ({
  open,
  settings,
  history,
  onClose,
  onToggleMicOff,
  onClearHistory,
  onExecuteCommand,
}) => {
  const [listening, setListening] = useState(false);
  const [transcript, setTranscript] = useState('');
  const [manualInput, setManualInput] = useState('');
  const [statusError, setStatusError] = useState<string | null>(null);
  const [pendingConfirm, setPendingConfirm] = useState<PendingVoiceConfirmation | null>(null);
  const recognitionRef = useRef<BrowserSpeechRecognition | null>(null);

  const SpeechRecognitionCtor =
    typeof window !== 'undefined'
      ? (window as unknown as {
          SpeechRecognition?: new () => BrowserSpeechRecognition;
          webkitSpeechRecognition?: new () => BrowserSpeechRecognition;
        }).SpeechRecognition ||
        (window as unknown as {
          webkitSpeechRecognition?: new () => BrowserSpeechRecognition;
        }).webkitSpeechRecognition
      : undefined;

  const speechSupported = Boolean(SpeechRecognitionCtor);

  const stopListening = () => {
    try {
      recognitionRef.current?.stop();
    } catch {
      // already stopped
    }
    recognitionRef.current = null;
    setListening(false);
  };

  useEffect(() => {
    if (!open || settings.micOffMode) {
      stopListening();
    }
    return () => {
      stopListening();
    };
  }, [open, settings.micOffMode]);

  const speakReply = (text: string) => {
    if (typeof window === 'undefined' || !('speechSynthesis' in window)) return;
    try {
      window.speechSynthesis.cancel();
      const utterance = new SpeechSynthesisUtterance(text);
      utterance.rate = settings.speakingRate;
      utterance.volume = settings.assistantVolume;
      window.speechSynthesis.speak(utterance);
    } catch {
      // TTS unavailable
    }
  };

  const handleCommand = (text: string) => {
    const clean = text.trim();
    if (!clean) return;
    setTranscript(clean);
    const result = onExecuteCommand(clean);
    if (result.needsConfirmation && settings.confirmImportantActions) {
      setPendingConfirm(result.needsConfirmation);
      speakReply(`Please confirm: ${result.needsConfirmation.description}`);
    } else {
      if (result.needsConfirmation) {
        result.needsConfirmation.onConfirm();
      }
      speakReply(result.reply);
    }
  };

  const startListening = () => {
    setStatusError(null);
    if (settings.micOffMode) {
      setStatusError('Microphone privacy mode is enabled. Turn off Mic Off mode first.');
      return;
    }
    if (!SpeechRecognitionCtor) {
      setStatusError(
        'Browser Web Speech Recognition is unavailable here. Use the command input below or deploy the Kotlin Android TV app with SpeechRecognizer.'
      );
      return;
    }

    stopListening();
    const rec = new SpeechRecognitionCtor();
    rec.lang = 'en-US';
    rec.interimResults = true;
    rec.continuous = false;

    rec.onstart = () => {
      setListening(true);
      setTranscript('');
    };
    rec.onend = () => {
      setListening(false);
    };
    rec.onerror = (ev) => {
      setListening(false);
      if (ev.error === 'not-allowed') {
        setStatusError('Microphone permission was denied by the browser or device.');
      } else {
        setStatusError(`Voice recognition stopped (${ev.error}).`);
      }
    };
    rec.onresult = (ev) => {
      let combined = '';
      let isFinal = false;
      for (let i = 0; i < ev.results.length; i++) {
        combined += ev.results[i][0].transcript;
        if (ev.results[i].isFinal) isFinal = true;
      }
      setTranscript(combined);
      if (isFinal && combined.trim()) {
        handleCommand(combined);
      }
    };

    recognitionRef.current = rec;
    try {
      rec.start();
    } catch {
      setStatusError('Could not activate microphone.');
    }
  };

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-6 bg-black/65 backdrop-blur-xl"
      role="dialog"
      aria-modal="true"
      aria-label="Voice Assistant"
    >
      <div
        className="w-full max-w-2xl rounded-[28px] p-6 md:p-7 space-y-5 shadow-2xl"
        style={{
          backgroundColor: `rgba(10, 15, 28, ${Math.max(0.75, settings.glassIntensity)})`,
          border: '1px solid rgba(255, 255, 255, 0.14)',
        }}
      >
        {/* Header & Explicit Microphone Privacy Indicator */}
        <div className="flex items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div
              className={`w-11 h-11 rounded-2xl flex items-center justify-center border ${
                settings.micOffMode
                  ? 'bg-red-500/15 border-red-400/40 text-red-300'
                  : listening
                  ? 'bg-blue-500/25 border-blue-400/60 text-blue-200'
                  : 'bg-white/8 border-white/15 text-slate-200'
              }`}
            >
              {settings.micOffMode ? <MicOff size={20} /> : <Mic size={20} />}
            </div>
            <div>
              <h2 className="text-lg font-semibold text-white">Voice Interface</h2>
              <p className="text-xs text-slate-300">
                {settings.micOffMode
                  ? 'Microphone Off — Audio capture strictly disabled'
                  : listening
                  ? 'Microphone Active — Listening now'
                  : 'Microphone Idle — Press Listen to speak a command'}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onToggleMicOff}
              className={`tv-focusable px-3.5 py-2 rounded-xl text-xs font-medium border cursor-pointer ${
                settings.micOffMode
                  ? 'bg-red-500/18 border-red-400/40 text-red-200'
                  : 'bg-white/8 border-white/12 text-slate-200 hover:bg-white/15'
              }`}
            >
              {settings.micOffMode ? 'Mic Off: On' : 'Turn Mic Off'}
            </button>
            <button
              type="button"
              onClick={onClose}
              aria-label="Close voice interface"
              className="tv-focusable p-2 rounded-xl bg-white/8 hover:bg-white/15 text-white cursor-pointer"
            >
              <X size={18} />
            </button>
          </div>
        </div>

        {/* Listening & Transcript Display */}
        <div className="rounded-2xl p-5 bg-white/[0.04] border border-white/10 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <button
              type="button"
              disabled={settings.micOffMode}
              onClick={listening ? stopListening : startListening}
              className={`tv-focusable inline-flex items-center gap-2.5 px-5 py-2.5 rounded-xl text-sm font-medium cursor-pointer disabled:opacity-40 ${
                listening
                  ? 'bg-red-600 hover:bg-red-500 text-white'
                  : 'bg-blue-600 hover:bg-blue-500 text-white'
              }`}
            >
              {listening ? <MicOff size={16} /> : <Mic size={16} />}
              <span>{listening ? 'Stop Listening' : 'Start Listening'}</span>
            </button>

            <div className="flex items-center gap-2 text-xs text-slate-400">
              <ShieldCheck size={14} className="text-slate-300" />
              <span>Temporary session history only</span>
            </div>
          </div>

          {transcript && (
            <div className="text-base text-white font-medium">&ldquo;{transcript}&rdquo;</div>
          )}

          {statusError && (
            <div className="text-xs text-amber-200 bg-amber-500/12 border border-amber-400/30 rounded-xl p-3">
              {statusError}
            </div>
          )}

          {!speechSupported && !statusError && (
            <div className="text-xs text-slate-300 bg-white/5 border border-white/10 rounded-xl p-3">
              Web Speech Recognition is not supported in this browser engine. Type a TV command below to test command routing and speech feedback.
            </div>
          )}

          {/* Direct Command Fallback */}
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (!manualInput.trim()) return;
              handleCommand(manualInput);
              setManualInput('');
            }}
            className="flex items-center gap-2"
          >
            <input
              type="text"
              value={manualInput}
              onChange={(e) => setManualInput(e.target.value)}
              placeholder='Try: "open settings", "next wallpaper", "play music", "screensaver"'
              className="tv-focusable flex-1 px-3.5 py-2.5 rounded-xl bg-white/6 border border-white/12 text-xs text-white placeholder:text-slate-400"
            />
            <button
              type="submit"
              className="tv-focusable p-2.5 rounded-xl bg-white/12 hover:bg-white/20 text-white cursor-pointer"
              aria-label="Run command"
            >
              <Send size={15} />
            </button>
          </form>
        </div>

        {/* Important Action Confirmation */}
        {pendingConfirm && (
          <div className="rounded-2xl p-4 bg-amber-500/12 border border-amber-400/35 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div className="flex items-center gap-2.5 text-xs text-amber-100">
              <AlertTriangle size={16} className="shrink-0 text-amber-300" />
              <span>Confirm action: {pendingConfirm.description}</span>
            </div>
            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={() => setPendingConfirm(null)}
                className="tv-focusable px-3 py-1.5 rounded-lg bg-white/10 text-xs text-white cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  pendingConfirm.onConfirm();
                  setPendingConfirm(null);
                }}
                className="tv-focusable px-3.5 py-1.5 rounded-lg bg-amber-500 text-slate-950 text-xs font-semibold cursor-pointer"
              >
                Confirm
              </button>
            </div>
          </div>
        )}

        {/* Temporary Session History */}
        <div className="space-y-2.5">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400">
              Session Conversation ({history.length})
            </span>
            {history.length > 0 && (
              <button
                type="button"
                onClick={onClearHistory}
                className="tv-focusable inline-flex items-center gap-1.5 text-xs text-slate-400 hover:text-white px-2 py-1 rounded-lg cursor-pointer"
              >
                <Trash2 size={13} />
                <span>Clear History</span>
              </button>
            )}
          </div>

          <div className="max-h-44 overflow-y-auto space-y-2 pr-1">
            {history.map((entry) => (
              <div
                key={entry.id}
                className="rounded-xl p-3 bg-white/[0.03] border border-white/8 text-xs space-y-1"
              >
                <div className="flex items-center justify-between text-slate-400">
                  <span className="font-medium text-white">{entry.spoken}</span>
                  <span className="font-mono tabular-nums text-[11px]">{entry.timestamp}</span>
                </div>
                <div className="text-slate-300">{entry.response}</div>
              </div>
            ))}
            {history.length === 0 && (
              <p className="text-xs text-slate-500">
                No commands run in this session. History clears automatically on exit.
              </p>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
