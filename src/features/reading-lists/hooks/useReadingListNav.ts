import { useEffect, useState } from 'react';
import { readingListService } from '@/services';
import type { ReadingListDetail, ReadingListEntry } from '@/types';

/** Reader URL for an entry, keeping the reading-list context for "Next". */
export const readerPath = (itemId: number, listId?: number) =>
    listId ? `/reader/${itemId}?list=${listId}` : `/reader/${itemId}`;

/**
 * The neighbours of `itemId` inside reading list `listId`, for the reader's
 * previous/next controls. Inert (all `undefined`) when `listId` is absent.
 */
export function useReadingListNav(listId: number | undefined, itemId: number | undefined) {
    const [list, setList] = useState<ReadingListDetail | null>(null);

    useEffect(() => {
        if (!listId) { setList(null); return; }
        let cancelled = false;
        readingListService.get(listId)
            .then(l => { if (!cancelled) setList(l); })
            .catch(err => console.error('Failed to load reading list', err));
        return () => { cancelled = true; };
    }, [listId]);

    const index = list && itemId !== undefined ? list.items.findIndex(i => i.item_id === itemId) : -1;
    const prev: ReadingListEntry | undefined = index > 0 ? list!.items[index - 1] : undefined;
    const next: ReadingListEntry | undefined = index >= 0 ? list!.items[index + 1] : undefined;

    return {
        listName: index >= 0 ? list!.name : undefined,
        position: index >= 0 ? { index, count: list!.items.length } : undefined,
        prev,
        next,
    };
}
