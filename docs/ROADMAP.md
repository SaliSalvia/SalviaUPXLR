# Engineering roadmap and incomplete areas

All statuses below are based on the APK/static-source audit. A roadmap item is not complete merely because a design or patch exists.

## Status vocabulary

- **FOUND** — behavior or implementation exists in baseline.
- **OPEN** — missing, unsafe, or requiring engineering work.
- **PATCHED / UNVALIDATED** — a local overlay patch exists but has not passed Android build and device validation.
- **VALIDATED** — build and acceptance tests have passed on the required device/API matrix.
- **RELEASE BLOCKER** — must be resolved before production distribution.

## P0 — Correctness and data integrity

| ID | Area | Baseline finding | Required change | Acceptance criteria | State |
|---|---|---|---|---|---|
| P0-01 | MediaStore output stream | Q+ branch opens output stream without `use{}`; explicit close/flush is not guaranteed by the source | Always close stream; delete incomplete MediaStore row on failure; recycle output Bitmap in a single finally path | Large PNG/JPEG export reopens correctly; no incomplete row after forced write failure; no unreleased Bitmap in success/failure paths | PATCHED / UNVALIDATED |
| P0-02 | pre-Q output | Output file cleanup and Bitmap release are not fully symmetrical across success/failure/exception paths | Apply same ownership and cleanup rules to FileProvider path | API 24–28 success/failure tests; output filename collision test; no partial file after failure | PATCHED / UNVALIDATED |
| P0-03 | JNI pixel lock | Return values from AndroidBitmap pixel-lock calls are not checked before buffers are used | Check each lock result; unlock already-locked buffers on later failure; return a typed native error | Inject lock failure; no invalid pointer use; no leaked pixel lock | OPEN |
| P0-04 | Native exceptions | JNI boundary catches project interpreter exception, but all JNI/VM and allocation failure paths need review | Define stable native error mapping and guard JNI calls/buffer lifetimes | Failure tests return explicit errors; no crash or leaked global/local reference | OPEN |

## P1 — Memory, stability and compatibility

| ID | Area | Baseline finding | Required change | Acceptance criteria | State |
|---|---|---|---|---|---|
| P1-01 | Input memory | Full input image is decoded into ARGB_8888 | Add decode/preflight strategy, dimension/pixel limits and memory-aware load behavior | Huge input is rejected or safely processed before allocation; no OOM process death | OPEN |
| P1-02 | Output memory | Full `width × scale` by `height × scale` Bitmap is allocated before tiled inference | Estimate output allocation with overflow-safe 64-bit arithmetic; check available memory; consider tiled/file-backed output architecture | Boundary tests for dimensions/scale; predictable error UI rather than crash | OPEN |
| P1-03 | Model memory | Entire model is read with `readBytes()` and bridged to JNI ByteArray | Profile model-load peak memory; consider memory mapping/streaming only if supported by MNN model API and measured beneficial | Peak PSS/RSS measured on low-memory devices; no model-corruption regression | OPEN |
| P1-04 | Transparency | Alpha is discarded on input conversion and output alpha is forced to 255 | Implement explicit alpha policy: preserve alpha with mask/alpha path or composite on selected background; document behavior | Transparent PNG checkerboard tests; PNG output alpha channel verified pixel-by-pixel | OPEN |
| P1-05 | Backend compatibility | Vulkan primary, OpenCL backup; no CPU fallback configured | Detect backend capability before inference; evaluate CPU backend support and performance before enabling fallback | GPU/backend matrix; clear unsupported-device explanation; no fallback silently selected without support | OPEN |
| P1-06 | Cancellation | Coroutine cancellation checked between tiles, not during an MNN inference call | Document cancellation latency; optionally investigate safe interrupt support in MNN | Cancel test with upper bound on stop latency; no corrupted output left behind | OPEN |
| P1-07 | EXIF | EXIF rotation and flip transformation is applied in Worker | Add tests for all EXIF orientation values and verify output dimensions/orientation | EXIF 1–8 fixture suite passes for JPEG | OPEN |
| P1-08 | 32-bit stability | Release notes for 1.3.4 state a 32-bit device crash fix | Retain ARM32 test coverage and test allocation/NDK behavior | ARMv7 build and device test; no regression against v1.3.4 | OPEN |
| P1-09 | Telemetry / privacy | The `free` flavor resolves to `:playstore:no-op`, whose inspected AppTracker dispatches Matomo events | Add a dedicated private flavor with no-op tracking and no Play Store review dependency, or explicitly remove/disable analytics for the derivative | Resolved dependency graph contains no analytics SDK; network capture shows no analytics traffic on launch and processing | OPEN / RELEASE GATE |

## P2 — Product capabilities not present or incomplete in baseline

| ID | Feature | Required scope | Acceptance criteria | State |
|---|---|---|---|---|
| P2-01 | Batch processing | Queue multiple independent images; individual and aggregate progress; per-file result/failure | Batch of mixed image types completes; one failure does not lose successful outputs | OPEN |
| P2-02 | Before/after comparison | Zoomable comparison, fit/pan synchronization, original/output metadata | Same crop/zoom can be compared accurately; large images remain responsive | OPEN |
| P2-03 | Output management | History/gallery, open/share/delete, duplicate handling, destination feedback | Correct MediaStore entries and no orphan files | OPEN |
| P2-04 | More formats | Evaluate WebP and any requested formats; explicit alpha handling | Format capability tests and metadata preserved where applicable | OPEN |
| P2-05 | Processing controls | Optional tile/backend/quality controls only where model/runtime supports them | Settings validated; unsupported combinations are disabled with explanation | OPEN |
| P2-06 | UI completion | Refine image loading/error states, progress/cancel/retry and permission guidance | Compose UI tests for all states; accessibility labels and large-screen behavior checked | OPEN |
| P2-07 | Localization | Language resources, including Persian if approved | No hard-coded visible strings; RTL layout and text truncation tests | OPEN |

## P3 — Release engineering

- [ ] Reproducible build with pinned Gradle/JDK/AGP/NDK/CMake dependencies.
- [ ] CI build for debug and release variants.
- [ ] Unit tests for filename generation, EXIF policy, model mapping and preflight estimates.
- [ ] Instrumented tests for image selection, worker lifecycle, cancellation and output persistence.
- [ ] Device matrix covering API 24 through current target API, ARM64 and ARMv7 where practical, and GPU/backend diversity.
- [ ] APK signature verification, versioning, permissions review, privacy review and GPL source-offer/compliance review.
- [ ] Release candidate should be clearly distinguished from production release.

## Definition of done

A release blocker moves to **VALIDATED** only when source review, automated checks, successful APK build and the relevant runtime/device tests are recorded. An unexecuted build or untested patch remains unvalidated.
