import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
    GlassButton, GlassCard, GlassEmptyState, GlassHeading, GlassModal, GlassSpinner, GlassText,
    IconArrowLeft, IconBookOpen, IconTrash,
} from '@knp-org/liquid-glass-ui';
import { useReadingList } from '../hooks/useReadingList';
import { readerPath } from '../hooks/useReadingListNav';
import { ReadingListEntryRow } from './ReadingListEntryRow';

/** One reading list: its entries in order, "Continue", reorder and remove. */
export const ReadingListView: React.FC<{ id: number }> = ({ id }) => {
    const navigate = useNavigate();
    const { list, error, removeItem, move, deleteList, resumeEntry } = useReadingList(id);
    const [confirmDelete, setConfirmDelete] = useState(false);

    if (error) {
        return (
            <div className="min-h-[50vh] flex flex-col items-center justify-center gap-4">
                <GlassText className="text-error">{error}</GlassText>
                <GlassButton onClick={() => navigate('/reading-lists')}>Back to reading lists</GlassButton>
            </div>
        );
    }

    if (!list) {
        return <div className="min-h-[50vh] flex items-center justify-center"><GlassSpinner size={40} /></div>;
    }

    const read = (itemId: number) => navigate(readerPath(itemId, id));
    const readCount = list.items.filter(i => i.completed).length;
    const started = list.items.some(i => i.completed || (i.position ?? 0) > 0);

    const onDelete = async () => {
        await deleteList();
        navigate('/reading-lists');
    };

    return (
        <div className="p-6 md:p-8 space-y-6 animate-fade-in">
            <GlassButton shape="circle" onClick={() => navigate('/reading-lists')} aria-label="Back">
                <IconArrowLeft size={20} glow={false} />
            </GlassButton>

            <div className="flex items-end justify-between gap-4 flex-wrap">
                <div>
                    <p className="text-xs uppercase tracking-wider text-outline-variant font-label">Reading list</p>
                    <GlassHeading as="h1" size="large" className="text-3xl md:text-4xl">{list.name}</GlassHeading>
                    <GlassText variant="muted" className="text-sm mt-1">
                        {list.items.length} {list.items.length === 1 ? 'item' : 'items'} · {readCount} read
                    </GlassText>
                </div>
                <div className="flex items-center gap-3">
                    <GlassButton onClick={() => resumeEntry && read(resumeEntry.item_id)} disabled={!resumeEntry}>
                        <span className="inline-flex items-center gap-2">
                            <IconBookOpen size={18} glow={false} /> {started ? 'Continue' : 'Start Reading'}
                        </span>
                    </GlassButton>
                    <GlassButton variant="danger" onClick={() => setConfirmDelete(true)}>
                        <span className="inline-flex items-center gap-2"><IconTrash size={18} glow={false} /> Delete</span>
                    </GlassButton>
                </div>
            </div>

            {list.items.length === 0 ? (
                <GlassEmptyState
                    icon={<IconBookOpen size={28} glow={false} />}
                    title="This list is empty"
                    description="Open a book or a series chapter and choose “Add to reading list”."
                />
            ) : (
                <GlassCard className="rounded-2xl p-2 md:p-3">
                    {list.items.map((entry, index) => (
                        <ReadingListEntryRow
                            key={entry.item_id}
                            entry={entry}
                            index={index}
                            count={list.items.length}
                            onOpen={() => read(entry.item_id)}
                            onMove={(delta) => move(index, delta)}
                            onRemove={() => removeItem(entry.item_id)}
                        />
                    ))}
                </GlassCard>
            )}

            <GlassModal
                isOpen={confirmDelete}
                onClose={() => setConfirmDelete(false)}
                title="Delete reading list"
                footer={
                    <>
                        <GlassButton variant="ghost" onClick={() => setConfirmDelete(false)}>Cancel</GlassButton>
                        <GlassButton variant="danger" onClick={onDelete}>Delete</GlassButton>
                    </>
                }
            >
                <GlassText>Delete reading list "{list.name}"? The books themselves are not affected.</GlassText>
            </GlassModal>
        </div>
    );
};
