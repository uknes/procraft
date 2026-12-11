# Gallery 2.0: organization and privacy

## Implemented in this branch

Pocket retains the shared Rust artwork store and uses the existing Pocket theme, icons, grid and gallery controls. Native stacks are no longer flattened on the phone. Users can open and rename stacks, bulk move artwork, create stacks from selected root artworks, set a cover, search across artwork names and tags, mark favorites, sort by name/size/modified time, and restore projects from Recently Deleted. Deleted projects are moved to an app-private sibling store and restored to the root gallery; permanent deletion requires a separate confirmation.

Private Vault uses Android's system BiometricPrompt with strong biometrics or device credentials on Android 11+. The app never reads device passwords or fingerprint data. The authentication-bound Android Keystore AES-256 key is local to the installation. The complete project directory (including thumbnails, layer data, previous saves and time-lapse files located within it) is ZIP-streamed through authenticated AES-GCM records. Names are encrypted separately. The encrypted archive is verified and synced before moving the original out of the normal gallery. Interrupted cleanup keeps a redundant recoverable copy and requires an authenticated retry. Restore decrypts into isolated staging, validates archive paths/limits and publishes a complete project before deleting its encrypted copy. The vault screen uses FLAG_SECURE and clears names when backgrounded. Restoring explicitly makes a project public again.

## Limitations and safety gates

- Preview implementation, not yet a production-grade vault. Do not put irreplaceable artwork in it without a separate backup. Android Keystore keys may be lost if the app is uninstalled, the device is reset or its credential configuration changes.
- Vault archives are device-bound; independent vault passphrases and portable encrypted backup/export/import remain pending. Earlier exported or externally shared copies are not affected. Flash deletion is not forensic erasure.
- Private in-place editing, encrypted autosave, private thumbnails, folder-wide vault locking, nested folders and direct drag-and-drop are separate tasks. Existing Rust stacks intentionally do not nest; do not create nested filesystem stacks until recovery and serialization understand them. A future virtual folder model must preserve compatibility and stable project identity.
- Recently Deleted has manual restore/permanent delete, no automatic expiry. Tags and favorites are app-local metadata; vault restoration currently returns a fresh project directory in the public gallery.
- Device authentication is time-limited. Large archives may require re-authentication or fail safely rather than delete an unverified original.
- Test real Android 11+ fingerprint and PIN-only devices, foreground/background transitions, key invalidation, app restarts, interrupted encryption and restore, full disk, corrupt archives, large artwork, screenshot/recent task protection and data-loss recovery before merging or release. JVM tests cover codec integrity and archive move/restore with a software key; they do not validate Android Keystore or biometric hardware. Test on disposable projects first.
- Validate compact phone layout, keyboard behavior, touch targets, stack cover after moving art, search and bulk actions in dark and light themes.
- CI must build the isolated Pocket debug APK and run unit tests and lint. No production deployment or upstream changes.
