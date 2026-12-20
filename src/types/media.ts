// Media Types — aligned with the server's per-type catalog API.

/**
 * A lightweight card returned by listing/recent/search endpoints. `kind` tells you
 * which detail view to open and how to read `id`:
 *  - movie | episode | book | music_video -> id is a media item id (`/media/:id`)
 *  - series -> id is a series id (`/series/:id/detail`)
 */
export interface Card {
    id: number;
    kind: 'movie' | 'series' | 'episode' | 'book' | 'music_video' | string;
    title?: string;
    poster_url?: string;
    year?: number;
    stream_url?: string;
    /** Up to 4 thumbnail URLs for mosaic/collage cards (gallery cards only). */
    thumbs?: string[];
}

export interface CreditDto {
    name: string;
    character?: string;
    role?: string;
    profile_url?: string;
    ord?: number;
}

export interface MovieDetail {
    id: number;
    title?: string;
    year?: number;
    plot?: string;
    tagline?: string;
    runtime?: number;
    rating?: number;
    age_rating?: string;
    studio?: string;
    collection_name?: string;
    origin_country?: string;
    creator?: string;
    poster_url?: string;
    backdrop_url?: string;
    trailer_url?: string;
    provider_ids?: string; // JSON string from the server
    genres: string[];
    cast: CreditDto[];
    stream_url: string;
    file_name?: string;
    /** A manual edit pins this item: automatic refreshes leave it alone. */
    metadata_locked?: boolean;
}

export interface Season {
    id: number;
    season_number: number;
    episode_count: number;
    poster_url?: string;
    name?: string;
    plot?: string;
}

export interface SeriesDetail {
    id: number;
    name: string;
    year?: number;
    plot?: string;
    poster_url?: string;
    backdrop_url?: string;
    rating?: number;
    age_rating?: string;
    studio?: string;
    trailer_url?: string;
    collection_name?: string;
    origin_country?: string;
    creator?: string;
    provider_ids?: string;
    genres: string[];
    tags: string[];
    cast: CreditDto[];
    seasons: Season[];
    /** A manual edit pins this series: automatic refreshes leave it alone. */
    metadata_locked?: boolean;
}

export interface Episode {
    id: number;
    series_id?: number;
    series_name?: string;
    season_number?: number;
    episode_number?: number;
    title?: string;
    plot?: string;
    still_url?: string;
    runtime?: number;
    air_date?: string;
    stream_url?: string;
    metadata_locked?: boolean;
}

export interface BookDetail {
    id: number;
    title?: string;
    plot?: string;
    poster_url?: string;
    page_count?: number;
    reading_mode?: string;
    publisher?: string;
    published_date?: string;
    isbn?: string;
    chapter_number?: number;
    /** Comma-separated author name(s). */
    author?: string;
    year?: number;
    language?: string;
    genres?: string[];
    tags?: string[];
    metadata_locked?: boolean;
}

export interface BookSeriesDetail {
    id: number;
    name: string;
    plot?: string;
    poster_url?: string;
    backdrop_url?: string;
    rating?: number;
    /** Comma-separated author name(s). */
    author?: string;
    year?: number;
}

export interface Track {
    id: number;
    track_number?: number;
    disc_number?: number;
    title?: string;
    artist?: string;
    album?: string;
    cover_url?: string;
    duration?: number;
    stream_url: string;
}

/** One lyric line; `time` (seconds) is present only for synced (LRC) lyrics. */
export interface LyricLine {
    time?: number | null;
    text: string;
}

export interface Lyrics {
    synced: boolean;
    /** lrc | txt | embedded | lrclib | none */
    source: string;
    lines: LyricLine[];
}

export interface AlbumDetail {
    id: number;
    title: string;
    artist_id?: number;
    artist?: string;
    year?: number;
    cover_url?: string;
    tracks: Track[];
}

export interface ArtistDetail {
    id: number;
    name: string;
    bio?: string;
    image_url?: string;
    albums: Card[];
}

/** A single photo in a gallery grid / lightbox. `url` is full-res, `thumb_url` is scaled. */
export interface Photo {
    id: number;
    gallery_id?: number;
    title?: string;
    taken_at?: string;
    width?: number;
    height?: number;
    /** File modification time, "YYYY-MM-DD HH:MM:SS" UTC. */
    modified_at?: string;
    /** When the photo was first scanned into the library. */
    added_at?: string;
    url: string;
    thumb_url: string;
}

/** A photo album (Images library), with its photos, for the gallery detail view. */
export interface GalleryDetail {
    id: number;
    library_id: number;
    name: string;
    description?: string;
    cover_url?: string;
    taken_at?: string;
    image_count: number;
    images: Photo[];
}

