# Full ProCraft Android fork

The product target is the full application under android/app. Pocket is not the release target. Keep native Compose UI, Rust/wgpu, 3D painting, file compatibility, bundled plugins and plugin API intact.

## Milestone

- Shared brush fallback and GPU mask fixes are ported from the previously tested brush branch. A missing source can only be approximated; verify with the original problematic brush files.
- Native gallery retains stacks and drag/drop. The Browse artwork dialog adds search across names, stack names and tags, persistent favorites, and sorting; native gallery order is unchanged. Recently Deleted moves whole projects/stacks to an app-private sibling directory and restores them to the root without overwriting other projects.
- Full app debug ARM64 CI uses :app:assembleDebug, unit tests and lint; validates package ID io.github.artcraftandroid.procraft.debug, signature, native library and ABI, and publishes APK plus checksums. It is a separately installed preview, not an upgrade of upstream.
- Ported the Pocket vault cipher, Android authentication-bound key, native authentication helper, archive store and software-key tests to the full application. They are not yet wired into the full gallery: no private artwork can be created from this port until integration is verified.

## Remaining work / release gates

- Audit gallery plugin commands, widgets, recovery scans, external folder sync, share/export caches, Android task snapshots and open artwork autosave. Private entries must never enter the public gallery or plugin-visible lists. Do not grant plugin access to vault files. Existing outside exports cannot be made private retroactively.
- Integrate authenticated archive and restore UI only after a threat-model review. Test fingerprint and device credentials on physical Android 11+, background lock, crash recovery, interrupted moves, lost keys, low storage and backup/restore. Never advertise a cosmetic lock as encryption. Independent passphrase, portable encrypted backups and editing within the encrypted vault are not implemented.
- Nested folders require a compatible storage model; current native stacks do not nest. Preserve project identity, recovery and order. Custom covers and responsive phone canvas panels require device/layout QA.
- Profile GPU latency, frame times and memory before claiming performance improvements. Confirm brush rendering on actual Xiaomi hardware and test 3D material channels, model import/export and existing plugins. Do not remove professional tools or introduce proprietary assets/code.
- New plugin extensions should use existing WASM SDK; no new plugin architecture. No third-party network access without user opt-in.

No main branch merge or production release before successful build and review.
