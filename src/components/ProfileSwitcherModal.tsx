import React, { useState } from 'react';
import { X, UserPlus, Check, Trash2, Edit3 } from 'lucide-react';
import { LauncherProfile } from '../types/launcher';

interface ProfileSwitcherModalProps {
  open: boolean;
  profiles: LauncherProfile[];
  activeProfileId: string;
  onClose: () => void;
  onSelectProfile: (id: string) => void;
  onCreateProfile: (name: string, color: string) => void;
  onRenameProfile: (id: string, name: string) => void;
  onDeleteProfile: (id: string) => void;
}

const AVATAR_COLORS = ['#2563EB', '#0284C7', '#4F46E5', '#0D9488', '#D97706', '#DC2626'];

export const ProfileSwitcherModal: React.FC<ProfileSwitcherModalProps> = ({
  open,
  profiles,
  activeProfileId,
  onClose,
  onSelectProfile,
  onCreateProfile,
  onRenameProfile,
  onDeleteProfile,
}) => {
  const [newName, setNewName] = useState('');
  const [newColor, setNewColor] = useState(AVATAR_COLORS[0]);
  const [renamingId, setRenamingId] = useState<string | null>(null);
  const [renameDraft, setRenameDraft] = useState('');

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 bg-black/70 backdrop-blur-xl flex items-center justify-center p-6"
      role="dialog"
      aria-modal="true"
      aria-label="Family Profiles"
    >
      <div className="w-full max-w-2xl rounded-[28px] bg-[#0B101B] border border-white/15 p-6 md:p-7 space-y-6 shadow-2xl">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-semibold text-white">Family Profiles</h2>
            <p className="text-xs text-slate-400 mt-0.5">
              Each profile persists its own favorites, app order, custom icons, wallpapers, clock, and layout.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close profile switcher"
            className="tv-focusable p-2 rounded-xl bg-white/8 hover:bg-white/16 text-white cursor-pointer"
          >
            <X size={18} />
          </button>
        </div>

        {/* Profile Cards */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
          {profiles.map((prof) => {
            const active = prof.id === activeProfileId;
            return (
              <div
                key={prof.id}
                className={`rounded-2xl p-4 border flex flex-col gap-3 ${
                  active
                    ? 'bg-blue-600/18 border-blue-400/60'
                    : 'bg-white/[0.04] border-white/10 hover:border-white/25'
                }`}
              >
                <div className="flex items-center gap-3">
                  <div
                    className="w-11 h-11 rounded-2xl flex items-center justify-center text-base font-semibold text-white shrink-0"
                    style={{ backgroundColor: prof.avatarColor }}
                  >
                    {prof.name.slice(0, 1).toUpperCase()}
                  </div>
                  <div className="min-w-0 flex-1">
                    {renamingId === prof.id ? (
                      <form
                        onSubmit={(e) => {
                          e.preventDefault();
                          if (renameDraft.trim()) onRenameProfile(prof.id, renameDraft.trim());
                          setRenamingId(null);
                        }}
                        className="flex items-center gap-1.5"
                      >
                        <input
                          type="text"
                          autoFocus
                          value={renameDraft}
                          onChange={(e) => setRenameDraft(e.target.value)}
                          className="tv-focusable w-full px-2.5 py-1 rounded-lg bg-white/10 border border-white/20 text-xs text-white"
                        />
                        <button
                          type="submit"
                          className="tv-focusable p-1.5 rounded-lg bg-blue-600 text-white cursor-pointer"
                        >
                          <Check size={13} />
                        </button>
                      </form>
                    ) : (
                      <>
                        <div className="text-sm font-semibold text-white truncate">{prof.name}</div>
                        <div className="text-[11px] text-slate-400">
                          {prof.favoriteOrder.length} favorites · {prof.watchlist.length} watchlist
                        </div>
                      </>
                    )}
                  </div>
                </div>

                <div className="flex items-center justify-between pt-2 border-t border-white/8">
                  <button
                    type="button"
                    onClick={() => {
                      onSelectProfile(prof.id);
                      onClose();
                    }}
                    className={`tv-focusable px-3.5 py-1.5 rounded-xl text-xs font-medium cursor-pointer ${
                      active
                        ? 'bg-white text-slate-950'
                        : 'bg-white/10 hover:bg-white/20 text-white'
                    }`}
                  >
                    {active ? 'Active Profile' : 'Switch'}
                  </button>

                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      onClick={() => {
                        setRenamingId(prof.id);
                        setRenameDraft(prof.name);
                      }}
                      aria-label={`Rename ${prof.name}`}
                      className="tv-focusable p-1.5 rounded-lg text-slate-300 hover:text-white hover:bg-white/10 cursor-pointer"
                    >
                      <Edit3 size={14} />
                    </button>
                    {profiles.length > 1 && (
                      <button
                        type="button"
                        onClick={() => onDeleteProfile(prof.id)}
                        aria-label={`Delete ${prof.name}`}
                        className="tv-focusable p-1.5 rounded-lg text-slate-400 hover:text-red-300 hover:bg-red-500/10 cursor-pointer"
                      >
                        <Trash2 size={14} />
                      </button>
                    )}
                  </div>
                </div>
              </div>
            );
          })}
        </div>

        {/* Create New Profile */}
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (!newName.trim()) return;
            onCreateProfile(newName.trim(), newColor);
            setNewName('');
          }}
          className="rounded-2xl p-4 bg-white/[0.04] border border-white/10 space-y-3"
        >
          <div className="text-xs font-medium text-slate-300">Add Family Profile</div>
          <div className="flex flex-wrap items-center gap-3">
            <input
              type="text"
              value={newName}
              onChange={(e) => setNewName(e.target.value)}
              placeholder="Profile name (e.g. Kids, Cinema Room, Guest)"
              className="tv-focusable flex-1 min-w-[200px] px-3.5 py-2 rounded-xl bg-white/6 border border-white/15 text-sm text-white placeholder:text-slate-400"
            />
            <div className="flex items-center gap-1.5">
              {AVATAR_COLORS.map((c) => (
                <button
                  key={c}
                  type="button"
                  onClick={() => setNewColor(c)}
                  aria-label={`Select profile color ${c}`}
                  className={`w-6 h-6 rounded-full cursor-pointer transition-transform ${
                    newColor === c ? 'ring-2 ring-white scale-110' : 'opacity-70 hover:opacity-100'
                  }`}
                  style={{ backgroundColor: c }}
                />
              ))}
            </div>
            <button
              type="submit"
              className="tv-focusable inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-500 text-xs font-medium text-white cursor-pointer"
            >
              <UserPlus size={14} />
              <span>Create</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
