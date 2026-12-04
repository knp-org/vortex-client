import React from 'react';
import { useNavigate } from 'react-router-dom';
import { IconCheck, IconClose } from '@knp-org/liquid-glass-ui';
import { mediaService } from '@/services';
import { ContentRow } from './ContentRow';
import { useContinueReading } from '../hooks/useContinueReading';

interface ContinueReadingRowProps {
    /** Scope to one Books library; omit for every library (home screen). */
    libraryId?: number | string;
    enabled?: boolean;
    /** Bump to re-fetch (e.g. after a book's read state changed elsewhere). */
    refreshKey?: number;
    /** Called after an entry is removed or marked read from this row. */
    onChanged?: () => void;
}

/**
 * "Continue Reading" rail. Opening an entry goes straight to the reader, which
 * resumes at the saved page (PDF/CBZ) or exact CFI (EPUB).
 */
export const ContinueReadingRow: React.FC<ContinueReadingRowProps> = ({ libraryId, enabled = true, refreshKey, onChanged }) => {
    const { items, remove } = useContinueReading(libraryId, enabled, refreshKey);
    const navigate = useNavigate();

    if (items.length === 0) return null;

    const act = (id: string, call: (id: string) => Promise<unknown>) => () => {
        call(id)
            .then(() => { remove(id); onChanged?.(); })
            .catch(err => console.error('Failed to update reading progress', err));
    };

    return (
        <ContentRow
            title="Continue Reading"
            items={items}
            isContinueWatching={true}
            onItemClick={(item) => navigate(`/reader/${item.id}`)}
            itemActions={(item) => [
                { label: 'Mark as Read', icon: <IconCheck size={12} glow={false} />, onSelect: act(item.id, mediaService.completeProgress) },
                { label: 'Remove from Row', icon: <IconClose size={12} glow={false} />, onSelect: act(item.id, mediaService.clearProgress) },
            ]}
        />
    );
};
