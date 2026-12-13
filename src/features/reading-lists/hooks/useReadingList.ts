import { useCallback, useEffect, useMemo, useState } from 'react';
import { readingListService } from '@/services';
import type { ReadingListDetail } from '@/types';

/** One reading list with its entries, and the edits a list owner can make. */
export function useReadingList(id: number) {
    const [list, setList] = useState<ReadingListDetail | null>(null);
    const [error, setError] = useState<string | null>(null);

    const reload = useCallback(async () => {
        try {
            setList(await readingListService.get(id));
            setError(null);
        } catch (e) {
            setError(e instanceof Error ? e.message : 'Failed to load reading list');
        }
    }, [id]);

    useEffect(() => { reload(); }, [reload]);

    const removeItem = useCallback(async (itemId: number) => {
        await readingListService.removeItem(id, itemId);
        await reload();
    }, [id, reload]);

    /** Move the entry at `index` one step up (-1) or down (+1). */
    const move = useCallback(async (index: number, delta: -1 | 1) => {
        if (!list) return;
        const target = index + delta;
        if (target < 0 || target >= list.items.length) return;
        const items = [...list.items];
        [items[index], items[target]] = [items[target], items[index]];
        setList({ ...list, items });
        try {
            await readingListService.reorder(id, items.map(i => i.item_id));
        } finally {
            await reload();
        }
    }, [id, list, reload]);

    const rename = useCallback(async (name: string) => {
        await readingListService.rename(id, name);
        await reload();
    }, [id, reload]);

    const deleteList = useCallback(() => readingListService.remove(id), [id]);

    /** Where "Continue" lands: the first unfinished entry, else the first entry. */
    const resumeEntry = useMemo(
        () => list?.items.find(i => !i.completed) ?? list?.items[0],
        [list],
    );

    return { list, error, reload, removeItem, move, rename, deleteList, resumeEntry };
}
