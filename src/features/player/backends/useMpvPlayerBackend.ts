import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { invoke } from '@tauri-apps/api/core';
import { getCurrentWindow } from '@tauri-apps/api/window';
import { WebviewWindow } from '@tauri-apps/api/webviewWindow';
import { emit } from '@tauri-apps/api/event';
import { api } from '@/services';
import { useMediaTitle } from '../hooks/useMediaTitle';
import { useAutoHideControls } from '../hooks/useAutoHideControls';
import { usePlayerKeyboard } from '../hooks/usePlayerKeyboard';
import { useMpvTracks } from '../hooks/useMpvTracks';

interface MpvSnapshot {
    time: number;
    duration: number;
    eof_reached: boolean;
    paused: boolean;
    volume: number;
    aid: number | boolean | null;
    sid: number | boolean | null;
}

export const useMpvPlayerBackend = (mediaId?: string) => {
    const title = useMediaTitle(mediaId);

    const [paused, setPaused] = useState(false);
    const [time, setTime] = useState(0);
    const [duration, setDuration] = useState(0);
    const [volume, setVolume] = useState(1);
    const [muted, setMuted] = useState(false);
    const [isFullscreen, setIsFullscreen] = useState(false);
    // mpv reports the selected streams as `sid`/`aid`: a track id, or `false`
    // when subtitles are off. Sourced from the poll so the menus stay correct
    // even when the selection changes outside the UI.
    const [activeSubtitleId, setActiveSubtitleId] = useState<string | null>(null);
    const [activeAudioIndex, setActiveAudioIndex] = useState<number | null>(null);

    const tracks = useMpvTracks(activeSubtitleId, activeAudioIndex);

    const lastTimeRef = useRef(0);
    const lastDurationRef = useRef(0);
    const exitedRef = useRef(false);
    const seekingRef = useRef(false);

    const { showControls, resetControlsTimeout } = useAutoHideControls(!paused, {
        hideDelayMs: 3500,
        hideWhilePaused: true,
    });

    const saveProgress = useCallback(() => {
        const pos = Math.floor(lastTimeRef.current);
        const total = Math.floor(lastDurationRef.current);
        if (mediaId && pos > 5 && total > 0) {
            api.post(`/media/${mediaId}/progress`, { position: pos, total_duration: total }).catch(() => {});
        }
    }, [mediaId]);

    /**
     * Tears down the overlay and tells the main window playback is over.
     *
     * `finished` means mpv reached the end of the file rather than the user
     * quitting, which is what lets the main window auto-play the next episode.
     */
    const handleExit = useCallback(async (finished = false) => {
        if (exitedRef.current) return;
        exitedRef.current = true;
        saveProgress();
        try { await invoke('mpv_stop'); } catch { /* already gone */ }
        try { await emit('mpv-closed', { finished }); } catch { /* no listener */ }
        try { await getCurrentWindow().close(); } catch { /* ignore */ }
    }, [saveProgress]);

    useEffect(() => {
        let running = false;
        let failures = 0;

        const stopPolling = () => {
            window.clearInterval(poll);
        };

        const tick = async () => {
            if (running || exitedRef.current) return;
            running = true;
            try {
                const s = await invoke<MpvSnapshot>('mpv_state');
                failures = 0;
                lastTimeRef.current = s.time;
                lastDurationRef.current = s.duration;
                if (!seekingRef.current) setTime(s.time);
                setDuration(s.duration);
                setPaused(s.paused);
                setVolume(Math.min(1, Math.max(0, s.volume / 100)));
                setMuted(s.volume <= 0);
                setActiveSubtitleId(typeof s.sid === 'number' ? String(s.sid) : null);
                setActiveAudioIndex(typeof s.aid === 'number' ? s.aid : null);
                if (s.time > 5 && s.duration > 0 && Math.floor(s.time) % 10 === 0) saveProgress();
                if (s.eof_reached) {
                    stopPolling();
                    await handleExit(true);
                }
            } catch {
                // A single IPC timeout does not mean mpv exited. Requiring
                // consecutive failures prevents a busy poll from terminating
                // healthy playback; EOF itself is reported explicitly above.
                failures += 1;
                if (failures >= 3) {
                    stopPolling();
                    await handleExit(false);
                }
            } finally {
                running = false;
            }
        };

        const poll = window.setInterval(() => { void tick(); }, 500);
        void tick();
        return stopPolling;
    }, [handleExit, saveProgress]);

    const cmd = (...args: (string | number | boolean)[]) =>
        invoke('mpv_command', { args }).catch((e) => console.error('mpv_command failed', args, e));

    const onPlayPause = useCallback(() => {
        setPaused((p) => {
            const next = !p;
            cmd('set_property', 'pause', next);
            return next;
        });
    }, []);

    const onSeekCommit = useCallback((t: number) => {
        seekingRef.current = false;
        setTime(t);
        lastTimeRef.current = t;
        cmd('seek', t, 'absolute');
    }, []);

    const onSeekPreview = useCallback((t: number) => {
        seekingRef.current = true;
        setTime(t);
    }, []);

    const onSkip = useCallback((delta: number) => {
        const next = Math.max(0, Math.min(duration || 0, lastTimeRef.current + delta));
        onSeekCommit(next);
    }, [duration, onSeekCommit]);

    const onVolumeChange = useCallback((v: number) => {
        setVolume(v);
        setMuted(v <= 0);
        cmd('set_property', 'volume', Math.round(v * 100));
    }, []);

    const onToggleMute = useCallback(() => {
        setMuted((m) => {
            const next = !m;
            cmd('set_property', 'mute', next);
            return next;
        });
    }, []);

    const onToggleFullscreen = useCallback(async () => {
        setIsFullscreen((prev) => {
            const next = !prev;
            void (async () => {
                try {
                    const main = await WebviewWindow.getByLabel('main');
                    if (main) await main.setFullscreen(next);
                    await getCurrentWindow().setFullscreen(next);
                } catch (e) {
                    console.error('fullscreen toggle failed', e);
                }
            })();
            return next;
        });
    }, []);

    // Wrapped, not passed straight through: as a click handler `handleExit`
    // would take the MouseEvent as its `finished` argument.
    const onBack = useCallback(() => { void handleExit(false); }, [handleExit]);
    const onInteraction = resetControlsTimeout;
    const onSeek = onSeekCommit;

    const keyboardActions = useMemo(
        () => ({
            onPlayPause,
            onSkip,
            onVolumeChange,
            onToggleMute,
            onToggleFullscreen,
            onBack,
            onInteraction,
        }),
        [onPlayPause, onSkip, onVolumeChange, onToggleMute, onToggleFullscreen, onBack, onInteraction],
    );

    usePlayerKeyboard({
        playing: !paused,
        muted,
        isFullscreen,
        duration,
        volume,
        actions: keyboardActions,
        exitOnEscape: true,
    });

    return {
        playing: !paused,
        currentTime: time,
        duration,
        volume,
        muted,
        isFullscreen,
        title,
        showControls,
        tracks,
        onPlayPause,
        onSeek,
        onSeekPreview,
        onSeekCommit,
        onSkip,
        onVolumeChange,
        onToggleMute,
        onToggleFullscreen,
        onBack,
        onInteraction,
    };
};
