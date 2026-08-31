import { useEffect, useState } from 'react';
import { mediaService } from '@/services';
import type { ContinueItem } from '@/types';
import type { MediaItem } from '../components/ContentRow';

/** Percent watched (0-100), or undefined when the server has no duration yet. */
const toProgress = (item: ContinueItem) =>
    item.total_duration > 0
        ? Math.min(100, Math.floor((item.position / item.total_duration) * 100))
        : undefined;

/**
 * Episode entries come back with the episode's own artwork (a 16/9 still), which
 * looks wrong in a 2/3 poster card. Resolve each episode to its show and use the
 * series poster instead, fetching every distinct series only once.
 */
const withSeriesPosters = async (items: ContinueItem[]): Promise<Record<number, string>> => {
    const episodes = items.filter(i => i.kind === 'episode');
    if (episodes.length === 0) return {};

    // episode id -> series id
    const seriesIds = await Promise.all(
        episodes.map(async e => {
            try {
                const detail = await mediaService.episode(e.id);
                return [e.id, detail.series_id] as const;
            } catch {
                return [e.id, undefined] as const;
            }
        }),
    );

    const posterBySeries = new Map<number, string | undefined>();
    await Promise.all(
        [...new Set(seriesIds.map(([, sid]) => sid).filter((sid): sid is number => sid != null))]
            .map(async sid => {
                try {
                    posterBySeries.set(sid, (await mediaService.series(sid)).poster_url);
                } catch {
                    posterBySeries.set(sid, undefined);
                }
            }),
    );

    const byEpisode: Record<number, string> = {};
    for (const [episodeId, sid] of seriesIds) {
        const poster = sid != null ? posterBySeries.get(sid) : undefined;
        if (poster) byEpisode[episodeId] = poster;
    }
    return byEpisode;
};

/** Per-user "Continue Watching" row, with show posters on episode entries. */
export function useContinueWatching() {
    const [items, setItems] = useState<MediaItem[]>([]);

    useEffect(() => {
        let cancelled = false;

        const toMediaItems = (data: ContinueItem[], posters: Record<number, string>): MediaItem[] =>
            data.map(m => ({
                id: m.id.toString(),
                title: m.title || '',
                posterUrl: posters[m.id] || m.poster_url || '',
                progress: toProgress(m),
                kind: m.kind,
            }));

        const fetchData = async () => {
            try {
                const data = await mediaService.continueWatching();
                if (cancelled || !data || data.length === 0) return;

                // Render immediately with whatever the server gave us, then swap in
                // the show posters once the extra lookups land.
                setItems(toMediaItems(data, {}));
                const posters = await withSeriesPosters(data);
                if (!cancelled && Object.keys(posters).length > 0) {
                    setItems(toMediaItems(data, posters));
                }
            } catch (error) {
                console.error('Failed to fetch continue watching', error);
            }
        };
        fetchData();

        return () => { cancelled = true; };
    }, []);

    return items;
}
