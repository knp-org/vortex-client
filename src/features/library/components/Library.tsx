import React, { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { MainLayout } from '@/app/layout/MainLayout';
import {
    GlassButton,
    GlassCard,
    GlassHeading,
    GlassSkeleton,
    GlassText,
    IconBookOpen,
    IconFileQuestion,
    IconFilm,
    IconImage,
    IconMusicNote,
    IconPlus,
    IconTrash,
    IconTv
} from '@knp-org/liquid-glass-ui';
import { MediaCard, ContinueReadingRow } from '@/features/media';
import { TrackList, useMusicPlayer } from '@/features/music';
import { AddToPlaylistModal } from '@/features/music';
import { CreateGalleryModal, GalleryCard } from '@/features/images';
import { useAuth } from '@/features/auth';
import { Library as ILibrary, Card, Track } from '@/types';
import { libraryService, mediaService } from '@/services';
import { useBookStatus } from '../hooks/useBookStatus';

type MusicView = 'albums' | 'artists' | 'tracks';

export const Library: React.FC = () => {
    const { id } = useParams<{ id: string }>();
    const navigate = useNavigate();
    const player = useMusicPlayer();
    const [items, setItems] = useState<Card[]>([]);
    const [library, setLibrary] = useState<ILibrary | null>(null);
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    // Music-only browse state.
    const [view, setView] = useState<MusicView>('albums');
    const [artists, setArtists] = useState<Card[]>([]);
    const [tracks, setTracks] = useState<Track[]>([]);
    const [addItems, setAddItems] = useState<number[] | null>(null);

    const isMusic = library?.library_type === 'music';
    const isMusicVideos = library?.library_type === 'music_videos';
    const isImages = library?.library_type === 'images';
    const isBooks = library?.library_type === 'books';
    const books = useBookStatus(id, isBooks);
    // Albums and the recycle bin mutate shared catalog content, so the API allows
    // them to admins only — don't offer the affordance to anyone else.
    const isAdmin = useAuth().user?.role === 'admin';
    const [creatingAlbum, setCreatingAlbum] = useState(false);

    useEffect(() => {
        const fetchData = async () => {
            if (!id) return;
            setIsLoading(true);
            setError(null);
            try {
                const libs = await libraryService.getAll();
                const currentLib = libs.find(l => l.id === parseInt(id));
                if (currentLib) setLibrary(currentLib);

                // The server returns ready-to-render cards (series already collapsed).
                setItems(await mediaService.libraryItems(id));
            } catch (err) {
                console.error("Failed to fetch library data", err);
                setError("Failed to connect to server. Please check your connection.");
            } finally {
                setIsLoading(false);
            }
        };

        fetchData();
    }, [id]);

    // Lazily load artists / tracks the first time their tab is opened.
    useEffect(() => {
        if (!id || !isMusic) return;
        if (view === 'artists' && artists.length === 0) {
            mediaService.artists(parseInt(id)).then(setArtists).catch(console.error);
        } else if (view === 'tracks' && tracks.length === 0) {
            mediaService.libraryTracks(id).then(setTracks).catch(console.error);
        }
    }, [id, isMusic, view, artists.length, tracks.length]);

    const getIcon = (type?: string) => {
        switch (type) {
            case 'movies': return <IconFilm size={32} className="text-primary" />;
            case 'tv_shows': return <IconTv size={32} className="text-primary" />;
            case 'music':
            case 'music_videos': return <IconMusicNote size={32} className="text-primary" />;
            case 'books': return <IconBookOpen size={32} className="text-primary" />;
            case 'images': return <IconImage size={32} className="text-primary" />;
            default: return <IconFileQuestion size={32} className="text-primary" />;
        }
    };

    const handleItemClick = (card: Card) => {
        if (card.kind === 'series') navigate(`/series/${card.id}`);
        else if (card.kind === 'book_series') navigate(`/book-series/${card.id}`);
        else if (card.kind === 'album') navigate(`/albums/${card.id}`);
        else if (card.kind === 'artist') navigate(`/artists/${card.id}`);
        else if (card.kind === 'gallery') navigate(`/galleries/${card.id}`);
        else navigate(`/media/${card.id}`);
    };

    const gridCols = isMusicVideos
        ? 'grid-cols-2 sm:grid-cols-3 lg:grid-cols-4'
        : 'grid-cols-3 sm:grid-cols-4 md:grid-cols-5 lg:grid-cols-6 xl:grid-cols-8';

    const grid = (cards: Card[]) => (
        <div className={`grid ${gridCols} gap-4 md:gap-6`}>
            {cards.map((card) => (
                <div key={`${card.kind}-${card.id}`} className="group cursor-pointer space-y-2">
                    {card.kind === 'gallery' ? (
                        <GalleryCard card={card} onClick={() => handleItemClick(card)} />
                    ) : (
                        <MediaCard
                            id={card.id}
                            title={card.title || ''}
                            posterUrl={card.poster_url}
                            type={card.kind === 'series' || card.kind === 'book_series' ? 'folder' : card.kind === 'album' ? 'album' : card.kind === 'artist' ? 'album' : 'movie'}
                            aspectRatio={isMusicVideos ? 'video' : isImages ? 'square' : 'poster'}
                            onClick={() => handleItemClick(card)}
                            {...books.decorate(card)}
                        />
                    )}
                </div>
            ))}
        </div>
    );

    const skeleton = (
        <div className={`grid ${gridCols} gap-4 md:gap-6`}>
            {[...Array(12)].map((_, i) => (
                <GlassSkeleton key={i} variant="card" className="aspect-[2/3] rounded-xl" height="auto" />
            ))}
        </div>
    );

    const tabs: { key: MusicView; label: string; count: number }[] = [
        { key: 'albums', label: 'Albums', count: items.length },
        { key: 'artists', label: 'Artists', count: artists.length },
        { key: 'tracks', label: 'Tracks', count: tracks.length },
    ];

    const headerCount = isMusic
        ? (view === 'albums' ? `${items.length} albums`
            : view === 'artists' ? `${artists.length} artists`
            : `${tracks.length} tracks`)
        : `${items.length} items`;

    const renderMusic = () => {
        if (view === 'artists') {
            return artists.length === 0
                ? <GlassText className="block text-center py-20 text-xl">No artists found.</GlassText>
                : grid(artists);
        }
        if (view === 'tracks') {
            return tracks.length === 0
                ? <GlassText className="block text-center py-20 text-xl">No tracks found.</GlassText>
                : (
                    <GlassCard className="rounded-2xl p-3 md:p-4">
                        <TrackList
                            tracks={tracks}
                            currentId={player.current?.id}
                            isPlaying={player.isPlaying}
                            onPlay={(i) => player.playQueue(tracks, i)}
                            onAdd={(itemId) => setAddItems([itemId])}
                            onAddMany={setAddItems}
                        />
                    </GlassCard>
                );
        }
        // albums
        return items.length === 0
            ? <GlassText className="block text-center py-20 text-xl">No albums found.</GlassText>
            : grid(items);
    };

    return (
        <MainLayout>
            <div className="p-8 space-y-8 animate-fade-in">
                {/* Header */}
                <div className="flex items-center space-x-4">
                    <GlassCard className="p-3 rounded-2xl">
                        {getIcon(library?.library_type)}
                    </GlassCard>
                    <div>
                        <GlassHeading as="h1" size="medium">{library?.name || 'Library'}</GlassHeading>
                        <GlassText variant="muted" className="text-sm">{headerCount}</GlassText>
                    </div>
                    {isImages && isAdmin && (
                        <div className="ml-auto flex items-center gap-2">
                            <GlassButton shape="pill" onClick={() => navigate(`/libraries/${id}/trash`)}>
                                <span className="inline-flex items-center gap-2"><IconTrash size={16} glow={false} /> Recycle Bin</span>
                            </GlassButton>
                            <GlassButton shape="pill" onClick={() => setCreatingAlbum(true)}>
                                <span className="inline-flex items-center gap-2"><IconPlus size={16} glow={false} /> New Album</span>
                            </GlassButton>
                        </div>
                    )}
                </div>

                {/* Music browse tabs */}
                {isMusic && (
                    <div className="flex items-center gap-2 border-b border-outline/40">
                        {tabs.map(t => (
                            <button
                                key={t.key}
                                onClick={() => setView(t.key)}
                                className={`px-4 py-2 -mb-px text-sm font-label border-b-2 transition-colors ${
                                    view === t.key
                                        ? 'border-primary text-primary'
                                        : 'border-transparent text-outline-variant hover:text-primary'
                                }`}
                            >
                                {t.label}
                            </button>
                        ))}
                    </div>
                )}

                {isBooks && <ContinueReadingRow libraryId={id} refreshKey={books.version} onChanged={books.reload} />}

                {/* Body */}
                {isLoading ? skeleton
                    : error ? (
                        <div className="text-center py-20">
                            <GlassHeading as="h2" size="small" className="text-error mb-2">Connection Error</GlassHeading>
                            <GlassText variant="muted">{error}</GlassText>
                        </div>
                    ) : isMusic ? renderMusic()
                    : items.length === 0 ? (
                        <div className="text-center py-20">
                            <GlassText className="block text-xl">No media found.</GlassText>
                        </div>
                    ) : grid(items)}
            </div>

            {addItems && <AddToPlaylistModal itemIds={addItems} onClose={() => setAddItems(null)} />}

            {creatingAlbum && id && (
                <CreateGalleryModal
                    libraryId={parseInt(id)}
                    onClose={() => setCreatingAlbum(false)}
                    onCreated={(galleryId) => navigate(`/galleries/${galleryId}`)}
                />
            )}
        </MainLayout>
    );
};
