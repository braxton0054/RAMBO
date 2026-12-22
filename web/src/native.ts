/**
 * True when the shared React app runs inside the Android (Capacitor) or
 * Windows (Tauri) shell instead of a browser.
 */
export function isNativeShell(): boolean {
  if (typeof window === 'undefined') {
    return false;
  }
  const capacitor = (window as unknown as { Capacitor?: { isNativePlatform?: () => boolean } }).Capacitor;
  if (capacitor?.isNativePlatform?.()) {
    return true;
  }
  const { protocol, hostname } = window.location;
  return (
    protocol === 'tauri:' ||
    hostname === 'tauri.localhost' ||
    hostname.endsWith('.tauri.localhost')
  );
}
