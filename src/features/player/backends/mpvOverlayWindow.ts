import { getCurrentWindow, Window } from '@tauri-apps/api/window';
import { WebviewWindow } from '@tauri-apps/api/webviewWindow';
import { PhysicalPosition, PhysicalSize } from '@tauri-apps/api/dpi';
import { emit, listen } from '@tauri-apps/api/event';

/** Tells the overlay to un-hide its auto-hidden controls. @see MpvOverlay */
export const OVERLAY_WAKE_EVENT = 'mpv-overlay-wake';

/**
 * Aligns the overlay with the *client area* of the main window.
 *
 * mpv is reparented into main's content area (`--wid`), so the overlay has to
 * match that area, not the window frame. `outerPosition()` is the frame origin
 * and includes the titlebar, while `innerSize()` excludes it — mixing the two
 * offset the controls from the video by the decoration height. The overlay is
 * undecorated, so its outer geometry is its inner geometry: feed it main's
 * inner position and inner size.
 *
 * Only the overlay is placed here. mpv's window is an X child of main and
 * tracks its parent's size itself, so pushing a size onto it from here only
 * ever raced that: the size read back over IPC lags the real window state, and
 * a stale write landing *after* mpv has already sized itself correctly pins the
 * video to the pre-resize geometry, leaving dead black margins around it.
 *
 * Idempotent: it compares before it writes, so the reconcile tick can call it
 * unconditionally without generating a configure request every tick.
 */
const syncGeometry = async (main: Window, overlay: WebviewWindow) => {
    try {
        const pos = await main.innerPosition();
        const size = await main.innerSize();
        const at = await overlay.outerPosition();
        const is = await overlay.outerSize();
        if (at.x === pos.x && at.y === pos.y &&
            is.width === size.width && is.height === size.height) return;
        await overlay.setPosition(pos);
        await overlay.setSize(size);
    } catch { /* window went away mid-sync */ }
};

/**
 * Forces a restack above the main window.
 *
 * Clicking the video focuses main, and some WMs then raise it over the overlay.
 * Once buried, the overlay stops receiving `mousemove`, so the controls'
 * auto-hide timer never resets and they can't be summoned back. Setting
 * `alwaysOnTop` to the value it already holds can be a no-op, so toggle it.
 */
const raiseOverlay = async (overlay: WebviewWindow) => {
    try {
        await overlay.setAlwaysOnTop(false);
        await overlay.setAlwaysOnTop(true);
    } catch { /* window went away */ }
};

/**
 * Ties the overlay's presence on screen to Vortex being the active app.
 *
 * The overlay is a full-screen, transparent, always-on-top window. Left mapped
 * while the user is in another application it floats over that application and
 * swallows its clicks, making the desktop unusable. Dropping `alwaysOnTop` is
 * not enough — a full-screen transparent window still intercepts input — so it
 * has to be hidden outright whenever neither Vortex window is focused, and
 * restored when the user comes back.
 *
 * The decision is made against the overlay's *actual* mapped state rather than
 * a remembered one. A cached "last applied" value silently diverges from
 * reality — GTK maps and unmaps the overlay itself when its transient parent is
 * minimized or restored, and any tick that threw left the cache describing a
 * state that was never reached. Once diverged, `want === applied` short-circuits
 * forever and the overlay stays wherever it happens to be: mapped over
 * whatever application the user switched to, swallowing its clicks.
 *
 * Reading the real state is also what keeps `show()` off the hot path: it maps
 * to `gtk_window_present()`, which raises *and focuses*, so calling it on a
 * tick where the overlay is already visible would steal focus back from
 * whatever the user was doing.
 *
 * Geometry is reconciled here too, for the same reason: `onMoved` / `onResized`
 * are not delivered for every WM-driven geometry change (tiling, maximize via
 * keybind, a restore that lands at a new size), and a missed event leaves a
 * full-screen-sized overlay floating over a small main window. `withGeometry`
 * throttles that to a fraction of the ticks — every step here is an IPC
 * round-trip served by the same webview that is rendering the app, so a check
 * that only guards against a dropped event doesn't belong at the tick rate.
 */
const syncOverlayToMain = async (
    main: Window,
    overlay: WebviewWindow,
    withGeometry: boolean,
): Promise<void> => {
    try {
        // Clicking the overlay focuses *it* and unfocuses main, so both windows
        // count as "Vortex is in front".
        const active =
            !(await main.isMinimized()) &&
            ((await main.isFocused()) || (await overlay.isFocused()));
        const visible = await overlay.isVisible();

        if (!active) {
            if (visible) {
                await overlay.setAlwaysOnTop(false);
                await overlay.hide();
            }
            return;
        }

        if (!visible) {
            await overlay.show();
            await raiseOverlay(overlay);
            // The controls auto-hide, so a re-shown overlay would come back
            // blank until the user happened to move the mouse over it. Wake
            // them so returning to the app visibly restores the player.
            await emit(OVERLAY_WAKE_EVENT);
        }
        // Runs whether or not the overlay was just re-shown: restoring from
        // minimized can change the window size without a usable `onResized`
        // (it fires while the window is still 0-sized, or not at all). It
        // no-ops when the two are already aligned.
        if (withGeometry) await syncGeometry(main, overlay);
    } catch {
        /* window went away mid-sync */
    }
};

