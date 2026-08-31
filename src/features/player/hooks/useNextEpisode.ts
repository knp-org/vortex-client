import { useCallback, useEffect, useRef, useState } from 'react';
import { Episode } from '@/types';
import { mediaService } from '@/services';

export interface NextEpisode {
    id: number;
    title: string;
}

const toNext = (episode: Episode): NextEpisode => ({
    id: episode.id,
    title: episode.title || `Episode ${episode.episode_number}`,
});

/**
 * Prefer the server's atomic lookup. The fallback keeps the client compatible
 * with an older Vortex server during a rolling client/server upgrade.
 */
async function findNextEpisode(currentId: string): Promise<NextEpisode | null> {
    try {
        const next = await mediaService.nextEpisode(currentId);
        return next ? toNext(next) : null;
    } catch {
        const ep = await mediaService.episode(currentId);
        if (ep.series_id == null || ep.season_number == null || ep.episode_number == null) {
            return null;
        }

        const byNumber = (a: Episode, b: Episode) =>
            (a.episode_number ?? 0) - (b.episode_number ?? 0) || a.id - b.id;
        const eps = await mediaService.seasonEpisodes(ep.series_id, ep.season_number);
        const nextInSeason = [...eps].sort(byNumber).find(e =>
            (e.episode_number ?? 0) > ep.episode_number! ||
            (e.episode_number === ep.episode_number && e.id > ep.id)
        );
        if (nextInSeason) return toNext(nextInSeason);

        const detail = await mediaService.series(ep.series_id);
        const nextSeason = detail.seasons
            .filter(s => s.season_number > ep.season_number! && s.episode_count > 0)
            .sort((a, b) => a.season_number - b.season_number)[0];
        if (!nextSeason) return null;

        const nextEps = await mediaService.seasonEpisodes(ep.series_id, nextSeason.season_number);
        const first = [...nextEps]
            .filter(e => e.episode_number != null)
            .sort(byNumber)[0];
        return first ? toNext(first) : null;
    }
}

/**
 * Resolves the next episode for a TV-show episode being played, so the player
 * can offer a "Next Episode" button near the end. Returns `null` for movies,
 * books, or the last episode of a series.
 *
 * Looks in the current season first, then the first episode of the next
 * non-empty season. Uses the episode's `series_id` (carried on the detail).
 */
export function useNextEpisode(currentId: string | undefined) {
    const [nextEpisode, setNextEpisode] = useState<NextEpisode | null>(null);
    const requestRef = useRef<{
        id: string;
        promise: Promise<NextEpisode | null>;
    } | null>(null);

    const startLookup = useCallback((id: string) => {
        if (requestRef.current?.id === id) return requestRef.current.promise;

        const promise = findNextEpisode(id);
        requestRef.current = { id, promise };
        void promise.catch(() => {
            // Permit an end-of-file retry after a transient API failure.
            if (requestRef.current?.promise === promise) requestRef.current = null;
        });
        return promise;
    }, []);

    useEffect(() => {
        let cancelled = false;
        setNextEpisode(null);
        if (!currentId) return;

        const resolve = async () => {
            try {
                const next = await startLookup(currentId);
                if (!cancelled) setNextEpisode(next);
            } catch (e) {
                console.error('Failed to resolve next episode', e);
            }
        };

        resolve();
        return () => { cancelled = true; };
    }, [currentId, startLookup]);

    // End-of-file can arrive before the eager request finishes (notably when
    // resuming close to the end). Re-resolve there instead of treating the
    // temporary null state as "last episode".
    const resolveNextEpisode = useCallback(async () => {
        if (nextEpisode) return nextEpisode;
        if (!currentId) return null;
        try {
            return await startLookup(currentId);
        } catch {
            // The eager lookup failed. Retry once at the moment it is needed.
            try {
                return await startLookup(currentId);
            } catch (error) {
                console.error('Failed to resolve next episode at end of playback', error);
                return null;
            }
        }
    }, [currentId, nextEpisode, startLookup]);

    return { nextEpisode, resolveNextEpisode };
}
