import React from 'react';
import {
    GlassCard,
    GlassSlider,
    IconChevronUp,
    IconLoop,
    IconMusicNote,
    IconNextTrack,
    IconPause,
    IconPlay,
    IconPrevTrack,
    IconRepeatOne,
    IconSeekBackward,
    IconSeekForward,
    IconShuffle,
    IconVolumeHigh,
    IconVolumeLow,
    IconVolumeMute,
    IconX
} from '@knp-org/liquid-glass-ui';
import { resolveImageUrl } from '@/services';
import { useMusicPlayer } from '../MusicPlayerContext';

const fmt = (s: number) => {
    if (!isFinite(s) || s < 0) s = 0;
    const m = Math.floor(s / 60);
    const sec = Math.floor(s % 60);
    return `${m}:${sec.toString().padStart(2, '0')}`;
};

export const MusicPlayerBar: React.FC = () => {
    const p = useMusicPlayer();
    if (!p.hasTrack || !p.current) return null;
    const t = p.current;

    const VolIcon = p.muted || p.volume === 0 ? IconVolumeMute : p.volume < 0.5 ? IconVolumeLow : IconVolumeHigh;

    return (
        <GlassCard className="shrink-0 h-20 rounded-none border-x-0 border-b-0 px-4 py-0 flex items-center gap-4 z-40">
            {/* Now playing — click to open the full-screen player */}
            <div className="flex items-center gap-3 w-1/4 min-w-0">
                <button
                    onClick={() => p.setExpanded(true)}
                    title="Open full-screen player"
                    className="w-14 h-14 rounded-lg overflow-hidden bg-white/5 border border-outline shrink-0 flex items-center justify-center group relative"
                >
                    {t.cover_url ? (
                        <img src={resolveImageUrl(t.cover_url)} alt={t.album || ''} className="w-full h-full object-cover" />
                    ) : (
                        <IconMusicNote size={20} className="text-outline-variant" />
                    )}
                    <span className="absolute inset-0 bg-black/40 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center">
                        <IconChevronUp size={18} className="text-white" />
                    </span>
                </button>
                <button onClick={() => p.setExpanded(true)} className="min-w-0 text-left">
                    <div className="text-primary text-sm font-medium font-heading truncate">{t.title || 'Unknown'}</div>
                    <div className="text-outline-variant text-xs font-label truncate">{t.artist || t.album || ''}</div>
                </button>
            </div>

            {/* Controls + progress */}
            <div className="flex-1 flex flex-col items-center gap-1 min-w-0">
                <div className="flex items-center gap-3 text-outline-variant">
                    <button onClick={p.toggleShuffle} title="Shuffle" className={`relative p-1.5 rounded-full transition-colors ${p.shuffle ? 'text-primary bg-primary/15' : 'hover:text-primary'}`}>
                        <IconShuffle size={16} />
                        {p.shuffle && <span className="absolute bottom-0 left-1/2 -translate-x-1/2 w-1 h-1 rounded-full bg-primary" />}
                    </button>
                    <button onClick={p.prev} title="Previous" className="p-1.5 rounded-full hover:text-primary transition-colors">
                        <IconPrevTrack size={18} className="fill-current" />
                    </button>
                    <button onClick={() => p.skip(-10)} title="Back 10s" className="p-1.5 rounded-full hover:text-primary transition-colors">
                        <IconSeekBackward size={16} />
                    </button>
                    <button onClick={p.togglePlay} title={p.isPlaying ? 'Pause' : 'Play'}
                        className="w-9 h-9 rounded-full bg-primary text-on-primary flex items-center justify-center hover:scale-105 transition-transform">
                        {p.isPlaying ? <IconPause size={18} className="fill-current" /> : <IconPlay size={18} className="fill-current ml-0.5" />}
                    </button>
                    <button onClick={() => p.skip(10)} title="Forward 10s" className="p-1.5 rounded-full hover:text-primary transition-colors">
                        <IconSeekForward size={16} />
                    </button>
                    <button onClick={p.next} title="Next" className="p-1.5 rounded-full hover:text-primary transition-colors">
                        <IconNextTrack size={18} className="fill-current" />
                    </button>
                    <button onClick={p.cycleRepeat} title={`Repeat: ${p.repeat}`} className={`relative p-1.5 rounded-full transition-colors ${p.repeat !== 'off' ? 'text-primary bg-primary/15' : 'hover:text-primary'}`}>
                        {p.repeat === 'one' ? <IconRepeatOne size={16} /> : <IconLoop size={16} />}
                        {p.repeat !== 'off' && <span className="absolute bottom-0 left-1/2 -translate-x-1/2 w-1 h-1 rounded-full bg-primary" />}
                    </button>
                </div>

                <div className="w-full flex items-center gap-2 max-w-xl">
                    <span className="text-[10px] text-outline-variant font-label w-9 text-right tabular-nums">{fmt(p.position)}</span>
                    <GlassSlider
                        min={0}
                        max={p.duration || 0}
                        step={0.1}
                        value={p.position}
                        onChange={(e) => p.seek(parseFloat(e.target.value))}
                        className="flex-1 cursor-pointer"
                    />
                    <span className="text-[10px] text-outline-variant font-label w-9 tabular-nums">{fmt(p.duration)}</span>
                </div>
            </div>

            {/* Volume (scroll to change) */}
            <div
                className="w-1/5 min-w-0 flex items-center justify-end gap-2 text-outline-variant"
                onWheel={(e) => { e.preventDefault(); p.bumpVolume(e.deltaY < 0 ? 0.05 : -0.05); }}
                title="Scroll to change volume"
            >
                <button onClick={p.toggleMute} className="p-1.5 rounded-full hover:text-primary transition-colors">
                    <VolIcon size={18} />
                </button>
                <GlassSlider
                    min={0}
                    max={1}
                    step={0.01}
                    value={p.muted ? 0 : p.volume}
                    onChange={(e) => p.setVolume(parseFloat(e.target.value))}
                    className="w-24 cursor-pointer"
                />
                <button onClick={p.stop} title="Close player" className="p-1.5 rounded-full hover:text-primary transition-colors ml-1">
                    <IconX size={16} />
                </button>
            </div>
        </GlassCard>
    );
};
