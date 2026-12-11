# Android quality roadmap

This fork builds on ProCraft's Rust/wgpu core and native Android interfaces. Preserve upstream licensing and compatibility. Use publicly documented behavior and independently written implementations for feature parity; do not copy proprietary code, artwork or bundled brushes.

## Brush compatibility (P0)

- Reproduce user-reported square stamps with the original brush or brushset, app version, stroke size, preview and canvas output.
- Distinguish missing stock references from embedded image decoding, inverted alpha, texture blend modes and GPU sampling. Do not guess that every square is wrong: preserve intentional square/pixel tips.
- First changes: prefer a textured disc for unmeasured unknown grainy-square references; prevent texture rules from generating coverage where the brush mask is zero.
- Add licensed or synthetic fixtures for .brush/.brushset, ABR, Krita, GIMP and Clip Studio. Verify native preview, live paint, final composite, export/reimport and dual brushes.
- Show missing-source diagnostics and offer manual shape replacement; never present an approximate fallback as exact compatibility.

## GPU (P1)

Measure before optimizing on actual Android hardware: input-to-visible latency, p50/p95 frame times, GPU memory, peak RAM, thermal throttling, undo latency and large-canvas stability. Use 2048 and 4096 canvases with 1/10/30 layers, fine textured ink, large wet brushes, smudge and 3D painting. Compare identical workloads and image output before and after each change. Profile stamp batching, texture mip selection, pipeline creation, dirty regions and upload/readback stalls. Use software Vulkan in CI for correctness, not mobile performance claims.

## Pocket interface (P1)

Keep the tablet UI intact. Pocket now uses lazy brush rows and working case-insensitive set search. Verify small portrait and landscape screens, keyboard/navigation insets, empty search results, selection and preview refresh after edits. Add brush favorites, import diagnostics and adjustable touch controls after device testing. Keep native rendering and shared core.

## 3D painting (P1/P2)

Procreate publicly documents painting UV-mapped OBJ/USDZ models rather than building or sculpting meshes from scratch. Reference:
- https://help.procreate.com/procreate/handbook/3d-painting/import
- https://help.procreate.com/procreate/handbook/3d-painting/layers
- https://help.procreate.com/procreate/handbook/actions/3d
- https://help.procreate.com/articles/Z0mATv-3d-painting

The existing shared core (crates/core/src/scene3d.rs) already exposes model import, texture sets, channel selection, material map replacement, flat view, orbit, environment lighting, paint-through and multiple model exports including GLB, OBJ and USDZ. Reuse those APIs rather than making a second engine. Audit tablet model UI and Pocket file import before adding Pocket model controls.

Acceptance sequence:
1. Import a synthetic UV-mapped OBJ and USDZ; report unsupported or missing UVs without corrupting gallery.
2. Paint color, metallic and roughness independently with brush/erase/undo; preserve normal maps and unaffected materials.
3. Verify UV seams, multiple texture sets, visibility/locking, camera orbit and flat texture view.
4. Add Pocket-friendly material/layer controls and lighting studio; test gestures on real device.
5. Verify texture and model exports reopen in a compatible viewer, and export turntable previews.
6. Profile 1K/2K/4K textures and memory under repeated edits. Mesh modeling/sculpting is a distinct feature, not required for painting parity.

## Release gate

All changes go through a fork branch and review; no upstream PR or overwrite of existing installations. Run cargo fmt, targeted Rust tests, software Vulkan tests, Pocket Android lint/tests and an ARM64 preview build. Require real-device screenshots and brush samples before claiming parity or shipping a release. Retain copyright notices and attribution.
