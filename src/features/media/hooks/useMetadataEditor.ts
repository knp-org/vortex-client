import { useEffect, useMemo, useState } from 'react';
import { mediaService } from '@/services';
import type { MetadataPatch } from '@/types';

/** Which catalog entity is being edited — decides the field set and the endpoint. */
export type EditableKind = 'movie' | 'music_video' | 'series' | 'book' | 'episode' | 'book_series' | 'season';

/** A single form row. `key` is the wire name in [MetadataPatch]. */
export interface EditableField {
    key: Extract<keyof MetadataPatch, string>;
    label: string;
    /**
     * `list` edits an array field (comma-separated in the input); `image` is an
     * artwork URL with a preview and an upload button.
     */
    type: 'text' | 'textarea' | 'number' | 'list' | 'image';
    placeholder?: string;
    /** Full-width row in the two-column grid. */
    wide?: boolean;
    /** Preview frame for `image` fields. */
    aspect?: 'portrait' | 'landscape' | 'square';
}

const POSTER: EditableField = { key: 'poster_url', label: 'Poster', type: 'image', wide: true, aspect: 'portrait' };
const BACKDROP: EditableField = { key: 'backdrop_url', label: 'Backdrop', type: 'image', wide: true, aspect: 'landscape' };
const SHARED_ARTWORK: EditableField[] = [POSTER, BACKDROP];

/**
 * The editable metadata per entity type. Only fields the server actually stores for
 * that type appear, so a save can never silently drop what the user typed.
 */
const FIELDS: Record<EditableKind, EditableField[]> = {
    movie: [
        { key: 'title', label: 'Title', type: 'text' },
        { key: 'original_title', label: 'Original title', type: 'text' },
        { key: 'year', label: 'Year', type: 'number' },
        { key: 'tagline', label: 'Tagline', type: 'text', wide: true },
        { key: 'plot', label: 'Plot', type: 'textarea', wide: true },
        { key: 'runtime', label: 'Runtime (min)', type: 'number' },
        { key: 'rating', label: 'Rating', type: 'number', placeholder: '0 – 10' },
        { key: 'age_rating', label: 'Age rating', type: 'text', placeholder: 'PG-13' },
        { key: 'studio', label: 'Studio', type: 'text' },
        { key: 'creator', label: 'Director(s)', type: 'text', placeholder: 'Comma-separated' },
        { key: 'origin_country', label: 'Country', type: 'text' },
        { key: 'collection_name', label: 'Collection', type: 'text' },
        { key: 'genres', label: 'Genres', type: 'list', placeholder: 'Comma-separated' },
        { key: 'tags', label: 'Tags', type: 'list', placeholder: 'Comma-separated' },
        { key: 'trailer_url', label: 'Trailer URL', type: 'text', wide: true },
        ...SHARED_ARTWORK,
    ],
    // The server stores only these for a music video; anything else would be dropped.
    music_video: [
        { key: 'title', label: 'Title', type: 'text' },
        { key: 'year', label: 'Year', type: 'number' },
        { key: 'plot', label: 'Description', type: 'textarea', wide: true },
        { key: 'runtime', label: 'Runtime (min)', type: 'number' },
        POSTER,
    ],
    series: [
        { key: 'title', label: 'Name', type: 'text' },
        { key: 'year', label: 'Year', type: 'number' },
        { key: 'plot', label: 'Plot', type: 'textarea', wide: true },
        { key: 'rating', label: 'Rating', type: 'number', placeholder: '0 – 10' },
        { key: 'age_rating', label: 'Age rating', type: 'text', placeholder: 'TV-14' },
        { key: 'studio', label: 'Network / Studio', type: 'text' },
        { key: 'creator', label: 'Creator(s)', type: 'text', placeholder: 'Comma-separated' },
        { key: 'origin_country', label: 'Country', type: 'text' },
        { key: 'collection_name', label: 'Collection', type: 'text' },
        { key: 'genres', label: 'Genres', type: 'list', placeholder: 'Comma-separated' },
        { key: 'tags', label: 'Tags', type: 'list', placeholder: 'Comma-separated' },
        { key: 'trailer_url', label: 'Trailer URL', type: 'text', wide: true },
        ...SHARED_ARTWORK,
    ],
    book: [
        { key: 'title', label: 'Title', type: 'text' },
        { key: 'author', label: 'Author(s)', type: 'text', placeholder: 'Comma-separated' },
        { key: 'year', label: 'Year', type: 'number' },
        { key: 'page_count', label: 'Pages', type: 'number' },
        { key: 'plot', label: 'Description', type: 'textarea', wide: true },
        { key: 'publisher', label: 'Publisher', type: 'text' },
        { key: 'published_date', label: 'Published', type: 'text', placeholder: 'YYYY-MM-DD' },
        { key: 'isbn', label: 'ISBN', type: 'text' },
        { key: 'language', label: 'Language', type: 'text', placeholder: 'en' },
        { key: 'genres', label: 'Genres', type: 'list', placeholder: 'Comma-separated' },
        { key: 'tags', label: 'Tags', type: 'list', placeholder: 'Comma-separated' },
        { ...POSTER, label: 'Cover' },
    ],
    episode: [
        { key: 'title', label: 'Title', type: 'text' },
        { key: 'episode_number', label: 'Episode #', type: 'number' },
        { key: 'plot', label: 'Plot', type: 'textarea', wide: true },
        { key: 'runtime', label: 'Runtime (min)', type: 'number' },
        { key: 'air_date', label: 'Air date', type: 'text', placeholder: 'YYYY-MM-DD' },
        { key: 'still_url', label: 'Thumbnail', type: 'image', wide: true, aspect: 'landscape' },
    ],
    book_series: [
        { key: 'title', label: 'Name', type: 'text' },
        { key: 'author', label: 'Author(s)', type: 'text', placeholder: 'Comma-separated' },
        { key: 'year', label: 'Year', type: 'number' },
        { key: 'rating', label: 'Rating', type: 'number', placeholder: '0 – 10' },
        { key: 'plot', label: 'Description', type: 'textarea', wide: true },
        ...SHARED_ARTWORK,
    ],
    season: [
        { key: 'title', label: 'Name', type: 'text', wide: true },
        { key: 'plot', label: 'Overview', type: 'textarea', wide: true },
        POSTER,
    ],
};

