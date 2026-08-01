import React, { useState, useEffect, useRef } from 'react';
import {
    GlassCard,
    GlassDivider,
    GlassSearch,
    GlassSpinner,
    GlassText,
    IconFilm,
    IconLogOut,
    IconSettings,
    IconTv
} from '@knp-org/liquid-glass-ui';
import { useNavigate } from 'react-router-dom';
import { Logo } from '@/shared/ui/Logo';
import { useAuth } from '@/features/auth';
import { resolveImageUrl, api } from '@/services';

interface SearchResult {
    id: number;
    title: string;
    series_name: string | null;
    media_type: string;
    poster_url: string | null;
    stream_url?: string;
    year: number | null;
}

export const Header: React.FC = () => {
    const navigate = useNavigate();
    const { user, logout } = useAuth();

    const [searchQuery, setSearchQuery] = useState('');
    const [searchResults, setSearchResults] = useState<SearchResult[]>([]);
    const [isSearchOpen, setIsSearchOpen] = useState(false);
    const [isLoading, setIsLoading] = useState(false);
    const [isDropdownOpen, setIsDropdownOpen] = useState(false);
    const searchRef = useRef<HTMLDivElement>(null);
    const profileRef = useRef<HTMLDivElement>(null);
    const inputRef = useRef<HTMLInputElement>(null);

    // Debounced search
    useEffect(() => {
        if (!searchQuery.trim()) {
            setSearchResults([]);
            return;
        }

        const timer = setTimeout(async () => {
            setIsLoading(true);
            try {
                const data = await api.get<SearchResult[]>(`/library/search?query=${encodeURIComponent(searchQuery)}`);
                setSearchResults(data.slice(0, 8)); // Limit to 8 results
            } catch (error) {
                console.error('Search failed:', error);
            } finally {
                setIsLoading(false);
            }
        }, 300);

        return () => clearTimeout(timer);
    }, [searchQuery]);

    // Close dropdown on outside click
    useEffect(() => {
        const handleClickOutside = (event: MouseEvent) => {
            if (searchRef.current && !searchRef.current.contains(event.target as Node)) {
                setIsSearchOpen(false);
            }
            if (profileRef.current && !profileRef.current.contains(event.target as Node)) {
                setIsDropdownOpen(false);
            }
        };
        document.addEventListener('mousedown', handleClickOutside);
        return () => document.removeEventListener('mousedown', handleClickOutside);
    }, []);

    const handleResultClick = (result: SearchResult) => {
        setIsSearchOpen(false);
        setSearchQuery('');
        navigate(`/media/${result.id}`);
    };

    return (
        <GlassCard className="h-16 w-full max-w-6xl px-6 py-0 flex items-center justify-between rounded-2xl text-primary z-50">
            {/* Left: Logo */}
            <div className="flex items-center space-x-2.5 cursor-pointer group" onClick={() => navigate('/')}>
                <Logo size={28} className="group-hover:scale-105 transition-transform duration-300 drop-shadow-[0_0_5px_rgba(255,255,255,0.5)]" />
                <span className="text-xl font-bold font-heading tracking-tight text-primary">
                    Vortex
                </span>
            </div>

            {/* Center: Search Bar */}
            <div
                ref={searchRef}
                className="absolute left-1/2 -translate-x-1/2 w-full max-w-[320px]"
            >
                <div className="relative">
                    <GlassSearch
                        ref={inputRef}
                        placeholder="Search movies, shows..."
                        value={searchQuery}
                        onChange={(e) => setSearchQuery(e.target.value)}
                        onFocus={() => setIsSearchOpen(true)}
                    />

                    {/* Dropdown Results */}
                    {isSearchOpen && (searchQuery.trim() || isLoading) && (
                        <GlassCard className="absolute top-full left-0 right-0 mt-2 p-0 rounded-xl overflow-hidden z-50 max-h-[400px] overflow-y-auto">
                            {isLoading ? (
                                <div className="p-4 flex justify-center">
                                    <GlassSpinner size={20} />
                                </div>
                            ) : searchResults.length > 0 ? (
                                searchResults.map((result) => (
                                    <button
                                        key={result.id}
                                        onClick={() => handleResultClick(result)}
                                        className="w-full flex items-center gap-3 p-3 hover:bg-white/5 transition-colors text-left"
                                    >
                                        {/* Poster */}
                                        <div className="w-10 h-14 rounded bg-surface/50 border border-outline overflow-hidden flex-shrink-0">
                                            {result.poster_url ? (
                                                <img src={resolveImageUrl(result.poster_url)} alt="" className="w-full h-full object-cover" />
                                            ) : (
                                                <div className="w-full h-full flex items-center justify-center text-gray-600">
                                                    {result.media_type === 'series' ? <IconTv size={16} /> : <IconFilm size={16} />}
                                                </div>
                                            )}
                                        </div>
                                        {/* Info */}
                                        <div className="flex-1 min-w-0">
                                            <div className="text-sm text-gray-200 truncate font-medium">
                                                {result.title || result.series_name}
                                            </div>
                                            <div className="text-xs text-gray-500 flex items-center gap-2">
                                                <span className="capitalize">{result.media_type}</span>
                                                {result.year && <span>• {result.year}</span>}
                                            </div>
                                        </div>
                                    </button>
                                ))
                            ) : searchQuery.trim() ? (
                                <GlassText variant="muted" className="p-4 text-center text-sm">
                                    No results found
                                </GlassText>
                            ) : null}
                        </GlassCard>
                    )}
                </div>
            </div>

            {/* Right: User Profile & Controls */}
            <div className="flex items-center space-x-4">
                {/* User Profile Hook */}
                <div className="relative" ref={profileRef}>
                    <div
                        className="flex items-center space-x-3 bg-black/40 hover:bg-black/60 px-3 py-1.5 rounded-full transition-colors cursor-pointer border border-outline select-none shadow-inner"
                        onClick={() => setIsDropdownOpen(!isDropdownOpen)}
                    >
                        <div className="w-8 h-8 rounded-full bg-primary flex items-center justify-center text-xs font-bold text-on-primary shadow-[0_0_10px_rgba(255,255,255,0.3)]">
                            {user?.username?.charAt(0).toUpperCase() || 'U'}
                        </div>
                        <span className="text-sm font-medium text-primary hidden md:block font-heading">{user?.username || 'Guest'}</span>
                    </div>

                    {/* Dropdown Menu */}
                    {isDropdownOpen && (
                        <GlassCard className="absolute top-full right-0 mt-3 w-48 p-0 rounded-xl overflow-hidden py-1">
                            <button
                                onClick={() => {
                                    navigate('/settings', { state: { tab: 'account' } });
                                    setIsDropdownOpen(false);
                                }}
                                className="w-full flex items-center gap-3 px-4 py-3 text-sm text-primary hover:bg-white/10 transition-colors font-label"
                            >
                                <IconSettings size={16} />
                                Account Settings
                            </button>
                            <GlassDivider />
                            <button
                                onClick={() => {
                                    logout();
                                    setIsDropdownOpen(false);
                                }}
                                className="w-full flex items-center gap-3 px-4 py-3 text-sm text-red-400 hover:bg-red-500/10 transition-colors font-label"
                            >
                                <IconLogOut size={16} />
                                Sign Out
                            </button>
                        </GlassCard>
                    )}
                </div>

            </div>
        </GlassCard>
    );
};
