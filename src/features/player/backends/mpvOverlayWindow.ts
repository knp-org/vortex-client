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
 */
const syncGeometry = async (main: Window, overlay: WebviewWindow) => {
    try {
        await overlay.setPosition(await main.innerPosition());
        await overlay.setSize(await main.innerSize());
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

type OverlayState = 'shown' | 'hidden';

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
 * Returns the state it applied, or `null` if nothing changed. Acting only on
 * transitions matters: `show()` maps to `gtk_window_present()`, which raises
 * *and focuses*. Calling it every tick stole focus back from whatever the user
 * was doing.
 */
const syncOverlayToMain = async (
    main: Window,
    overlay: WebviewWindow,
    applied: OverlayState | null,
): Promise<OverlayState | null> => {
    try {
        // Clicking the overlay focuses *it* and unfocuses main, so both windows
        // count as "Vortex is in front".
        const active =
            !(await main.isMinimized()) &&
            ((await main.isFocused()) || (await overlay.isFocused()));
        const want: OverlayState = active ? 'shown' : 'hidden';
        if (want === applied) return null;

        if (want === 'hidden') {
            await overlay.setAlwaysOnTop(false);
            await overlay.hide();
        } else {
            await overlay.show();
            await raiseOverlay(overlay);
            // The controls auto-hide, so a re-shown overlay would come back
            // blank until the user happened to move the mouse over it. Wake
            // them so returning to the app visibly restores the player.
            await emit(OVERLAY_WAKE_EVENT);
        }
        return want;
    } catch {
        return null; /* window went away mid-sync */
    }
};

export const openMpvOverlayWindow = async (
    mediaId: string,
    onClosed: () => void,
): Promise<() => void> => {
    const main = getCurrentWindow();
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
    let applied: OverlayState | null = 'shown';
    const runSync = async () => {
        const result = await syncOverlayToMain(main, overlay, applied);
        if (result) applied = result;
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
    const reconcile = window.setInterval(() => { void runSync(); }, 700);

    const unClosed = await listen('mpv-closed', () => {
        onClosed();
    });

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