/** Full EXIF/camera metadata for a single photo. */
export interface ImageDetail {
    id: number;
    gallery_id?: number;
    title?: string;
    taken_at?: string;
    width?: number;
    height?: number;
    camera_make?: string;
    camera_model?: string;
    lens?: string;
    iso?: number;
    focal_length?: number;
    aperture?: number;
    gps_lat?: number;
    gps_lon?: number;
    orientation?: number;
    url: string;
    thumb_url: string;
    file_name?: string;
}

export interface Playlist {
    id: number;
    name: string;
    track_count: number;
    created_at?: string;
}

export interface PlaylistDetail {
    id: number;
    name: string;
    tracks: Track[];
}

/** A per-user, ordered list of book items (chapters/volumes) across any books. */
export interface ReadingList {
    id: number;
    name: string;
    item_count: number;
    created_at?: string;
}

/** One book item in a reading list, with the caller's progress on it. */
export interface ReadingListEntry {
    /** Book media-item id; open with `/reader/:id`. */
    item_id: number;
    title?: string;
    book_series_id?: number;
    series_name?: string;
    chapter_number?: number;
    poster_url?: string;
    page_count?: number;
    /** Saved position (page index, or percent for EPUB); absent = unstarted. */
    position?: number;
    total?: number;
    completed: boolean;
}

export interface ReadingListDetail {
    id: number;
    name: string;
    items: ReadingListEntry[];
}

/** Per-user read/watch state of one item (absent = not started). */
export interface ProgressStatus {
    item_id: number;
    position: number;
    total_duration: number;
    /** Marked finished, or reached 95% of a known length. */
    completed: boolean;
}

/** Per-user "continue watching" entry. */
export interface ContinueItem {
    id: number;
    kind: string;
    title?: string;
    poster_url?: string;
    position: number;
    total_duration: number;
    reading_style?: string;
    /** Exact EPUB resume point (epub.js CFI); absent for paged formats (PDF/CBZ). */
    location?: string | null;
    stream_url: string;
}

// Detailed media info produced by the server's ffprobe path (transcode endpoints).
export interface MediaInfo {
    container?: string;
    size?: number;
    bit_rate?: number;
    video?: VideoStream;
    audio: AudioStream[];
    duration?: number;
}

export interface VideoStream {
    codec: string;
    profile?: string;
    width?: number;
    height?: number;
    aspect_ratio?: string;
    bit_rate?: number;
    frame_rate?: string;
    bit_depth?: number;
    pixel_format?: string;
    color_space?: string;
    color_transfer?: string;
    color_primaries?: string;
    ref_frames?: number;
    codec_tag?: string;
}

export interface AudioStream {
    index: number;
    codec: string;
    channels?: number;
    channel_layout?: string;
    sample_rate?: number;
    bit_rate?: number;
    language?: string;
    title?: string;
    default: boolean;
    forced: boolean;
}

export type MediaType = 'movie' | 'episode' | 'series' | 'book' | 'music_video';

// UI card model used by ContentRow / Dashboard carousels.
export interface MediaItem {
    id: string;
    title: string;
    posterUrl: string;
    progress?: number; // 0-100
    subtitle?: string;
    /** kind from the server card, so click handlers know where to navigate. */
    kind?: string;
}

/**
 * A sparse, hand-authored metadata edit (`PUT /media/:id`, `PUT /series/:id`).
 *
 * Send only the fields being changed: an omitted key leaves the stored value
 * alone, `null` clears it. One shape covers every entity type — the server applies
 * the subset the target owns. Saving locks the entity against automatic refreshes
 * unless `metadata_locked: false` is sent explicitly.
 */
export interface MetadataPatch {
    title?: string | null;
    original_title?: string | null;
    year?: number | null;
    plot?: string | null;
    tagline?: string | null;
    runtime?: number | null;
    rating?: number | null;
    age_rating?: string | null;
    /** Studio name; the server resolves it to a studio record. */
    studio?: string | null;
    collection_name?: string | null;
    origin_country?: string | null;
    /** Comma-separated creators/directors, as stored. */
    creator?: string | null;
    poster_url?: string | null;
    backdrop_url?: string | null;
    trailer_url?: string | null;
    /** Full replacement lists. */
    genres?: string[];
    tags?: string[];
    // Books
    publisher?: string | null;
    published_date?: string | null;
    isbn?: string | null;
    page_count?: number | null;
    /** Comma-separated author name(s) (books, book series). */
    author?: string | null;
    language?: string | null;
    // Episodes
    episode_number?: number | null;
    air_date?: string | null;
    still_url?: string | null;
    metadata_locked?: boolean;
}
