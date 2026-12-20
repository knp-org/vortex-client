import { useMemo, useState } from 'react';
import type { GlassSelectOption } from '@knp-org/liquid-glass-ui';
import type { Photo } from '@/types';

export type PhotoSort =
    | 'name_asc' | 'name_desc'
    | 'modified_desc' | 'modified_asc'
    | 'taken_desc' | 'taken_asc'
    | 'added_desc' | 'added_asc';

export const PHOTO_SORT_OPTIONS: GlassSelectOption[] = [
    { value: 'name_asc', label: 'Name (A–Z)' },
    { value: 'name_desc', label: 'Name (Z–A)' },
    { value: 'modified_desc', label: 'Last modified (newest)' },
    { value: 'modified_asc', label: 'Last modified (oldest)' },
    { value: 'taken_desc', label: 'Date taken (newest)' },
    { value: 'taken_asc', label: 'Date taken (oldest)' },
    { value: 'added_desc', label: 'Date added (newest)' },
    { value: 'added_asc', label: 'Date added (oldest)' },
];

const STORAGE_KEY = 'vortex.photoSort';
const DEFAULT_SORT: PhotoSort = 'taken_asc';

const isPhotoSort = (v: string | null): v is PhotoSort =>
    PHOTO_SORT_OPTIONS.some((o) => o.value === v);

const byName = (a: Photo, b: Photo) =>
    (a.title ?? '').localeCompare(b.title ?? '', undefined, { numeric: true, sensitivity: 'base' });

/** Compare two optional date strings; photos without a date always sort last. */
const byDate = (key: 'modified_at' | 'taken_at' | 'added_at', desc: boolean) =>
    (a: Photo, b: Photo) => {
        const x = a[key], y = b[key];
        if (!x && !y) return byName(a, b);
        if (!x) return 1;
        if (!y) return -1;
        // All three are fixed-width "YYYY?MM?DD HH:MM:SS" strings, so text order is time order.
        const cmp = x < y ? -1 : x > y ? 1 : 0;
        return (desc ? -cmp : cmp) || byName(a, b);
    };

const COMPARATORS: Record<PhotoSort, (a: Photo, b: Photo) => number> = {
    name_asc: byName,
    name_desc: (a, b) => byName(b, a),
    modified_desc: byDate('modified_at', true),
    modified_asc: byDate('modified_at', false),
    taken_desc: byDate('taken_at', true),
    taken_asc: byDate('taken_at', false),
    added_desc: byDate('added_at', true),
    added_asc: byDate('added_at', false),
};

/** Sort order for an album's photos, remembered across albums and sessions. */
export function usePhotoSort(images: Photo[] | undefined) {
    const [sort, setSortState] = useState<PhotoSort>(() => {
        const saved = localStorage.getItem(STORAGE_KEY);
        return isPhotoSort(saved) ? saved : DEFAULT_SORT;
    });

    const setSort = (value: string) => {
        if (!isPhotoSort(value)) return;
        setSortState(value);
        localStorage.setItem(STORAGE_KEY, value);
    };

    const sorted = useMemo(
        () => [...(images ?? [])].sort(COMPARATORS[sort]),
        [images, sort],
    );

    return { sort, setSort, sorted };
}
