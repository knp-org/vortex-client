import { useCallback, useEffect, useState } from 'react';
import { readingListService } from '@/services';
import type { ReadingList } from '@/types';

/** The caller's reading lists, plus create. */
export function useReadingLists() {
    const [lists, setLists] = useState<ReadingList[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    const reload = useCallback(async () => {
        try {
            setLists(await readingListService.list());
            setError(null);
        } catch (e) {
            setError(e instanceof Error ? e.message : 'Failed to load reading lists');
        } finally {
            setIsLoading(false);
        }
    }, []);

    useEffect(() => { reload(); }, [reload]);

    const create = useCallback(async (name: string) => {
        const list = await readingListService.create(name);
        await reload();
        return list;
    }, [reload]);

    return { lists, isLoading, error, reload, create };
}
