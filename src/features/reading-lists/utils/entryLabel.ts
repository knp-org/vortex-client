import type { ReadingListEntry } from '@/types';

/** "Book One · Chapter 20" style label for a reading-list entry. */
export function entryLabel(entry: ReadingListEntry): { primary: string; secondary?: string } {
    const chapter = entry.chapter_number !== undefined && entry.chapter_number !== null
        ? `Chapter ${Number.isInteger(entry.chapter_number) ? entry.chapter_number : entry.chapter_number.toFixed(1)}`
        : undefined;
    if (entry.series_name) {
        return { primary: entry.series_name, secondary: [chapter, entry.title].filter(Boolean).join(' · ') || undefined };
    }
    return { primary: entry.title || chapter || 'Untitled', secondary: entry.title ? chapter : undefined };
}

/** Percent read, or `undefined` when unstarted/finished. */
export function entryProgress(entry: ReadingListEntry): number | undefined {
    if (entry.completed || !entry.total || entry.position === undefined || entry.position === null) return undefined;
    return Math.min(100, Math.floor(((entry.position + 1) / entry.total) * 100));
}