export const openMpvOverlayWindow = async (
    mediaId: string,
    /** Called when playback ends; `finished` is true only if mpv played to the end. */
    onClosed: (finished: boolean) => void,
): Promise<() => void> => {
    const main = getCurrentWindow();
    // Subscribe before creating the overlay. A broken/very short file can exit
    // as soon as its webview mounts, and Tauri events are not replayed to a
    // listener registered afterward.
    const unClosed = await listen<{ finished?: boolean } | null>('mpv-closed', (event) => {
        onClosed(!!event.payload?.finished);
    });
    let pos: PhysicalPosition | null = null;
    let size: PhysicalSize | null = null;
    try { pos = await main.innerPosition(); } catch { /* ignore */ }
    try { size = await main.innerSize(); } catch { /* ignore */ }

    try {
        const existing = await WebviewWindow.getByLabel('mpv-overlay');
        if (existing) await existing.close();
    } catch { /* ignore */ }

    const overlay = new WebviewWindow('mpv-overlay', {
        url: `index.html?mpvOverlay=${mediaId}`,
        // Transient-for the main window (GTK). This is what makes the desktop
        // shell treat the overlay as part of the main window rather than a
        // second app entry, minimize it alongside its parent, and keep it
        // stacked above it. `skipTaskbar` alone does not achieve any of that:
        // both windows share WM_CLASS "vortex-client", so the dock grouped
        // them as two Vortex windows.
        parent: main,
        // Without a title the shell falls back to Tauri's default, listing the
        // overlay as an untitled "Tauri App".
        title: 'Vortex Player',
        transparent: true,
        decorations: false,
        alwaysOnTop: true,
        skipTaskbar: true,
        focus: true,
        width: size ? size.width : 1280,
        height: size ? size.height : 720,
        x: pos ? pos.x : 0,
        y: pos ? pos.y : 0,
    });

    overlay.once('tauri://created', async () => {
        try {
            await syncGeometry(main, overlay);
            // Re-apply after mapping: GTK ignores several hints set before the
            // window is realized.
            await overlay.setSkipTaskbar(true);
            await overlay.setAlwaysOnTop(true);
            await overlay.setFocus();
        } catch { /* ignore */ }
    });
    overlay.once('tauri://error', (e) => console.error('overlay window error', e));

    const unMoved = await main.onMoved(() => { void syncGeometry(main, overlay); });
    const unResized = await main.onResized(() => { void syncGeometry(main, overlay); });

    // Focus moving between main and the overlay is asynchronous: main reports
    // "unfocused" before the overlay reports "focused", so reacting to the
    // first event alone would briefly lower an overlay the user just clicked.
    // Settle first, then decide.
    //
    // Serialised: a tick can outlast the 700ms interval (each step is an async
    // IPC round-trip), and two overlapping runs both read "not visible" and
    // both call `show()`, or fight over the geometry they are writing.
    let running = false;
    const runSync = async (withGeometry = true) => {
        if (running) return;
        running = true;
        try { await syncOverlayToMain(main, overlay, withGeometry); } finally { running = false; }
    };

    let settle: number | undefined;
    const scheduleSync = () => {
        window.clearTimeout(settle);
        settle = window.setTimeout(() => { void runSync(); }, 60);
    };
    const unMainFocus = await main.onFocusChanged(scheduleSync);
    const unOverlayFocus = await overlay.onFocusChanged(scheduleSync);

    // Minimize/restore and maximize have no dedicated events, and the state a
    // focus event samples can still be mid-transition — restoring from the
    // taskbar reports "focused" while `isMinimized()` is briefly still true.
    // A one-shot decision there hides the overlay for good, since nothing
    // fires again. Reconciling on a timer makes every such race self-healing.
    // Geometry only rides along on every fourth tick (~2.8s): it exists purely
    // as a backstop for a dropped `onMoved`/`onResized`, and its four extra IPC
    // round-trips are not worth paying 1.4 times a second.
    let tick = 0;
    const reconcile = window.setInterval(() => {
        tick += 1;
        void runSync(tick % 4 === 0);
    }, 700);

    return () => {
        window.clearTimeout(settle);
        window.clearInterval(reconcile);
        unMoved();
        unResized();
        unMainFocus();
        unOverlayFocus();
        unClosed();
    };
};

export const closeMpvOverlayWindow = () => {
    WebviewWindow.getByLabel('mpv-overlay').then((w) => {
        if (w) w.close();
    }).catch(() => {});
};
