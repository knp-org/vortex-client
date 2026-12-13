import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
    IconArrowLeft,
    IconBookOpen,
    IconCheck,
    IconChevronLeft,
    IconChevronRight,
    IconSettings2,
    IconSpinner
} from '@knp-org/liquid-glass-ui';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useReadingListNav, readerPath } from '@/features/reading-lists';
import * as pdfjsLib from 'pdfjs-dist';
import pdfWorkerUrl from 'pdfjs-dist/build/pdf.worker.min.mjs?url';
import ePub from 'epubjs';
import { bookService, type BookInfo } from '@/services';
import type { ReadingMode } from '@/types';
import { READING_MODE_OPTIONS, DEFAULT_READING_MODE } from '@/constants/reading';

pdfjsLib.GlobalWorkerOptions.workerSrc = pdfWorkerUrl;

const isScrollMode = (m: ReadingMode) => m === 'vertical' || m === 'webtoon';
const isHorizontal = (m: ReadingMode) => m === 'horizontal_ltr' || m === 'horizontal_rtl';

/* ------------------------------------------------------------------ */
/* Paged viewer (shared by CBZ image pages and PDF canvas pages)       */
/* ------------------------------------------------------------------ */

interface PagedViewerProps {
    count: number;
    readingMode: ReadingMode;
    initialPage: number;
    onPageChange: (page: number) => void;
    renderPage: (index: number) => React.ReactNode;
}

export interface PagedViewerHandle {
    next: () => void;
    prev: () => void;
}

const PagedViewer = React.forwardRef<PagedViewerHandle, PagedViewerProps>(
    ({ count, readingMode, initialPage, onPageChange, renderPage }, ref) => {
        const containerRef = useRef<HTMLDivElement>(null);
        const pageRefs = useRef<(HTMLDivElement | null)[]>([]);
        const didInitialScroll = useRef(false);
        const [current, setCurrent] = useState(initialPage);

        const goTo = useCallback((index: number, smooth = true) => {
            const clamped = Math.max(0, Math.min(count - 1, index));
            const el = pageRefs.current[clamped];
            if (el) {
                el.scrollIntoView({
                    behavior: smooth ? 'smooth' : 'auto',
                    block: 'center',
                    inline: 'center',
                });
            }
        }, [count]);

        React.useImperativeHandle(ref, () => ({
            next: () => goTo(current + 1),
            prev: () => goTo(current - 1),
        }), [goTo, current]);

        // Track the most-visible page and report it upward.
        useEffect(() => {
            const root = containerRef.current;
            if (!root) return;
            const observer = new IntersectionObserver(
                (entries) => {
                    let best: { index: number; ratio: number } | null = null;
                    for (const e of entries) {
                        if (!e.isIntersecting) continue;
                        const idx = Number((e.target as HTMLElement).dataset.index);
                        if (!best || e.intersectionRatio > best.ratio) {
                            best = { index: idx, ratio: e.intersectionRatio };
                        }
                    }
                    if (best) {
                        setCurrent(best.index);
                        onPageChange(best.index);
                    }
                },
                { root, threshold: [0.25, 0.5, 0.75] },
            );
            pageRefs.current.forEach((el) => el && observer.observe(el));
            return () => observer.disconnect();
        }, [count, onPageChange]);

        // Jump to the restored page once the pages are laid out.
        useEffect(() => {
            if (didInitialScroll.current || count === 0) return;
            didInitialScroll.current = true;
            if (initialPage > 0) {
                requestAnimationFrame(() => goTo(initialPage, false));
            }
        }, [count, initialPage, goTo]);

        const containerClass = isScrollMode(readingMode)
            ? `flex flex-col items-center overflow-y-auto h-full w-full ${readingMode === 'webtoon' ? 'gap-0' : 'gap-4 py-4'}`
            : 'flex flex-row overflow-x-auto h-full w-full snap-x snap-mandatory';

        return (
            <div
                ref={containerRef}
                dir={readingMode === 'horizontal_rtl' ? 'rtl' : 'ltr'}
                className={`${containerClass} reader-scroll`}
            >
                {Array.from({ length: count }, (_, i) => (
                    <div
                        key={i}
                        data-index={i}
                        ref={(el) => { pageRefs.current[i] = el; }}
                        className={
                            isScrollMode(readingMode)
                                ? `w-full max-w-3xl shrink-0 ${readingMode === 'webtoon' ? '' : ''}`
                                : 'h-full min-w-full shrink-0 snap-center flex items-center justify-center'
                        }
                    >
                        {renderPage(i)}
                    </div>
                ))}
            </div>
        );
    },
);
PagedViewer.displayName = 'PagedViewer';