/** Kinds with a `metadata_locked` flag on the server (the others are never auto-refreshed). */
const LOCKABLE: ReadonlySet<EditableKind> = new Set(['movie', 'series', 'book', 'episode']);

/** The detail object being edited, in whichever shape its endpoint returned. */
type Source = Record<string, unknown> | null | undefined;

/** Read a field off the detail, mapping the shapes that don't line up 1:1. */
function initialValue(field: EditableField, source: Source): string {
    if (!source) return '';
    // A series/book-series/season carries its title as `name`; everything else as `title`.
    const raw = field.key === 'title' && source.title === undefined ? source.name : source[field.key];
    if (raw == null) return '';
    if (Array.isArray(raw)) return raw.join(', ');
    return String(raw);
}

/**
 * Form state for the manual metadata editor.
 *
 * The form holds strings; [save] converts them back and sends only what changed,
 * so untouched fields keep whatever the provider filled in. Clearing an input sends
 * `null`, which clears the stored value.
 */
export function useMetadataEditor(kind: EditableKind, source: Source, isOpen: boolean) {
    const fields = useMemo(() => FIELDS[kind], [kind]);

    const [values, setValues] = useState<Record<string, string>>({});
    const [initial, setInitial] = useState<Record<string, string>>({});
    const [locked, setLocked] = useState(true);
    const [isSaving, setIsSaving] = useState(false);
    const [uploadingKey, setUploadingKey] = useState<string | null>(null);
    const [error, setError] = useState<string | null>(null);
    const lockable = LOCKABLE.has(kind);

    // Re-seed each time the dialog opens so a cancelled edit doesn't linger.
    useEffect(() => {
        if (!isOpen) return;
        const seeded: Record<string, string> = {};
        for (const field of fields) seeded[field.key] = initialValue(field, source);
        setValues(seeded);
        setInitial(seeded);
        setLocked(source?.metadata_locked !== false);
        setError(null);
    }, [isOpen, fields, source]);

    const setField = (key: string, value: string) =>
        setValues(prev => ({ ...prev, [key]: value }));

    const isDirty = fields.some(f => values[f.key] !== initial[f.key])
        || (lockable && locked !== (source?.metadata_locked !== false));

    /** Upload a picked image and drop its server URL into the field. */
    const uploadImage = async (key: string, file: File) => {
        setUploadingKey(key);
        setError(null);
        try {
            const { url } = await mediaService.uploadArtwork(file);
            setField(key, url);
        } catch (e) {
            setError(e instanceof Error && e.message ? e.message : 'Failed to upload image');
        } finally {
            setUploadingKey(null);
        }
    };

    /** Build the sparse patch: changed fields only, blanks as explicit clears. */
    const buildPatch = (): MetadataPatch => {
        // Written as a loose record because each key has its own value type; the
        // shape is guaranteed by `EditableField.type` matching MetadataPatch.
        const patch: Record<string, unknown> = lockable ? { metadata_locked: locked } : {};
        for (const field of fields) {
            const next = (values[field.key] ?? '').trim();
            if (next === (initial[field.key] ?? '').trim()) continue;

            if (field.type === 'list') {
                patch[field.key] = next ? next.split(',').map(s => s.trim()).filter(Boolean) : [];
            } else if (field.type === 'number') {
                const parsed = Number(next);
                patch[field.key] = next === '' || Number.isNaN(parsed) ? null : parsed;
            } else {
                patch[field.key] = next === '' ? null : next;
            }
        }
        return patch as MetadataPatch;
    };

    /** Persist the edit; resolves once the server has the new values. */
    const save = async (id: number | string) => {
        setIsSaving(true);
        setError(null);
        try {
            const patch = buildPatch();
            if (!lockable && Object.keys(patch).length === 0) return true;
            if (kind === 'series') await mediaService.updateSeries(id, patch);
            else if (kind === 'season') await mediaService.updateSeason(id, patch);
            else if (kind === 'book_series') await mediaService.updateBookSeries(id, patch);
            else await mediaService.updateMedia(id, patch);
            return true;
        } catch (e) {
            setError(e instanceof Error ? e.message : 'Failed to save metadata');
            return false;
        } finally {
            setIsSaving(false);
        }
    };

    return {
        fields, values, setField, locked, setLocked, lockable, isDirty, isSaving, error, save,
        uploadImage, uploadingKey,
    };
}
