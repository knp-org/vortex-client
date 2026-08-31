import React, { useState, useEffect } from 'react';
import { getCurrentWindow } from '@tauri-apps/api/window';
import {
    GlassButton,
    IconTitlebarClose,
    IconTitlebarMaximize,
    IconTitlebarMinimize,
    IconTitlebarUnmaximize
} from '@knp-org/liquid-glass-ui';
import { usePlatform } from '@/shared/hooks/usePlatform';

export const WindowControls: React.FC = () => {
    const { isTauri } = usePlatform();
    const [isMaximized, setIsMaximized] = useState(false);

    const isLinux = typeof window !== 'undefined' && 
        (navigator.platform?.toLowerCase().includes('linux') || 
         navigator.userAgent?.toLowerCase().includes('linux'));

    const appWindow = getCurrentWindow();

    useEffect(() => {
        if (!isTauri) return;

        // Automatically disable decorations on Linux to support custom controls
        if (isLinux) {
            appWindow.setDecorations(false).catch(err => {
                console.error("Failed to disable decorations on Linux", err);
            });
        }

        // Track maximize state
        const checkMaximized = async () => {
            try {
                const max = await appWindow.isMaximized();
                setIsMaximized(max);
            } catch (err) {
                console.error("Failed to check if window is maximized", err);
            }
        };

        checkMaximized();

        // Listen for resizing to keep status in sync
        const unlistenPromise = appWindow.onResized(() => {
            checkMaximized();
        });

        return () => {
            unlistenPromise.then((unlisten) => unlisten());
        };
    }, [isTauri, isLinux, appWindow]);

    if (!isTauri) return null;

    if (isLinux) {
        return (
            <div className="flex items-center space-x-1 z-50">
                {/* Minimize */}
                <GlassButton
                    variant="ghost"
                    shape="square"
                    size="sm"
                    onClick={() => appWindow.minimize()}
                    className="text-gray-400 hover:bg-white/10 hover:text-white transition-all duration-150 cursor-pointer"
                    title="Minimize"
                    aria-label="Minimize window"
                >
                    <IconTitlebarMinimize size={14} glow={false} />
                </GlassButton>

                {/* Maximize / Restore */}
                <GlassButton
                    variant="ghost"
                    shape="square"
                    size="sm"
                    onClick={() => appWindow.toggleMaximize()}
                    className="text-gray-400 hover:bg-white/10 hover:text-white transition-all duration-150 cursor-pointer"
                    title={isMaximized ? "Restore" : "Maximize"}
                    aria-label={isMaximized ? "Restore window" : "Maximize window"}
                >
                    {isMaximized
                        ? <IconTitlebarMaximize size={14} glow={false} />
                        : <IconTitlebarUnmaximize size={14} glow={false} />}
                </GlassButton>

                {/* Close */}
                <GlassButton
                    variant="ghost"
                    shape="square"
                    size="sm"
                    onClick={() => appWindow.close()}
                    className="text-gray-400 hover:bg-red-500 hover:text-white transition-all duration-150 cursor-pointer"
                    title="Close"
                    aria-label="Close window"
                >
                    <IconTitlebarClose size={14} glow={false} />
                </GlassButton>
            </div>
        );
    }

    // Default macOS style traffic lights for other platforms
    return (
        <div className="flex items-center space-x-2 p-2 z-50">
            <GlassButton
                variant="ghost"
                shape="circle"
                size="xs"
                onClick={() => appWindow.minimize()}
                className="w-3 h-3 min-h-0 min-w-0 bg-yellow-400 hover:bg-yellow-300 transition-colors cursor-pointer"
                aria-label="Minimize"
            />
            <GlassButton
                variant="ghost"
                shape="circle"
                size="xs"
                onClick={() => appWindow.toggleMaximize()}
                className="w-3 h-3 min-h-0 min-w-0 bg-green-400 hover:bg-green-300 transition-colors cursor-pointer"
                aria-label="Maximize"
            />
            <GlassButton
                variant="ghost"
                shape="circle"
                size="xs"
                onClick={() => appWindow.close()}
                className="w-3 h-3 min-h-0 min-w-0 bg-red-400 hover:bg-red-300 transition-colors cursor-pointer"
                aria-label="Close"
            />
        </div>
    );
};