/* ------------------------------------------------------------------ */
/* PDF page — lazily rendered to a canvas when scrolled into view      */
/* ------------------------------------------------------------------ */

const PdfPage: React.FC<{ doc: pdfjsLib.PDFDocumentProxy; index: number; mode: ReadingMode }> = ({ doc, index, mode }) => {
    const canvasRef = useRef<HTMLCanvasElement>(null);
    const renderedRef = useRef(false);

    useEffect(() => {
        const canvas = canvasRef.current;
        if (!canvas) return;

        const render = async () => {
            if (renderedRef.current) return;
            renderedRef.current = true;
            const page = await doc.getPage(index + 1);
            const base = page.getViewport({ scale: 1 });
            const targetWidth = Math.min(1000, base.width * 2);
            const scale = (targetWidth / base.width) * (window.devicePixelRatio || 1);
            const viewport = page.getViewport({ scale });
            const ctx = canvas.getContext('2d');
            if (!ctx) return;
            canvas.width = viewport.width;
            canvas.height = viewport.height;
            canvas.style.width = '100%';
            canvas.style.maxWidth = `${targetWidth / (window.devicePixelRatio || 1)}px`;
            canvas.style.height = 'auto';
            await page.render({ canvasContext: ctx, viewport, canvas }).promise;
        };

        const observer = new IntersectionObserver(
            (entries) => {
                if (entries.some((e) => e.isIntersecting)) {
                    render();
                    observer.disconnect();
                }
            },
            { rootMargin: '400px' },
        );
        observer.observe(canvas);
        return () => observer.disconnect();
    }, [doc, index]);

    return (
        <canvas
            ref={canvasRef}
            className={`bg-white block mx-auto ${isHorizontal(mode) ? 'max-h-full w-auto object-contain' : 'w-full'}`}
            style={{ aspectRatio: '0.7' }}
        />
    );
};

/* ------------------------------------------------------------------ */
/* EPUB viewer — reflowable, rendered by epub.js                       */
/* ------------------------------------------------------------------ */

