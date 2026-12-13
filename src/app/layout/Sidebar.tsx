import React, { useEffect, useState } from 'react';
import {
    GlassCard,
    GlassHeading,
    IconBookOpen,
    IconFileQuestion,
    IconFilm,
    IconHome,
    IconImage,
    IconListMusic,
    IconMusicNote,
    IconSettings,
    IconTv
} from '@knp-org/liquid-glass-ui';
import { useNavigate, useLocation } from 'react-router-dom';
import { api } from '@/services';

interface LibraryData {
    id: number;
    name: string;
    paths: string[];
    library_type: string;
}

export const Sidebar: React.FC = () => {
    const navigate = useNavigate();
    const location = useLocation();
    const isSettingsActive = location.pathname === '/settings';
    const [libraries, setLibraries] = useState<LibraryData[]>([]);

    useEffect(() => {
        const fetchLibraries = async () => {
            try {
                const data = await api.get<LibraryData[]>('/libraries');
                setLibraries(data);
            } catch (error) {
                console.error("Failed to fetch libraries", error);
            }
        };

        fetchLibraries();

        const handleFocus = () => fetchLibraries();
        window.addEventListener('focus', handleFocus);
        return () => window.removeEventListener('focus', handleFocus);
    }, []);

    const getIconForType = (type: string) => {
        switch (type) {
            case 'movies': return IconFilm;
            case 'tv_shows': return IconTv;
            case 'music': return IconMusicNote;
            case 'music_videos': return IconMusicNote;
            case 'books': return IconBookOpen;
            case 'images': return IconImage;
            default: return IconFileQuestion;
        }
    };

    return (
        <aside className="w-64 flex-shrink-0 flex flex-col pr-6 h-full">
            <GlassCard className="h-full w-full flex flex-col p-4">
                <div className="mb-6 px-2">
                    <GlassHeading as="h2" className="text-xs font-semibold uppercase tracking-wider text-muted">Libraries</GlassHeading>
                </div>

                <nav className="space-y-1 flex-1">
                    {/* Home Link (Always visible or back link) */}
                    <div
                        onClick={() => navigate('/')}
                        className={`flex items-center space-x-3 px-3 py-2.5 rounded-xl transition-all cursor-pointer group text-outline-variant hover:bg-white/10 hover:text-primary font-heading`}
                    >
                        <span className="text-lg group-hover:scale-110 transition-transform duration-200">
                            <IconHome size={20} />
                        </span>
                        <span className="font-bold">Home</span>
                    </div>

                    {libraries.map((lib) => {
                        const Icon = getIconForType(lib.library_type);
                        const isActive = location.pathname === `/libraries/${lib.id}`;
                        return (
                            <div
                                key={lib.id}
                                onClick={() => navigate(`/libraries/${lib.id}`)}
                                className={`flex items-center space-x-3 px-3 py-2.5 rounded-xl transition-all cursor-pointer group ${isActive
                                    ? 'bg-white/10 text-primary shadow-inner border border-white/20'
                                    : 'text-outline-variant hover:bg-white/5 hover:text-primary'
                                    } font-heading`}
                            >
                                <span className="text-lg group-hover:scale-110 transition-transform duration-200">
                                    <Icon size={20} />
                                </span>
                                <span className="font-bold">{lib.name}</span>
                            </div>
                        );
                    })}
                </nav>

                <div className="pt-4 border-t border-white/10 mt-2 space-y-1">
                    <div
                        onClick={() => navigate('/playlists')}
                        className={`flex items-center space-x-3 px-3 py-2.5 rounded-xl transition-colors cursor-pointer ${location.pathname.startsWith('/playlists')
                            ? 'bg-white/10 text-primary border border-white/20 shadow-inner'
                            : 'text-outline-variant hover:bg-white/5 hover:text-primary'
                            } font-heading`}
                    >
                        <span className="text-lg"><IconListMusic size={20} /></span>
                        <span className="font-bold">Playlists</span>
                    </div>
                    <div
                        onClick={() => navigate('/reading-lists')}
                        className={`flex items-center space-x-3 px-3 py-2.5 rounded-xl transition-colors cursor-pointer ${location.pathname.startsWith('/reading-lists')
                            ? 'bg-white/10 text-primary border border-white/20 shadow-inner'
                            : 'text-outline-variant hover:bg-white/5 hover:text-primary'
                            } font-heading`}
                    >
                        <span className="text-lg"><IconBookOpen size={20} /></span>
                        <span className="font-bold">Reading Lists</span>
                    </div>
                    <div
                        onClick={() => navigate('/settings')}
                        className={`flex items-center space-x-3 px-3 py-2.5 rounded-xl transition-colors cursor-pointer ${isSettingsActive
                            ? 'bg-white/10 text-primary border border-white/20 shadow-inner'
                            : 'text-outline-variant hover:bg-white/5 hover:text-primary'
                            } font-heading`}
                    >
                        <span className="text-lg">
                            <IconSettings size={20} />
                        </span>
                        <span className="font-bold">Settings</span>
                    </div>
                </div>
            </GlassCard>
        </aside>
    );
};
