import { useEffect, useMemo, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { SeriesDetail, CreditDto, Episode } from '@/types';
import { mediaService, bookService } from '@/services';
import { useAuth } from '@/features/auth';
import type { BookInfo } from '@/services';
import { openExternal } from '@/shared/utils';

/**
 * All data, state, and actions for the media/series detail screen. The screen
 * component ([MediaDetail]) is purely presentational on top of this hook.
 *
 * Routes: `/media/:id` (movie | book | episode — discriminated by `kind`) and
 * `/series/:seriesId` (a TV show).
 */
/** Session key for remembering the last-open season of a given series. */
const seasonStorageKey = (seriesId: string) => `vortex:series:${seriesId}:season`;

export function useMediaDetail() {
    const { id, seriesId } = useParams<{ id?: string; seriesId?: string }>();
    const navigate = useNavigate();
    const { user } = useAuth();
    const isSeries = !!seriesId;
    /** Metadata edits are server-side admin-only; hide the entry point for others. */
    const canEditMetadata = user?.role === 'admin';

    // For a single item this is a MovieDetail | BookDetail | Episode (+ `kind`).
    const [media, setMedia] = useState<any>(null);
    const [series, setSeries] = useState<SeriesDetail | null>(null);
    const [bookInfo, setBookInfo] = useState<BookInfo | null>(null);
    const [isBook, setIsBook] = useState(false);
    const [isFavorite, setIsFavorite] = useState(false);
    const [isLoading, setIsLoading] = useState(true);

    // Series-specific state. Seed from the last-open season for this series so a
    // remount (e.g. Back from the player) doesn't reset to season 1 — and so the
    // persistence effect below doesn't clobber the stored value on first render.
    const [selectedSeason, setSelectedSeason] = useState<number>(
        () => Number(seriesId && sessionStorage.getItem(seasonStorageKey(seriesId))) || 1,
    );
    const [episodes, setEpisodes] = useState<Episode[]>([]);
    const [isEpisodesLoading, setIsEpisodesLoading] = useState(false);
    /** Bumped to refetch the open season's episodes (e.g. after an episode edit). */
    const [episodesNonce, setEpisodesNonce] = useState(0);
    const reloadEpisodes = () => setEpisodesNonce(n => n + 1);
    const [isSeasonOpen, setIsSeasonOpen] = useState(false);
    const [error, setError] = useState<string | null>(null);

    const [isIdentifyOpen, setIsIdentifyOpen] = useState(false);
    const [isEditOpen, setIsEditOpen] = useState(false);
    const [isMenuOpen, setIsMenuOpen] = useState(false);

    // Cast is already structured on the movie/series detail.
    const parsedCast = useMemo<CreditDto[]>(
        () => ((isSeries ? series?.cast : media?.cast) ?? []),
        [isSeries, series, media],
    );

    useEffect(() => {
        const fetchData = async () => {
            setIsLoading(true);
            setError(null);
            setIsBook(false);
            try {
                if (isSeries && seriesId) {
                    const data = await mediaService.series(seriesId);
                    setSeries(data);
                    if (data.seasons.length > 0) {
                        // Restore the season the user last had open for this series
                        // (e.g. after backing out of the player), falling back to
                        // the first season when there's nothing valid remembered.
                        const remembered = Number(sessionStorage.getItem(seasonStorageKey(seriesId)));
                        const hasRemembered = data.seasons.some(s => s.season_number === remembered);
                        setSelectedSeason(hasRemembered ? remembered : data.seasons[0].season_number);
                    }
                } else if (id) {
                    // `/media/:id` is polymorphic; `kind` discriminates the shape.
                    const data: any = await mediaService.movie(id);
                    setMedia(data);
                    if (data?.kind === 'book') {
                        setIsBook(true);
                        try {
                            setBookInfo(await bookService.info(id));
                        } catch (e) {
                            console.error('Failed to fetch book info', e);
                            setBookInfo(null);
                        }
                    }
                } else {
                    setError('Invalid URL parameters');
                }
            } catch (err: any) {
                console.error('Failed to fetch details', err);
                setError(err.message || 'Failed to load content');
            } finally {
                setIsLoading(false);
            }
        };
        fetchData();
    }, [id, seriesId, isSeries]);

    // Remember the open season so returning to this series (e.g. via the
    // player's back button) restores it instead of snapping back to season 1.
    useEffect(() => {
        if (!isSeries || !seriesId || !selectedSeason) return;
        sessionStorage.setItem(seasonStorageKey(seriesId), String(selectedSeason));
    }, [isSeries, seriesId, selectedSeason]);

    // Fetch episodes when the selected season changes.
    useEffect(() => {
        const fetchEpisodes = async () => {
            if (!isSeries || !seriesId || !selectedSeason) return;
            setIsEpisodesLoading(true);
            try {
                setEpisodes(await mediaService.seasonEpisodes(seriesId, selectedSeason));
            } catch (error) {
                console.error('Failed to fetch episodes', error);
            } finally {
                setIsEpisodesLoading(false);
            }
        };
        fetchEpisodes();
    }, [isSeries, seriesId, selectedSeason, episodesNonce]);

    // Favorites apply to individual items (movie/book/episode), not whole series.
    useEffect(() => {
        if (isSeries || !id) { setIsFavorite(false); return; }
        mediaService.favorites()
            .then(favs => setIsFavorite(favs.some(c => String(c.id) === id)))
            .catch(() => {});
    }, [id, isSeries]);

    const toggleFavorite = async () => {
        if (isSeries || !id) return;
        try {
            if (isFavorite) await mediaService.removeFavorite(id);
            else await mediaService.addFavorite(id);
            setIsFavorite(v => !v);
        } catch (e) {
            console.error('Failed to toggle favorite', e);
        }
    };

    const refreshData = async () => {
        if (isSeries && seriesId) {
            setSeries(await mediaService.series(seriesId));
        } else if (id) {
            setMedia(await mediaService.movie(id));
        }
    };

    const handleIdentify = async (providerId: string, mediaType: 'movie' | 'series', providerName?: string) => {
        try {
            const body = { provider_id: providerId, media_type: mediaType, provider_name: providerName };
            if (isSeries && seriesId) {
                await mediaService.identifySeries(seriesId, body);
            } else if (id) {
                await mediaService.identifyMedia(id, body);
            } else {
                return;
            }
            await refreshData();
            setIsIdentifyOpen(false);
        } catch (error) {
            console.error('Identify error', error);
        }
    };

    /** Which entity the metadata editor should edit on this screen. */
    const editKind: 'movie' | 'music_video' | 'series' | 'book' | 'episode' =
        isSeries ? 'series'
            : isBook ? 'book'
            : media?.kind === 'episode' ? 'episode'
            : media?.kind === 'music_video' ? 'music_video'
            : 'movie';

    const openEditor = () => {
        setIsMenuOpen(false);
        setIsEditOpen(true);
    };

    const handleRefresh = async () => {
        setIsMenuOpen(false);
        setIsLoading(true);
        try {
            if (isSeries && seriesId) {
                await mediaService.refreshSeries(seriesId);
            } else if (id) {
                await mediaService.refreshMedia(id);
            }
            // Reload to force image cache clear and a fresh data fetch.
            window.location.reload();
        } catch (error) {
            console.error('Refresh failed', error);
            setIsLoading(false);
        }
    };

    const handlePlay = (mediaId?: number) => {
        if (isBook && (mediaId || media?.id)) {
            navigate(`/reader/${mediaId ?? media!.id}`);
            return;
        }
        if (mediaId) {
            navigate(`/player/${mediaId}`);
        } else if (media?.id) {
            navigate(`/player/${media.id}`);
        } else if (episodes.length > 0) {
            navigate(`/player/${episodes[0].id}`);
        }
    };

    // A trailer may arrive as a full URL or as a bare YouTube video id.
    const rawTrailer = (isSeries ? series?.trailer_url : media?.trailer_url) || '';
    const trailerUrl = !rawTrailer
        ? undefined
        : /^https?:\/\//i.test(rawTrailer)
            ? rawTrailer
            : `https://www.youtube.com/watch?v=${rawTrailer}`;

    const openTrailer = () => {
        if (trailerUrl) void openExternal(trailerUrl);
    };

    return {
        navigate, isSeries, isBook,
        trailerUrl, openTrailer,
        media, series, bookInfo, isLoading, error,
        selectedSeason, setSelectedSeason, episodes, isEpisodesLoading,
        isSeasonOpen, setIsSeasonOpen,
        isIdentifyOpen, setIsIdentifyOpen, isMenuOpen, setIsMenuOpen,
        isEditOpen, setIsEditOpen, editKind, openEditor, refreshData, canEditMetadata, reloadEpisodes,
        parsedCast, handleIdentify, handleRefresh, handlePlay,
        isFavorite, toggleFavorite,
    };
}
