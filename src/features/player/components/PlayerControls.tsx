import React, { useState } from 'react';
import {
    GlassButton,
    GlassCard,
    GlassSlider,
    GlassText,
    IconArrowLeft,
    IconAudioLines,
    IconCheck,
    IconMaximize,
    IconMinimize,
    IconNextTrack,
    IconPause,
    IconPlay,
    IconPrevTrack,
    IconSubtitles,
    IconVolumeHigh,
    IconVolumeMute
} from '@knp-org/liquid-glass-ui';
import { formatTime } from '../utils/formatTime';
import { api } from '@/services';
import type { Setting } from '@/types/settings';
import type { PlayerControlActions, PlayerControlState, TrackSelection } from '../types';

export interface PlayerControlsProps extends PlayerControlState, PlayerControlActions {
    /** Transparent overlay window: persistent back bar + pass-through clicks. */
    overlayMode?: boolean;
    /** Defer seek until the user releases the scrubber (mpv polling). */
    seekOnRelease?: boolean;
    tracks?: TrackSelection;
}

export const PlayerControls: React.FC<PlayerControlsProps> = ({
    playing,
    currentTime,
    duration,
    volume,
    muted,
    isFullscreen,
    title,
    showControls,
    overlayMode = false,
    seekOnRelease = false,
    tracks,
    onPlayPause,
    onSeek,
    onSeekPreview,
    onSeekCommit,
    onSkip,
    onVolumeChange,
    onToggleMute,
    onToggleFullscreen,
    onBack,
}) => {
    const [showSubtitleMenu, setShowSubtitleMenu] = useState(false);
    const [showAudioMenu, setShowAudioMenu] = useState(false);

    const [skipForward, setSkipForward] = React.useState(10);
    const [skipBackward, setSkipBackward] = React.useState(10);

    React.useEffect(() => {
        const fetchSettings = async () => {
            try {
                const data = await api.get<Setting[]>('/settings');
                const pSettings = data.find(s => s.key === 'player_settings');
                if (pSettings) {
                    const parsed = JSON.parse(pSettings.value);
                    if (parsed.skipForwardTime) setSkipForward(parsed.skipForwardTime);
                    if (parsed.skipBackwardTime) setSkipBackward(parsed.skipBackwardTime);
                }
            } catch (e) {
                // ignore
            }
        };
        fetchSettings();
    }, []);

    const handleSeekInput = (e: React.ChangeEvent<HTMLInputElement>) => {
        const t = Number(e.target.value);
        if (seekOnRelease) {
            onSeekPreview?.(t);
        } else {
            onSeek(t);
        }
    };

    const handleSeekRelease = (e: React.SyntheticEvent<HTMLInputElement>) => {
        const t = Number((e.target as HTMLInputElement).value);
        if (seekOnRelease) {
            onSeekCommit?.(t);
        }
    };

    const controlsLayerClass = overlayMode
        ? `absolute inset-0 transition-opacity duration-300 pointer-events-none ${showControls ? 'opacity-100' : 'opacity-0'}`
        : `absolute inset-0 transition-opacity duration-300 ${showControls ? 'opacity-100' : 'opacity-0 pointer-events-none'}`;

    const interactiveClass = overlayMode ? 'pointer-events-auto' : '';

    const topBar = (
        <div
            className={`absolute top-0 left-0 right-0 p-6 bg-gradient-to-b from-black/80 to-transparent ${overlayMode ? 'z-20' : 'z-10'}`}
        >
            <GlassButton
                type="button"
                variant="ghost"
                className="flex items-center gap-3 text-outline-variant hover:text-primary transition-colors"
                onClick={(e) => {
                    e.stopPropagation();
                    onBack();
                }}
            >
                <IconArrowLeft size={24} />
                <span className="text-lg font-medium truncate max-w-[60vw]">{title || 'Back'}</span>
            </GlassButton>
        </div>
    );

    return (
        <>
            {!overlayMode && topBar}

            <div className={controlsLayerClass}>
                <div className="absolute inset-0 flex items-center justify-center">
                    <GlassButton
                        shape="circle"
                        size="lg"
                        className={`${interactiveClass} w-20 h-20 text-white transition-all hover:scale-110`}
                        onClick={(e) => {
                            e.stopPropagation();
                            onPlayPause();
                        }}
                    >
                        {playing ? <IconPause size={36} /> : <IconPlay size={36} className="ml-1" />}
                    </GlassButton>
                </div>

                <div
                    className={`${interactiveClass} absolute bottom-0 left-0 right-0 p-6 bg-gradient-to-t from-black/80 to-transparent`}
                    onClick={(e) => e.stopPropagation()}
                >
                    <div className="mb-3 flex items-center gap-3">
                        <GlassText as="span" className="text-xs text-white/80 tabular-nums w-14 text-right">
                            {formatTime(currentTime)}
                        </GlassText>
                        <GlassSlider
                            min={0}
                            max={duration || 100}
                            step={1}
                            value={currentTime}
                            onChange={handleSeekInput}
                            onMouseUp={seekOnRelease ? handleSeekRelease : undefined}
                            onTouchEnd={seekOnRelease ? handleSeekRelease : undefined}
                            className="flex-1 cursor-pointer"
                        />
                        <GlassText as="span" className="text-xs text-white/80 tabular-nums w-14">{formatTime(duration)}</GlassText>
                    </div>

                    <div className="flex items-center gap-4 text-outline-variant">
                        <GlassButton variant="ghost" className="hover:text-primary transition-colors" onClick={onPlayPause}>
                            {playing ? <IconPause size={24} /> : <IconPlay size={24} />}
                        </GlassButton>
                        <GlassButton variant="ghost" className="hover:text-primary transition-colors flex items-center gap-1" onClick={() => onSkip(-skipBackward)}>
                            <IconPrevTrack size={20} />
                            <span className="text-[10px] opacity-70 font-mono">-{skipBackward}s</span>
                        </GlassButton>
                        <GlassButton variant="ghost" className="hover:text-primary transition-colors flex items-center gap-1" onClick={() => onSkip(skipForward)}>
                            <IconNextTrack size={20} />
                            <span className="text-[10px] opacity-70 font-mono">+{skipForward}s</span>
                        </GlassButton>

                        <div className="flex items-center gap-2">
                            <GlassButton variant="ghost" className="hover:text-primary transition-colors" onClick={onToggleMute}>
                                {muted || volume === 0 ? <IconVolumeMute size={20} /> : <IconVolumeHigh size={20} />}
                            </GlassButton>
                            <GlassSlider
                                min={0}
                                max={1}
                                step={0.05}
                                value={muted ? 0 : volume}
                                onChange={(e) => onVolumeChange(Number(e.target.value))}
                                className="w-24 cursor-pointer"
                            />
                        </div>

                        <div className="flex-1" />

                        {tracks && tracks.subtitles.length > 0 && (
                            <div className="relative">
                                <GlassButton
                                    variant="ghost"
                                    className={`transition-colors ${tracks.activeSubtitleId ? 'text-primary' : 'hover:text-primary'}`}
                                    onClick={(e) => {
                                        e.stopPropagation();
                                        setShowSubtitleMenu(!showSubtitleMenu);
                                        setShowAudioMenu(false);
                                    }}
                                >
                                    <IconSubtitles size={20} />
                                </GlassButton>
                                {showSubtitleMenu && (
                                    <GlassCard className="absolute bottom-10 right-0 p-0 py-1 rounded-lg min-w-[200px] max-h-[300px] overflow-y-auto">
                                        <GlassText variant="muted" className="px-3 py-1.5 text-xs uppercase tracking-wide">Subtitles</GlassText>
                                        <GlassButton
                                            variant="ghost"
                                            className="w-full flex items-center gap-2 px-3 py-2 text-sm text-white hover:bg-white/10 transition-colors"
                                            onClick={() => {
                                                tracks.onSelectSubtitle(null);
                                                setShowSubtitleMenu(false);
                                            }}
                                        >
                                            <span className="w-4">{!tracks.activeSubtitleId && <IconCheck size={14} />}</span>
                                            Off
                                        </GlassButton>
                                        {tracks.subtitles.map((sub) => (
                                            <GlassButton
                                                key={sub.id}
                                                variant="ghost"
                                                className="w-full flex items-center gap-2 px-3 py-2 text-sm text-white hover:bg-white/10 transition-colors"
                                                onClick={() => {
                                                    tracks.onSelectSubtitle(sub.id);
                                                    setShowSubtitleMenu(false);
                                                }}
                                            >
                                                <span className="w-4">
                                                    {tracks.activeSubtitleId === sub.id && (
                                                        <IconCheck size={14} className="text-primary" />
                                                    )}
                                                </span>
                                                <span className="flex-1 text-left truncate">{sub.label}</span>
                                                <span className="text-[10px] text-white/40 uppercase">
                                                    {sub.source === 'embedded' ? 'EMB' : 'EXT'}
                                                </span>
                                            </GlassButton>
                                        ))}
                                    </GlassCard>
                                )}
                            </div>
                        )}

                        {tracks && tracks.audioTracks.length > 1 && (
                            <div className="relative">
                                <GlassButton
                                    variant="ghost"
                                    className="hover:text-primary transition-colors"
                                    onClick={(e) => {
                                        e.stopPropagation();
                                        setShowAudioMenu(!showAudioMenu);
                                        setShowSubtitleMenu(false);
                                    }}
                                >
                                    <IconAudioLines size={20} />
                                </GlassButton>
                                {showAudioMenu && (
                                    <GlassCard className="absolute bottom-10 right-0 p-0 py-1 rounded-lg min-w-[220px] max-h-[300px] overflow-y-auto">
                                        <GlassText variant="muted" className="px-3 py-1.5 text-xs uppercase tracking-wide">Audio</GlassText>
                                        {tracks.audioTracks.map((track) => (
                                            <GlassButton
                                                key={track.index}
                                                variant="ghost"
                                                className="w-full flex items-center gap-2 px-3 py-2 text-sm text-white hover:bg-white/10 transition-colors"
                                                onClick={() => {
                                                    tracks.onSelectAudio(track.index);
                                                    setShowAudioMenu(false);
                                                }}
                                            >
                                                <span className="w-4">
                                                    {tracks.activeAudioIndex === track.index && (
                                                        <IconCheck size={14} className="text-primary" />
                                                    )}
                                                </span>
                                                <span className="flex-1 text-left truncate">{track.label}</span>
                                            </GlassButton>
                                        ))}
                                    </GlassCard>
                                )}
                            </div>
                        )}

                        <GlassButton variant="ghost" className="hover:text-primary transition-colors" onClick={onToggleFullscreen}>
                            {isFullscreen ? <IconMinimize size={20} /> : <IconMaximize size={20} />}
                        </GlassButton>
                    </div>
                </div>
            </div>

            {overlayMode && topBar}
        </>
    );
};
