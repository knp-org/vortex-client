import { useCallback, useEffect, useState } from 'react';
import { mediaService } from '@/services';
import type { ContinueItem } from '@/types';
import type { MediaItem } from '../components/ContentRow';

/**
 * Where the reader left off, as card text. EPUB progress is stored as a percent
 * with an exact CFI in `location`; PDF/CBZ store a 0-based page index.
 */
const resumeLabel = (item: ContinueItem): string | undefined => {
    if (item.location) return `${item.position}% read`;
    if (item.total_duration > 0) return `Page ${item.position + 1} of ${item.total_duration}`;
    return item.position > 0 ? `Page ${item.position + 1}` : undefined;
};

/** Percent read. PDF/CBZ positions are 0-based page indexes, so count the current page. */
const toProgress = (item: ContinueItem) =>
    item.total_duration > 0
        ? Math.min(100, Math.floor(((item.position + (item.location ? 0 : 1)) / item.total_duration) * 100))
        : undefined;

/**
 * Per-user "Continue Reading" row: one Books library, or every library when
 * `libraryId` is omitted. Re-fetches when `refreshKey` changes.
 */
export function useContinueReading(libraryId: number | string | undefined, enabled: boolean, refreshKey = 0) {
    const [items, setItems] = useState<MediaItem[]>([]);

    useEffect(() => {
        if (!enabled) { setItems([]); return; }
        let cancelled = false;

        mediaService.continueReading(libraryId)
            .then(data => {
                if (cancelled || !data) return;
                setItems(data.map(b => ({
                    id: b.id.toString(),
                    title: b.title || '',
                    posterUrl: b.poster_url || '',
                    progress: toProgress(b),
                    subtitle: resumeLabel(b),
                    kind: b.kind,
                })));
            })
            .catch(error => console.error('Failed to fetch continue reading', error));

        return () => { cancelled = true; };
    }, [libraryId, enabled, refreshKey]);

    const remove = useCallback((id: string) => setItems(prev => prev.filter(i => i.id !== id)), []);

    return { items, remove };
}
