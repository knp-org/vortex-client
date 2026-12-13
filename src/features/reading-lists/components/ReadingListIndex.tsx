import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
    GlassButton, GlassCard, GlassEmptyState, GlassHeading, GlassInput, GlassSpinner, GlassText,
    IconBookOpen, IconLibrary, IconPlus,
} from '@knp-org/liquid-glass-ui';
import { useReadingLists } from '../hooks/useReadingLists';

/** All of the caller's reading lists, with a create form. */
export const ReadingListIndex: React.FC = () => {
    const navigate = useNavigate();
    const { lists, isLoading, error, create } = useReadingLists();
    const [name, setName] = useState('');
    const [createError, setCreateError] = useState<string | null>(null);

    const submit = async (e: React.FormEvent) => {
        e.preventDefault();
        if (!name.trim()) return;
        try {
            await create(name.trim());
            setName('');
            setCreateError(null);
        } catch (err) {
            setCreateError(err instanceof Error ? err.message : 'Failed to create reading list');
        }
    };

    const open = (id: number) => navigate(`/reading-lists/${id}`);

    return (
        <div className="p-6 md:p-8 space-y-8 animate-fade-in">
            <div className="flex items-end justify-between gap-4 flex-wrap">
                <div>
                    <GlassHeading as="h1" size="medium">Reading Lists</GlassHeading>
                    <GlassText variant="muted" className="text-sm mt-1">
                        Line up chapters from any book and read them in order.
                    </GlassText>
                </div>
                <form onSubmit={submit} className="flex items-end gap-2">
                    <GlassInput label="New reading list" value={name} onChange={(e) => setName(e.target.value)} placeholder="Name" />
                    <GlassButton type="submit" size="sm" disabled={!name.trim()}>
                        <span className="inline-flex items-center gap-2"><IconPlus size={16} glow={false} /> Create</span>
                    </GlassButton>
                </form>
            </div>

            {(error || createError) && <GlassText className="text-error text-sm">{createError || error}</GlassText>}

            {isLoading ? (
                <div className="min-h-[30vh] flex items-center justify-center"><GlassSpinner size={40} /></div>
            ) : lists.length === 0 ? (
                <GlassEmptyState
                    icon={<IconLibrary size={28} glow={false} />}
                    title="No reading lists yet"
                    description="Create one here, then add chapters from any book with “Add to reading list”."
                />
            ) : (
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
                    {lists.map(list => (
                        <GlassCard
                            key={list.id}
                            role="button"
                            tabIndex={0}
                            onClick={() => open(list.id)}
                            onKeyDown={(e) => {
                                if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); open(list.id); }
                            }}
                            className="text-left rounded-2xl p-5 cursor-pointer flex items-center gap-4"
                        >
                            <div className="w-12 h-12 rounded-xl bg-primary/10 border border-primary/20 flex items-center justify-center text-primary">
                                <IconBookOpen size={22} glow={false} />
                            </div>
                            <div className="min-w-0">
                                <div className="text-primary font-heading truncate">{list.name}</div>
                                <div className="text-xs text-outline-variant font-label">
                                    {list.item_count} {list.item_count === 1 ? 'item' : 'items'}
                                </div>
                            </div>
                        </GlassCard>
                    ))}
                </div>
            )}
        </div>
    );
};
