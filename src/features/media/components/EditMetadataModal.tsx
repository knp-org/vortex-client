import React from 'react';
import {
    GlassAlert,
    GlassButton,
    GlassImageField,
    GlassInput,
    GlassModal,
    GlassSpinner,
    GlassText,
    GlassTextarea,
    GlassToggle,
} from '@knp-org/liquid-glass-ui';
import { resolveImageUrl } from '@/services';
import { useMetadataEditor } from '../hooks/useMetadataEditor';
import type { EditableKind } from '../hooks/useMetadataEditor';

interface EditMetadataModalProps {
    isOpen: boolean;
    onClose: () => void;
    /** Item id (`media_items.id`) or series id, matching `kind`. */
    id: number | string;
    kind: EditableKind;
    /** The detail object currently on screen — seeds the form. */
    source: object | null | undefined;
    /** Called after a successful save so the screen can reload its data. */
    onSaved: () => void | Promise<void>;
}

const TITLES: Record<EditableKind, string> = {
    movie: 'Edit Movie Metadata',
    music_video: 'Edit Music Video',
    series: 'Edit Series Metadata',
    book: 'Edit Book Metadata',
    episode: 'Edit Episode Metadata',
    book_series: 'Edit Series Metadata',
    season: 'Edit Season',
};

/**
 * Hand-edit the metadata of one catalog entry. Only changed fields are sent, and
 * saving locks the entry so a later automatic refresh can't overwrite the edit
 * (the lock can be turned off here as well).
 */
export const EditMetadataModal: React.FC<EditMetadataModalProps> = ({
    isOpen, onClose, id, kind, source, onSaved,
}) => {
    const {
        fields, values, setField, locked, setLocked, lockable, isDirty, isSaving, error, save,
        uploadImage, uploadingKey,
    } = useMetadataEditor(kind, source as Record<string, unknown> | null, isOpen);
    const busy = isSaving || uploadingKey !== null;

    const handleSave = async () => {
        if (await save(id)) {
            await onSaved();
            onClose();
        }
    };

    return (
        <GlassModal
            isOpen={isOpen}
            onClose={onClose}
            title={TITLES[kind]}
            className="max-w-3xl"
            footer={
                <div className="flex items-center justify-end gap-3">
                    <GlassButton variant="ghost" onClick={onClose} disabled={busy}>Cancel</GlassButton>
                    <GlassButton variant="primary" onClick={handleSave} disabled={busy || !isDirty}>
                        {isSaving ? 'Saving…' : 'Save Changes'}
                    </GlassButton>
                </div>
            }
        >
            <div className="relative max-h-[65vh] overflow-y-auto custom-scrollbar pr-1">
                {error && <GlassAlert variant="error" className="mb-4">{error}</GlassAlert>}

                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                    {fields.map(field => (
                        <div key={field.key} className={field.wide ? 'md:col-span-2' : undefined}>
                            {field.type === 'image' ? (
                                <GlassImageField
                                    label={field.label}
                                    aspect={field.aspect}
                                    value={values[field.key] ?? ''}
                                    previewSrc={resolveImageUrl(values[field.key])}
                                    onChange={v => setField(field.key, v)}
                                    onUpload={file => uploadImage(field.key, file)}
                                    uploading={uploadingKey === field.key}
                                />
                            ) : field.type === 'textarea' ? (
                                <GlassTextarea
                                    label={field.label}
                                    rows={4}
                                    placeholder={field.placeholder}
                                    value={values[field.key] ?? ''}
                                    onChange={e => setField(field.key, e.target.value)}
                                />
                            ) : (
                                <GlassInput
                                    label={field.label}
                                    type={field.type === 'number' ? 'number' : 'text'}
                                    step={field.type === 'number' ? 'any' : undefined}
                                    placeholder={field.placeholder}
                                    value={values[field.key] ?? ''}
                                    onChange={e => setField(field.key, e.target.value)}
                                />
                            )}
                        </div>
                    ))}
                </div>

                {lockable && <div className="mt-6 pt-4 border-t border-outline">
                    <GlassToggle
                        label="Lock metadata"
                        checked={locked}
                        onChange={e => setLocked(e.target.checked)}
                    />
                    <GlassText variant="muted" className="text-xs mt-2">
                        While locked, refreshes and rescans leave this entry alone. Identifying it
                        against a provider still replaces the metadata and clears the lock.
                    </GlassText>
                </div>}

                {isSaving && (
                    <div className="absolute inset-0 bg-black/60 backdrop-blur-sm flex items-center justify-center z-50 rounded-2xl">
                        <GlassSpinner size={32} />
                    </div>
                )}
            </div>
        </GlassModal>
    );
};
