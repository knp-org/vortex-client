/**
 * Open a URL in the user's real browser.
 *
 * `window.open` is a no-op inside the Tauri webview (it has no concept of a
 * popup window), so on desktop we hand the URL to the `opener` plugin instead.
 */
export async function openExternal(url: string): Promise<void> {
    const isTauri = typeof window !== 'undefined' && '__TAURI_INTERNALS__' in window;

    if (isTauri) {
        try {
            const { openUrl } = await import('@tauri-apps/plugin-opener');
            await openUrl(url);
            return;
        } catch (err) {
            console.error('[openExternal] failed to open url via Tauri opener:', err);
        }
    }

    window.open(url, '_blank', 'noopener,noreferrer');
}
