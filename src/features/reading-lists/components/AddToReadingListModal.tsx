import React, { useState } from 'react';
import {
    GlassButton, GlassInput, GlassModal, GlassText,
    IconCheck, IconListPlus, IconPlus,
} from '@knp-org/liquid-glass-ui';
import { readingListService } from '@/services';
import { useReadingLists } from '../hooks/useReadingLists';

/** Adds one or more book item-ids to a chosen (or newly created) reading list. */
export const AddToReadingListModal: React.FC<{ itemIds: number[]; onClose: () => void }> = ({ itemIds, onClose }) => {
    const { lists, create } = useReadingLists();
    const [newName, setNewName] = useState('');
    const [busy, setBusy] = useState(false);
    const [added, setAdded] = useState<string | null>(null);
    const [msg, setMsg] = useState('');

    const addAll = async (listId: number, listName: string) => {
        setBusy(true);
        setMsg('');
        try {
            for (const id of itemIds) await readingListService.addItem(listId, id);
            setAdded(listName);
            setTimeout(onClose, 700);
        } catch (e) {
            setMsg(e instanceof Error ? e.message : 'Failed to add to reading list.');
        } finally {
            setBusy(false);
        }
    };

    const createAndAdd = async (e: React.FormEvent) => {
        e.preventDefault();
        if (!newName.trim()) return;
        setBusy(true);
        try {
            const list = await create(newName.trim());
            await addAll(list.id, list.name);
        } catch (e) {
            setMsg(e instanceof Error ? e.message : 'Failed to create reading list.');
            setBusy(false);
        }
    };

    return (
        <GlassModal
            isOpen
            onClose={onClose}
            className="max-w-md"
            title={<span className="flex items-center gap-2"><IconListPlus size={18} /> Add to Reading List</span>}
            footer={null}
        >
            <div className="space-y-4">
                {added ? (
                    <GlassText className="flex items-center gap-2"><IconCheck size={16} /> Added to “{added}”</GlassText>
                ) : (
                    <div className="max-h-56 overflow-y-auto flex flex-col gap-1">
                        {lists.map(list => (
                            <GlassButton
                                key={list.id}
                                variant="ghost"
                                disabled={busy}
                                onClick={() => addAll(list.id, list.name)}
                                className="w-full text-left py-3 px-2 rounded-lg flex items-center justify-between disabled:opacity-50"
                            >
                                <GlassText as="span">{list.name}</GlassText>
                                <GlassText as="span" variant="muted" className="text-xs">{list.item_count} items</GlassText>
                            </GlassButton>
                        ))}
                        {lists.length === 0 && (
                            <GlassText variant="muted">No reading lists yet — create one below.</GlassText>
                        )}
                    </div>
                )}

                <form onSubmit={createAndAdd} className="flex items-end gap-2 pt-2">
                    <GlassInput
                        label="New reading list"
                        containerClassName="flex-1"
                        value={newName}
                        onChange={(e) => setNewName(e.target.value)}
                        placeholder="Reading list name"
                    />
                    <GlassButton type="submit" variant="primary" disabled={!newName.trim() || busy || !!added}>
                        <IconPlus size={16} /> Create
                    </GlassButton>
                </form>

                {msg && <GlassText className="text-error text-sm">{msg}</GlassText>}
            </div>
        </GlassModal>
    );
};
