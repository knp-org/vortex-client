import React from 'react';
import {
    GlassBadge, GlassButton, GlassProgress, GlassText,
    IconBookOpen, IconChevronDown, IconChevronUp, IconTrash,
} from '@knp-org/liquid-glass-ui';
import { resolveImageUrl } from '@/services';
import type { ReadingListEntry } from '@/types';
import { entryLabel, entryProgress } from '../utils/entryLabel';

interface Props {
    entry: ReadingListEntry;
    index: number;
    count: number;
    onOpen: () => void;
    onMove: (delta: -1 | 1) => void;
    onRemove: () => void;
}

/** One reading-list entry: cover, label, read state, reorder/remove controls. */
export const ReadingListEntryRow: React.FC<Props> = ({ entry, index, count, onOpen, onMove, onRemove }) => {
    const { primary, secondary } = entryLabel(entry);
    const progress = entryProgress(entry);

    return (
        <div className="flex items-center gap-4 p-3 rounded-xl hover:bg-white/5 transition-colors">
            <span className="w-6 text-right text-xs text-outline-variant tabular-nums font-label">{index + 1}</span>
            <button
                type="button"
                onClick={onOpen}
                className="flex flex-1 min-w-0 items-center gap-4 text-left cursor-pointer"
                aria-label={`Read ${primary}${secondary ? `, ${secondary}` : ''}`}
            >
                <div className="w-12 h-16 shrink-0 rounded-lg overflow-hidden bg-white/5 flex items-center justify-center">
                    {entry.poster_url ? (
                        <img src={resolveImageUrl(entry.poster_url)} alt="" loading="lazy" className="w-full h-full object-cover" />
                    ) : (
                        <IconBookOpen size={20} glow={false} className="text-outline-variant" />
                    )}
                </div>
                <div className="flex-1 min-w-0 space-y-1">
                    <GlassText className="font-semibold truncate">{primary}</GlassText>
                    {secondary && <GlassText variant="muted" className="text-xs truncate">{secondary}</GlassText>}
                    {progress !== undefined && <div className="max-w-48"><GlassProgress progress={progress} /></div>}
                </div>
                {entry.completed && <GlassBadge className="!text-xs shrink-0">Read</GlassBadge>}
            </button>
            <div className="flex items-center gap-1 shrink-0">
                <GlassButton variant="ghost" shape="circle" size="sm" onClick={() => onMove(-1)} disabled={index === 0} aria-label="Move up">
                    <IconChevronUp size={16} glow={false} />
                </GlassButton>
                <GlassButton variant="ghost" shape="circle" size="sm" onClick={() => onMove(1)} disabled={index === count - 1} aria-label="Move down">
                    <IconChevronDown size={16} glow={false} />
                </GlassButton>
                <GlassButton variant="ghost" shape="circle" size="sm" onClick={onRemove} aria-label="Remove from reading list">
                    <IconTrash size={16} glow={false} />
                </GlassButton>
            </div>
        </div>
    );
};
