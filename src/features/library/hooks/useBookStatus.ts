import { useCallback, useEffect, useState } from 'react';
import { IconCheck, IconEyeOff } from '@knp-org/liquid-glass-ui';
import React from 'react';
import { mediaService } from '@/services';
import type { Card, ProgressStatus } from '@/types';
import type { CardAction } from '@/features/media';

/**
 * Per-user read state for a Books library: a "Read" badge or progress bar per
 * book card, plus "Mark as Read/Unread" menu actions. `version` bumps after any
 * change so the Continue Reading row can re-fetch.
 */
export function useBookStatus(libraryId: string | undefined, enabled: boolean) {
    const [status, setStatus] = useState<Map<number, ProgressStatus>>(new Map());
    const [version, setVersion] = useState(0);

    const reload = useCallback(() => setVersion(v => v + 1), []);

    useEffect(() => {
        if (!enabled || !libraryId) { setStatus(new Map()); return; }
        let cancelled = false;
        mediaService.libraryProgress(libraryId)
            .then(rows => { if (!cancelled) setStatus(new Map(rows.map(r => [r.item_id, r]))); })
            .catch(err => console.error('Failed to load reading status', err));
        return () => { cancelled = true; };
    }, [libraryId, enabled, version]);

    /** Badge / progress / menu actions for a card (book cards only). */
    const decorate = useCallback((card: Card): { badge?: string; progress?: number; actions?: CardAction[] } => {
        if (!enabled || card.kind !== 'book') return {};
        const s = status.get(card.id);
        const run = (call: (id: number) => Promise<unknown>) => () => {
            call(card.id).then(reload).catch(err => console.error('Failed to update reading status', err));
        };
        const actions: CardAction[] = s?.completed || (s && s.position > 0)
            ? [{ label: 'Mark as Unread', icon: React.createElement(IconEyeOff, { size: 12, glow: false }), onSelect: run(mediaService.clearProgress) }]
            : [];
        if (!s?.completed) {
            actions.unshift({ label: 'Mark as Read', icon: React.createElement(IconCheck, { size: 12, glow: false }), onSelect: run(mediaService.completeProgress) });
        }
        if (s?.completed) return { badge: 'Read', actions };
        const progress = s && s.total_duration > 0 && s.position > 0
            ? Math.min(100, Math.floor(((s.position + 1) / s.total_duration) * 100))
            : undefined;
        return { progress, actions };
    }, [enabled, status, reload]);

    return { decorate, version, reload };
}
