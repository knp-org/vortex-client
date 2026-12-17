import { useState } from 'react';
import type { Episode, Season } from '@/types';

/** An episode or season of the open series that is being hand-edited. */
export interface ChildEditTarget {
    kind: 'episode' | 'season';
    id: number;
    source: object;
}

/** Tracks which episode/season (if any) the series screen's editor is open for. */
export function useChildEditor() {
    const [target, setTarget] = useState<ChildEditTarget | null>(null);
    return {
        target,
        editEpisode: (episode: Episode) => setTarget({ kind: 'episode', id: episode.id, source: episode }),
        editSeason: (season: Season) => setTarget({ kind: 'season', id: season.id, source: season }),
        close: () => setTarget(null),
    };
}
