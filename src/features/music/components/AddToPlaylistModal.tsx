import React, { useEffect, useState } from 'react';
import {
    GlassButton,
    GlassInput,
    GlassModal,
    GlassText,
    IconListMusic,
    IconPlus
} from '@knp-org/liquid-glass-ui';
import { playlistService } from '@/services';
import type { Playlist } from '@/types';

/** Adds one or more track item-ids to a chosen (or newly created) playlist. */
export const AddToPlaylistModal: React.FC<{ itemIds: number[]; onClose: () => void }> = ({ itemIds, onClose }) => {
    const [playlists, setPlaylists] = useState<Playlist[]>([]);
    const [newName, setNewName] = useState('');
    const [busy, setBusy] = useState(false);
    const [msg, setMsg] = useState('');

    const load = async () => {
        try { setPlaylists(await playlistService.list()); } catch { /* ignore */ }
    };
    useEffect(() => { load(); }, []);

    const addAll = async (playlistId: number) => {
        setBusy(true);
        try {
            for (const id of itemIds) await playlistService.addTrack(playlistId, id);
            onClose();
        } catch (e: any) {
            setMsg(e?.message || 'Failed to add to playlist.');
        } finally {
            setBusy(false);
        }
    };

    const createAndAdd = async (e: React.FormEvent) => {
        e.preventDefault();
        if (!newName.trim()) return;
        setBusy(true);
        try {
            const pl = await playlistService.create(newName.trim());
            await addAll(pl.id);
        } catch (e: any) {
            setMsg(e?.message || 'Failed to create playlist.');
            setBusy(false);
        }
    };

    return (
        <GlassModal
            isOpen
            onClose={onClose}
            className="max-w-md"
            title={<span className="flex items-center gap-2"><IconListMusic size={18} /> Add to Playlist</span>}
            footer={null}
        >
            <div className="space-y-4">
                <div className="max-h-56 overflow-y-auto flex flex-col gap-1">
                    {playlists.map(pl => (
                        <GlassButton
                            key={pl.id}
                            variant="ghost"
                            disabled={busy}
                            onClick={() => addAll(pl.id)}
                            className="w-full text-left py-3 px-2 rounded-lg flex items-center justify-between disabled:opacity-50"
                        >
                            <GlassText as="span">{pl.name}</GlassText>
                            <GlassText as="span" variant="muted" className="text-xs">{pl.track_count} tracks</GlassText>
                        </GlassButton>
                    ))}
                    {playlists.length === 0 && (
                        <GlassText variant="muted">No playlists yet — create one below.</GlassText>
                    )}
                </div>

                <form onSubmit={createAndAdd} className="flex items-end gap-2 pt-2">
                    <GlassInput
                        label="New playlist"
                        containerClassName="flex-1"
                        value={newName}
                        onChange={(e) => setNewName(e.target.value)}
                        placeholder="Playlist name"
                    />
                    <GlassButton type="submit" variant="primary" disabled={!newName.trim() || busy}>
                        <IconPlus size={16} /> Create
                    </GlassButton>
                </form>

                {msg && <GlassText className="text-error text-sm">{msg}</GlassText>}
            </div>
        </GlassModal>
    );
};
