import { useCallback, useEffect, useState } from 'react';
import { mediaService } from '@/services';
import type { ContinueItem } from '@/types';
import type { MediaItem } from '../components/ContentRow';

/** Percent watched (0-100), or undefined when the server has no duration yet. */
const toProgress = (item: ContinueItem) =>
    item.total_duration > 0
        ? Math.min(100, Math.floor((item.position / item.total_duration) * 100))
        : undefined;

/**
 * Per-user "Continue Watching" row (movies & episodes). The server already gives
 * episodes their show's poster. `remove` drops an entry locally once the caller
 * has cleared/finished it on the server.
 */
export function useContinueWatching() {
    const [items, setItems] = useState<MediaItem[]>([]);

    useEffect(() => {
        let cancelled = false;
        mediaService.continueWatching()
            .then(data => {
                if (cancelled || !data) return;
                setItems(data.map(m => ({
                    id: m.id.toString(),
                    title: m.title || '',
                    posterUrl: m.poster_url || '',
                    progress: toProgress(m),
                    kind: m.kind,
                })));
            })
            .catch(error => console.error('Failed to fetch continue watching', error));
        return () => { cancelled = true; };
    }, []);

    const remove = useCallback((id: string) => setItems(prev => prev.filter(i => i.id !== id)), []);

    return { items, remove };
}
