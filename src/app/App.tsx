import { Suspense, lazy } from 'react';
import { BrowserRouter, Routes, Route, Navigate, useLocation } from 'react-router-dom';
import { Titlebar } from '@/shared/ui';
import { Login, AuthProvider, useAuth } from '@/features/auth';
import { Dashboard, MediaDetail, BookSeriesDetail } from '@/features/media';
import { Library } from '@/features/library';
import { Settings } from '@/features/settings';
import { Player, MpvOverlay } from '@/features/player';
import { MusicPlayerProvider, MusicPlayerBar, FullScreenPlayer, AlbumDetail, ArtistDetail, Playlists } from '@/features/music';
import { GalleryDetail, RecycleBin } from '@/features/images';
import { ReadingLists } from '@/features/reading-lists';

// The reader pulls in heavy renderers (pdf.js / epub.js); load it on demand
// so they stay out of the main bundle.
const Reader = lazy(() => import('@/features/reader').then((m) => ({ default: m.Reader })));
import '@/index.css';

const RouteGuard: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { isAuthenticated, isLoading } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-[#0a0a0f] text-white/50">
        <div className="w-8 h-8 border-2 border-current rounded-full animate-spin border-t-transparent" />
      </div>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  return <>{children}</>;
};

function App() {
  // The mpv controls overlay runs in its own transparent window and must
  // render bare (no Titlebar / opaque background) so the video shows through.
  // Loaded as `?mpvOverlay=<id>` on the root so it resolves in dev and in a
  // packaged build (no deep-path SPA fallback needed).
  if (typeof window !== 'undefined') {
    const overlayId = new URLSearchParams(window.location.search).get('mpvOverlay');
    if (overlayId) {
      return <MpvOverlay id={overlayId} />;
    }
  }

  return (
    <BrowserRouter>
      <AuthProvider>
        <MusicPlayerProvider>
        <div className="flex flex-col h-screen w-screen overflow-hidden bg-[#0a0a0f]">
          <Titlebar />
          <div className="flex-1 overflow-hidden relative">
            <Routes>
              <Route path="/login" element={<Login />} />

              {/* Protected Routes */}
              <Route path="/" element={<RouteGuard><Dashboard /></RouteGuard>} />
              <Route path="/libraries/:id" element={<RouteGuard><Library /></RouteGuard>} />
              <Route path="/libraries/:id/trash" element={<RouteGuard><RecycleBin /></RouteGuard>} />
              <Route path="/media/:id" element={<RouteGuard><MediaDetail /></RouteGuard>} />
              <Route path="/series/:seriesId" element={<RouteGuard><MediaDetail /></RouteGuard>} />
              <Route path="/book-series/:seriesId" element={<RouteGuard><BookSeriesDetail /></RouteGuard>} />
              <Route path="/galleries/:id" element={<RouteGuard><GalleryDetail /></RouteGuard>} />
              <Route path="/albums/:id" element={<RouteGuard><AlbumDetail /></RouteGuard>} />
              <Route path="/artists/:id" element={<RouteGuard><ArtistDetail /></RouteGuard>} />
              <Route path="/playlists" element={<RouteGuard><Playlists /></RouteGuard>} />
              <Route path="/playlists/:id" element={<RouteGuard><Playlists /></RouteGuard>} />
              <Route path="/reading-lists" element={<RouteGuard><ReadingLists /></RouteGuard>} />
              <Route path="/reading-lists/:id" element={<RouteGuard><ReadingLists /></RouteGuard>} />
              <Route path="/player/:id" element={<RouteGuard><Player /></RouteGuard>} />
              <Route path="/reader/:id" element={
                <RouteGuard>
                  <Suspense fallback={
                    <div className="h-full w-full flex items-center justify-center bg-[#0a0a0f] text-white/50">
                      <div className="w-8 h-8 border-2 border-current rounded-full animate-spin border-t-transparent" />
                    </div>
                  }>
                    <Reader />
                  </Suspense>
                </RouteGuard>
              } />
              <Route path="/settings" element={<RouteGuard><Settings /></RouteGuard>} />

              {/* Fallback */}
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </div>
          {/* Persistent music player bar (renders only when a track is loaded). */}
          <MusicPlayerBar />
          {/* Full-screen player overlay (renders only when expanded). */}
          <FullScreenPlayer />
        </div>
        </MusicPlayerProvider>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
