import { useCallback, useEffect, useMemo, useState } from 'react';
import { invoke } from '@tauri-apps/api/core';
import type { SubtitleTrack, AudioTrack } from '@/types';
import type { TrackSelection } from '../types';

/** One entry of mpv's `track-list`. Only the fields we consume are typed. */
interface MpvTrack {
    id: number;
    type: 'video' | 'audio' | 'sub' | string;
    title?: string;
    lang?: string;
    codec?: string;
    external?: boolean;
    default?: boolean;
    'demux-channel-count'?: number;
}

/** mpv reports the track list only once it has demuxed the file. */
const RETRY_MS = 400;
const MAX_ATTEMPTS = 25;

const labelFor = (track: MpvTrack, fallback: string) =>
    track.title || track.lang?.toUpperCase() || fallback;

/**
 * Subtitle and audio track selection for the embedded-mpv backend.
 *
 * The `<video>`/HLS backend gets its tracks from the server, but mpv direct-plays
 * the original file, so the authoritative list is mpv's own `track-list` —
 * that's the only place embedded streams the server never demuxed show up.
 *
 * `activeSubtitleId` / `activeAudioIndex` are passed in rather than tracked
 * here: the backend's existing `mpv_state` poll already reports `sid`/`aid`, so
 * the selection stays correct even when it changes outside the UI (mpv's own
 * `j`/`#` key bindings are still active).
 */
export const useMpvTracks = (
    activeSubtitleId: string | null,
    activeAudioIndex: number | null,
): TrackSelection => {
    const [tracks, setTracks] = useState<MpvTrack[]>([]);

    useEffect(() => {
        let cancelled = false;
        let attempts = 0;

        const load = async () => {
            if (cancelled) return;
            attempts += 1;
            try {
                const list = await invoke<MpvTrack[]>('mpv_tracks');
                if (cancelled) return;
                if (Array.isArray(list) && list.length > 0) {
                    setTracks(list);
                    return; // loaded — stop retrying
                }
            } catch {
                // mpv not up yet, or already gone; retry until the budget runs out
            }
            if (attempts < MAX_ATTEMPTS) window.setTimeout(load, RETRY_MS);
        };

        load();
        return () => { cancelled = true; };
    }, []);

    const subtitles = useMemo<SubtitleTrack[]>(
        () => tracks
            .filter((t) => t.type === 'sub')
            .map((t) => ({
                id: String(t.id),
                label: labelFor(t, `Subtitle ${t.id}`),
                language: t.lang ?? '',
                source: t.external ? 'external' : 'embedded',
                // mpv already has the stream loaded; nothing to fetch.
                url: '',
            })),
        [tracks],
    );

    const audioTracks = useMemo<AudioTrack[]>(
        () => tracks
            .filter((t) => t.type === 'audio')
            .map((t) => ({
                index: t.id,
                label: labelFor(t, `Audio ${t.id}`),
                language: t.lang ?? null,
                codec: t.codec ?? '',
                channels: t['demux-channel-count'] ?? null,
                is_default: !!t.default,
            })),
        [tracks],
    );

    const onSelectSubtitle = useCallback((id: string | null) => {
        // mpv spells "off" as the string "no", not a null sid.
        invoke('mpv_command', { args: ['set_property', 'sid', id === null ? 'no' : Number(id)] })
            .catch((e) => console.error('failed to select subtitle track', e));
    }, []);

    const onSelectAudio = useCallback((index: number) => {
        invoke('mpv_command', { args: ['set_property', 'aid', index] })
            .catch((e) => console.error('failed to select audio track', e));
    }, []);

    return useMemo(
        () => ({ subtitles, activeSubtitleId, onSelectSubtitle, audioTracks, activeAudioIndex, onSelectAudio }),
        [subtitles, activeSubtitleId, onSelectSubtitle, audioTracks, activeAudioIndex, onSelectAudio],
    );
};
