import { LauncherState } from '../types/launcher';
import { createInitialLauncherState } from '../data/defaults';

const STATE_KEY = 'mi_cinematic_launcher_state_v4';
const DB_NAME = 'mi_cinematic_launcher_media';
const DB_VERSION = 1;
const STORE_NAME = 'blobs';

function openDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE_NAME)) {
        db.createObjectStore(STORE_NAME);
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

export async function saveLocalMediaBlob(key: string, blob: Blob): Promise<void> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_NAME, 'readwrite');
    tx.objectStore(STORE_NAME).put(blob, key);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

export async function loadLocalMediaBlob(key: string): Promise<Blob | null> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_NAME, 'readonly');
    const req = tx.objectStore(STORE_NAME).get(key);
    req.onsuccess = () => resolve((req.result as Blob) || null);
    req.onerror = () => reject(req.error);
  });
}

export async function deleteLocalMediaBlob(key: string): Promise<void> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_NAME, 'readwrite');
    tx.objectStore(STORE_NAME).delete(key);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

export function loadLauncherState(): LauncherState {
  try {
    const raw = localStorage.getItem(STATE_KEY);
    if (!raw) return createInitialLauncherState();
    const parsed = JSON.parse(raw) as LauncherState;
    if (!parsed || !Array.isArray(parsed.profiles) || parsed.profiles.length === 0) {
      return createInitialLauncherState();
    }
    // Ensure activeProfileId exists
    const exists = parsed.profiles.some((p) => p.id === parsed.activeProfileId);
    if (!exists) {
      parsed.activeProfileId = parsed.profiles[0].id;
    }
    return parsed;
  } catch {
    return createInitialLauncherState();
  }
}

export function saveLauncherState(state: LauncherState): void {
  try {
    localStorage.setItem(STATE_KEY, JSON.stringify(state));
  } catch {
    // Storage quota exceeded - ignore silently rather than crashing TV UI
  }
}

export function resetLauncherStorage(): LauncherState {
  try {
    localStorage.removeItem(STATE_KEY);
  } catch {
    // ignore
  }
  return createInitialLauncherState();
}

export function exportSettingsBackup(state: LauncherState): string {
  return JSON.stringify(
    {
      schema: 'mi-cinematic-launcher-backup-v1',
      exportedAt: new Date().toISOString(),
      state,
    },
    null,
    2
  );
}

export function parseSettingsBackup(jsonText: string): LauncherState | null {
  try {
    const parsed = JSON.parse(jsonText);
    const candidate = parsed?.state ?? parsed;
    if (
      candidate &&
      Array.isArray(candidate.profiles) &&
      candidate.profiles.length > 0 &&
      typeof candidate.activeProfileId === 'string'
    ) {
      return candidate as LauncherState;
    }
    return null;
  } catch {
    return null;
  }
}
