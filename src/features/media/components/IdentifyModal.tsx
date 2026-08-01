import React, { useState, useEffect } from 'react';
import {
    GlassBadge,
    GlassButton,
    GlassEmptyState,
    GlassHeading,
    GlassModal,
    GlassSearch,
    GlassSpinner,
    GlassText,
    IconFilm,
    IconSearch,
    IconTv
} from '@knp-org/liquid-glass-ui';
import { resolveImageUrl, api } from '@/services';

interface IdentifyModalProps {
    isOpen: boolean;
    onClose: () => void;
    onIdentify: (providerId: string, mediaType: 'movie' | 'series', providerName?: string) => Promise<void>;
    currentTitle: string;
    isSeries: boolean;
}

interface SearchResult {
    title: string;
    year?: string;
    poster_url?: string;
    media_type: 'movie' | 'series';
    overview?: string;
    provider_ids?: {
        [key: string]: any;
    };
}

export const IdentifyModal: React.FC<IdentifyModalProps> = ({
    isOpen,
    onClose,
    onIdentify,
    currentTitle,
    isSeries
}) => {
    const [query, setQuery] = useState(currentTitle);
    const [results, setResults] = useState<SearchResult[]>([]);
    const [isLoading, setIsLoading] = useState(false);
    const [isIdentifying, setIsIdentifying] = useState(false);

    useEffect(() => {
        if (isOpen) {
            setQuery(currentTitle);
            setResults([]);
            handleSearch(currentTitle);
        }
    }, [isOpen, currentTitle]);

    const handleSearch = async (searchQuery: string) => {
        if (!searchQuery.trim()) return;

        setIsLoading(true);
        try {
            // Extract year from query, e.g., "Matrix (1999)" -> "Matrix", "1999"
            let name = searchQuery;
            let year = '';
            const match = searchQuery.match(/^(.*?)\s*\(?(\d{4})\)?\s*$/);
            if (match && match[2]) {
                name = match[1].trim();
                year = match[2];
            }

            const typeParam = isSeries ? '&media_type=series' : '&media_type=movie';
            const yearParam = year ? `&year=${year}` : '';
            const data = await api.get<SearchResult[]>(`/metadata/search?query=${encodeURIComponent(name)}${typeParam}${yearParam}`);
            setResults(data);
        } catch (error) {
            console.error("Search failed", error);
        } finally {
            setIsLoading(false);
        }
    };

    const handleSelect = async (result: SearchResult) => {
        console.log("IdentifyModal: handleSelect called with:", result);

        // Find the first available provider ID from the result
        let providerId = "";
        let providerName = "";
        if (result.provider_ids) {
            for (const [name, value] of Object.entries(result.provider_ids)) {
                if (value != null && value !== '') {
                    providerName = name;
                    providerId = value.toString();
                    break;
                }
            }
        }

        if (!providerId) {
            console.error("IdentifyModal: No provider ID found in result", result);
            return;
        }

        setIsIdentifying(true);
        try {
            console.log("IdentifyModal: Calling onIdentify callback...", { provider_id: providerId, media_type: result.media_type, provider_name: providerName });
            await onIdentify(providerId, result.media_type, providerName);
            console.log("IdentifyModal: onIdentify successful");
            onClose();
        } catch (error) {
            console.error("Identification failed", error);
        } finally {
            setIsIdentifying(false);
        }
    };

    /** Get a stable React key from whichever provider ID is present */
    const resultKey = (result: SearchResult, index: number): string => {
        if (result.provider_ids) {
            for (const v of Object.values(result.provider_ids)) {
                if (v != null) return v.toString();
            }
        }
        return String(index);
    };

    return (
        <GlassModal
            isOpen={isOpen}
            onClose={onClose}
            title={`Identify ${isSeries ? 'Series' : 'Movie'}`}
            className="max-w-2xl"
            footer={null}
        >
            <div className="relative flex flex-col max-h-[60vh]">
                {/* Search Bar */}
                <div className="flex items-center gap-2 pb-2">
                    <div className="flex-1">
                        <GlassSearch
                            value={query}
                            onChange={(e) => setQuery(e.target.value)}
                            onKeyDown={(e) => e.key === 'Enter' && handleSearch(query)}
                            placeholder="Search for correct title..."
                        />
                    </div>
                    <GlassButton variant="primary" size="sm" onClick={() => handleSearch(query)} disabled={isLoading}>
                        {isLoading ? 'Searching...' : 'Search'}
                    </GlassButton>
                </div>

                {/* Results List */}
                <div className="flex-1 overflow-y-auto py-2 space-y-2 custom-scrollbar">
                    {results.length === 0 && !isLoading && (
                        <GlassEmptyState
                            icon={<IconSearch size={40} />}
                            title="No results found"
                            description="Try a different search term."
                        />
                    )}

                    {results.map((result, index) => (
                        <div
                            key={resultKey(result, index)}
                            className="flex items-center gap-4 p-3 rounded-xl hover:bg-white/5 border border-transparent hover:border-outline cursor-pointer transition-all group"
                            onClick={() => handleSelect(result)}
                        >
                            <div className="w-12 h-16 bg-surface/50 border border-outline rounded-md overflow-hidden flex-shrink-0">
                                {result.poster_url ? (
                                    <img src={resolveImageUrl(result.poster_url)} alt={result.title} className="w-full h-full object-cover" />
                                ) : (
                                    <div className="w-full h-full flex items-center justify-center text-outline-variant">
                                        {result.media_type === 'series' ? <IconTv size={16} /> : <IconFilm size={16} />}
                                    </div>
                                )}
                            </div>

                            <div className="flex-1 min-w-0">
                                <GlassHeading as="h3" size="small" className="truncate">
                                    {result.title}
                                </GlassHeading>
                                <div className="flex items-center gap-2 mt-0.5">
                                    {result.year && <GlassText as="span" variant="muted" className="text-sm">{result.year}</GlassText>}
                                    <GlassBadge className="capitalize">{result.media_type}</GlassBadge>
                                    {/* Show which provider this result came from */}
                                    {result.provider_ids && Object.keys(result.provider_ids).map(name => (
                                        <GlassBadge key={name} active className="uppercase">{name}</GlassBadge>
                                    ))}
                                </div>
                                {result.overview && (
                                    <GlassText variant="muted" className="text-xs line-clamp-1 mt-1">{result.overview}</GlassText>
                                )}
                            </div>

                            <GlassButton size="sm" disabled={isIdentifying}>
                                Select
                            </GlassButton>
                        </div>
                    ))}
                </div>

                {isIdentifying && (
                    <div className="absolute inset-0 bg-black/60 backdrop-blur-sm flex items-center justify-center z-50 rounded-2xl">
                        <div className="flex flex-col items-center gap-3">
                            <GlassSpinner size={32} />
                            <GlassText>Updating Metadata...</GlassText>
                        </div>
                    </div>
                )}
            </div>
        </GlassModal>
    );
};
