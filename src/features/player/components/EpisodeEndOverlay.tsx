import React from 'react';
import {
    GlassButton,
    GlassText,
    IconListVideo,
    IconNextTrack
} from '@knp-org/liquid-glass-ui';

interface EpisodeEndOverlayProps {
    /** Title of the next episode, shown as "Up next". */
    nextTitle?: string;
    /** Play the next episode now. */
    onNextEpisode: () => void;
    /** Dismiss the prompt and let the current episode's credits play out. */
    onWatchCredits: () => void;
}

/**
 * Shown over the video near the end of a TV-show episode. Offers to jump to the
 * next episode or keep watching the credits. Rendered conditionally by the
 * player (only for TV episodes that have a next episode).
 */
export const EpisodeEndOverlay: React.FC<EpisodeEndOverlayProps> = ({
    nextTitle, onNextEpisode, onWatchCredits,
}) => (
    <div className="absolute bottom-28 right-8 z-50 flex flex-col items-end gap-3 animate-fade-in">
        {nextTitle && (
            <GlassText className="text-white/70 text-sm max-w-xs truncate">
                Up next: <span className="text-white">{nextTitle}</span>
            </GlassText>
        )}
        <div className="flex items-center gap-3">
            <GlassButton
                shape="pill"
                onClick={onWatchCredits}
                className="h-11 px-5 gap-2 text-white transition-all hover:scale-105"
            >
                <IconListVideo size={18} />
                <span>Watch Credits</span>
            </GlassButton>
            <GlassButton
                variant="primary"
                shape="pill"
                onClick={onNextEpisode}
                className="h-11 px-6 gap-2 transition-all hover:scale-105"
            >
                <IconNextTrack size={18} className="fill-current" />
                <span>Next Episode</span>
            </GlassButton>
        </div>
    </div>
);