const EpubViewer: React.FC<{
    id: string;
    readingMode: ReadingMode;
    initialPercent: number;
    /** Exact resume point (CFI); preferred over `initialPercent` when present. */
    initialCfi: string | null;
    onProgress: (percent: number, cfi?: string) => void;
    navRef: React.MutableRefObject<{ next: () => void; prev: () => void } | null>;
}> = ({ id, readingMode, initialPercent, initialCfi, onProgress, navRef }) => {
    // The latest CFI, so re-creating the rendition (reading-mode change) keeps
    // the reader where it is instead of jumping back to the opening position.
    const cfiRef = useRef<string | null>(initialCfi);

    const hostRef = useRef<HTMLDivElement>(null);

    useEffect(() => {
        const host = hostRef.current;
        if (!host) return;
        host.innerHTML = '';

        const book: any = ePub(bookService.fileUrl(id));
        const flow = isScrollMode(readingMode) ? 'scrolled-doc' : 'paginated';
        const rendition = book.renderTo(host, {
            width: '100%',
            height: '100%',
            flow,
            manager: isScrollMode(readingMode) ? 'continuous' : 'default',
            spread: isHorizontal(readingMode) ? 'auto' : 'none',
        });

        navRef.current = {
            next: () => rendition.next(),
            prev: () => rendition.prev(),
        };

        let displayed = false;
        book.ready
            .then(() => book.locations.generate(1200))
            .then(() => {
                const target = cfiRef.current
                    ?? (initialPercent > 0 ? book.locations.cfiFromPercentage(initialPercent / 100) : undefined);
                // A stale CFI (e.g. the file was replaced) must not strand the reader.
                return rendition.display(target).catch(() => rendition.display());
            })
            .then(() => { displayed = true; })
            .catch((e: unknown) => console.error('EPUB load failed', e));

        rendition.on('relocated', (location: any) => {
            if (!displayed) return;
            const pct = location?.start?.percentage;
            const cfi: string | undefined = location?.start?.cfi;
            if (cfi) cfiRef.current = cfi;
            if (typeof pct === 'number') onProgress(Math.round(pct * 100), cfi);
        });

        return () => {
            navRef.current = null;
            try { rendition.destroy(); book.destroy(); } catch { /* noop */ }
        };
        // Re-create the rendition when the layout-affecting reading mode changes.
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [id, readingMode]);

    return <div ref={hostRef} className="h-full w-full bg-white" />;
};

/* ------------------------------------------------------------------ */
/* Main reader page                                                    */
/* ------------------------------------------------------------------ */

/** Remounts the reader per book so moving through a reading list starts fresh. */
export const Reader: React.FC = () => {
    const { id } = useParams<{ id: string }>();
    return <ReaderView key={id} />;
};

const ReaderView: React.FC = () => {
    const { id } = useParams<{ id: string }>();
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const listId = Number(searchParams.get('list')) || undefined;
    const listNav = useReadingListNav(listId, id ? Number(id) : undefined);

    const [info, setInfo] = useState<BookInfo | null>(null);
    const [error, setError] = useState<string | null>(null);
    const [readingMode, setReadingMode] = useState<ReadingMode>(DEFAULT_READING_MODE);
    const [pdfDoc, setPdfDoc] = useState<pdfjsLib.PDFDocumentProxy | null>(null);
    const [pageCount, setPageCount] = useState(0);
    const [initialPage, setInitialPage] = useState(0);
    const [initialCfi, setInitialCfi] = useState<string | null>(null);
    const [currentPage, setCurrentPage] = useState(0);
    const [menuOpen, setMenuOpen] = useState(false);

    const pagedRef = useRef<PagedViewerHandle>(null);
    const epubNavRef = useRef<{ next: () => void; prev: () => void } | null>(null);
    const lastSaved = useRef<string>('');

    // Load book info + restore progress.
    useEffect(() => {
        if (!id) return;
        let cancelled = false;
        (async () => {
            try {
                // `info` carries this user's resume point (page / percent + EPUB CFI).
                const bookInfo = await bookService.info(id);
                if (cancelled) return;
                setInfo(bookInfo);
                setReadingMode(bookInfo.reading_mode ?? DEFAULT_READING_MODE);
                setInitialPage(bookInfo.position || 0);
                setInitialCfi(bookInfo.location ?? null);
                setCurrentPage(bookInfo.position || 0);
                if (bookInfo.format === 'cbz' && bookInfo.page_count) {
                    setPageCount(bookInfo.page_count);
                }
            } catch (e) {
                if (!cancelled) setError(e instanceof Error ? e.message : 'Failed to load book');
            }
        })();
        return () => { cancelled = true; };
    }, [id]);

    // Load the PDF document for PDF books.
    useEffect(() => {
        if (!id || info?.format !== 'pdf') return;
        let cancelled = false;
        const task = pdfjsLib.getDocument({ url: bookService.fileUrl(id) });
        task.promise
            .then((doc) => {
                if (cancelled) return;
                setPdfDoc(doc);
                setPageCount(doc.numPages);
            })
            .catch((e) => { if (!cancelled) setError(`Failed to load PDF: ${e?.message ?? e}`); });
        return () => { cancelled = true; task.destroy(); };
    }, [id, info?.format]);

    // Persist reading position: page index for CBZ/PDF; percent plus the exact
    // CFI for EPUB, so "Continue Reading" lands on the same spot. Saves are
    // debounced while paging and flushed when leaving or hiding the reader.
    const pendingSave = useRef<{ page: number; cfi?: string } | null>(null);
    const saveTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

    const flushProgress = useCallback(() => {
        if (saveTimer.current) { clearTimeout(saveTimer.current); saveTimer.current = null; }
        const pending = pendingSave.current;
        pendingSave.current = null;
        if (!id || !pending) return;
        const key = `${pending.page}|${pending.cfi ?? ''}`;
        if (key === lastSaved.current) return;
        lastSaved.current = key;
        const total = info?.format === 'epub' ? 100 : (pageCount || 0);
        bookService.saveProgress(id, pending.page, total, pending.cfi).catch(() => { /* best effort */ });
    }, [id, info?.format, pageCount]);

    const saveProgress = useCallback((page: number, cfi?: string) => {
        pendingSave.current = { page, cfi };
        if (saveTimer.current) clearTimeout(saveTimer.current);
        saveTimer.current = setTimeout(flushProgress, 1500);
    }, [flushProgress]);

    // Flush the last position when the tab is hidden or the reader closes.
    useEffect(() => {
        const onHide = () => { if (document.visibilityState === 'hidden') flushProgress(); };
        document.addEventListener('visibilitychange', onHide);
        return () => {
            document.removeEventListener('visibilitychange', onHide);
            flushProgress();
        };
    }, [flushProgress]);

    const handlePageChange = useCallback((page: number, cfi?: string) => {
        setCurrentPage(page);
        saveProgress(page, cfi);
    }, [saveProgress]);

    // Change + persist the reading mode.
    const changeReadingMode = useCallback((mode: ReadingMode) => {
        setReadingMode(mode);
        setMenuOpen(false);
        if (id) bookService.setReadingMode(id, mode).catch(console.error);
    }, [id]);

    // Reading-list hand-off: on the last page, "next" opens the list's next item.
    // `replace` keeps Back pointing at the list rather than every chapter read.
    const atEnd = info?.format === 'epub' ? currentPage >= 99 : pageCount > 0 && currentPage >= pageCount - 1;
    const openEntry = useCallback((itemId: number) => {
        flushProgress();
        navigate(readerPath(itemId, listId), { replace: true });
    }, [flushProgress, navigate, listId]);
    const advanceRef = useRef<(() => void) | null>(null);
    advanceRef.current = atEnd && listNav.next ? () => openEntry(listNav.next!.item_id) : null;

    // Keyboard navigation: page turn + escape.
    useEffect(() => {
        const onKey = (e: KeyboardEvent) => {
            if (e.key === 'Escape') { navigate(-1); return; }
            const next = ['ArrowRight', 'ArrowDown', 'PageDown', ' '];
            const prev = ['ArrowLeft', 'ArrowUp', 'PageUp'];
            if (next.includes(e.key)) {
                e.preventDefault();
                if (advanceRef.current) { advanceRef.current(); return; }
                pagedRef.current?.next();
                epubNavRef.current?.next();
            } else if (prev.includes(e.key)) {
                e.preventDefault();
                pagedRef.current?.prev();
                epubNavRef.current?.prev();
            }
        };
        window.addEventListener('keydown', onKey);
        return () => window.removeEventListener('keydown', onKey);
    }, [navigate]);

    if (error) {
        return (
            <div className="h-full w-full flex flex-col items-center justify-center gap-4 bg-background text-primary">
                <p className="text-error font-body">{error}</p>
                <button onClick={() => navigate(-1)} className="px-4 py-2 rounded-lg bg-white/10 hover:bg-white/20 font-label">Go Back</button>
            </div>
        );
    }

    if (!info) {
        return (
            <div className="h-full w-full flex items-center justify-center bg-background text-outline-variant">
                <IconSpinner className="animate-spin" size={28} />
            </div>
        );
    }

    return (
        <div className="h-full w-full flex flex-col bg-background">
            {/* Toolbar */}
            <div className="flex items-center justify-between px-4 py-2 bg-surface/80 backdrop-blur-surface border-b border-outline text-primary shadow-[0_0_20px_rgba(255,255,255,0.05)] z-30">
                <div className="flex items-center gap-3 min-w-0">
                    <button onClick={() => navigate(-1)} className="p-2 rounded-full hover:bg-white/10" title="Back">
                        <IconArrowLeft size={20} />
                    </button>
                    <IconBookOpen size={18} className="text-primary shrink-0" />
                    <span className="truncate text-sm font-heading">{info.title ?? 'Reading'}</span>
                </div>

                <div className="flex items-center gap-4">
                    {listNav.position && (
                        <div className="flex items-center gap-1">
                            <button
                                onClick={() => listNav.prev && openEntry(listNav.prev.item_id)}
                                disabled={!listNav.prev}
                                className="p-2 rounded-full hover:bg-white/10 disabled:opacity-30 disabled:hover:bg-transparent"
                                title="Previous in reading list"
                            >
                                <IconChevronLeft size={18} />
                            </button>
                            <span className="text-xs text-outline-variant tabular-nums font-label truncate max-w-40" title={listNav.listName}>
                                {listNav.listName} · {listNav.position.index + 1}/{listNav.position.count}
                            </span>
                            <button
                                onClick={() => listNav.next && openEntry(listNav.next.item_id)}
                                disabled={!listNav.next}
                                className="p-2 rounded-full hover:bg-white/10 disabled:opacity-30 disabled:hover:bg-transparent"
                                title="Next in reading list"
                            >
                                <IconChevronRight size={18} />
                            </button>
                        </div>
                    )}
                    {info.format !== 'epub' && pageCount > 0 && (
                        <span className="text-xs text-outline-variant tabular-nums font-label">
                            {currentPage + 1} / {pageCount}
                        </span>
                    )}
                    <div className="relative">
                        <button onClick={() => setMenuOpen((o) => !o)} className="p-2 rounded-full hover:bg-white/10" title="Reading mode">
                            <IconSettings2 size={18} />
                        </button>
                        {menuOpen && (
                            <div className="absolute top-full right-0 mt-2 w-52 bg-black/90 backdrop-blur-glass border border-outline rounded-xl overflow-hidden shadow-[0_0_20px_rgba(255,255,255,0.1)] z-40">
                                {READING_MODE_OPTIONS.map((opt) => (
                                    <button
                                        key={opt.id}
                                        onClick={() => changeReadingMode(opt.id)}
                                        className={`w-full text-left px-4 py-2.5 text-sm flex items-center justify-between hover:bg-white/5 font-label ${readingMode === opt.id ? 'text-primary bg-white/10' : 'text-outline-variant'}`}
                                    >
                                        <span>{opt.label}</span>
                                        {readingMode === opt.id && <IconCheck size={15} />}
                                    </button>
                                ))}
                            </div>
                        )}
                    </div>
                </div>
            </div>

            {/* Content */}
            <div className="flex-1 min-h-0 relative">
                {info.format === 'cbz' && pageCount > 0 && (
                    <PagedViewer
                        ref={pagedRef}
                        count={pageCount}
                        readingMode={readingMode}
                        initialPage={initialPage}
                        onPageChange={handlePageChange}
                        renderPage={(i) => (
                            <img
                                src={bookService.pageUrl(id!, i)}
                                alt={`Page ${i + 1}`}
                                loading="lazy"
                                className={isHorizontal(readingMode) ? 'max-h-full w-auto object-contain mx-auto' : 'w-full block'}
                            />
                        )}
                    />
                )}

                {info.format === 'pdf' && (
                    pdfDoc && pageCount > 0 ? (
                        <PagedViewer
                            ref={pagedRef}
                            count={pageCount}
                            readingMode={readingMode}
                            initialPage={initialPage}
                            onPageChange={handlePageChange}
                            renderPage={(i) => <PdfPage doc={pdfDoc} index={i} mode={readingMode} />}
                        />
                    ) : (
                        <div className="h-full flex items-center justify-center text-white/50">
                            <IconSpinner className="animate-spin" size={26} />
                        </div>
                    )
                )}

                {info.format === 'epub' && id && (
                    <EpubViewer
                        id={id}
                        readingMode={readingMode}
                        initialPercent={initialPage}
                        initialCfi={initialCfi}
                        onProgress={handlePageChange}
                        navRef={epubNavRef}
                    />
                )}

                {atEnd && listNav.next && (
                    <button
                        onClick={() => openEntry(listNav.next!.item_id)}
                        className="absolute bottom-6 right-6 z-30 flex items-center gap-3 pl-5 pr-4 py-3 rounded-full bg-black/80 backdrop-blur-glass border border-outline text-primary shadow-[0_0_20px_rgba(255,255,255,0.1)] hover:bg-black/90 font-label"
                    >
                        <span className="flex flex-col items-start leading-tight">
                            <span className="text-[10px] uppercase tracking-wider text-outline-variant">Up next</span>
                            <span className="text-sm max-w-56 truncate">
                                {[listNav.next.series_name, listNav.next.title].filter(Boolean).join(' · ') || 'Next item'}
                            </span>
                        </span>
                        <IconChevronRight size={18} />
                    </button>
                )}
            </div>
        </div>
    );
};
