# Privacy and telemetry baseline

## Observed behavior in upstream v1.3.4

The inspected source contains two tracker implementations:

- `playstore/impl/.../AppTracker.kt` — `trackInstall`, `trackViewScreen` and `trackAction` are no-op methods.
- `playstore/no-op/.../AppTracker.kt` — dispatches install, screen and action events through Matomo.

The Matomo endpoint embedded in the inspected source is:

`https://superimage.matomo.cloud/matomo.php`

The no-op-named source module therefore contains active analytics code in this baseline. The selected implementation depends on the product-flavor dependency mapping in `app/build.gradle.kts`; inspect the resolved variant rather than inferring from module names.

The image-processing path itself loads bundled model assets locally and performs native inference on device. This observation does not prove that every code path in every flavor is offline because analytics/tracking is a separate application concern.

## Derivative default

For Salvia-UPSXLR, the default product policy is:

1. No analytics, telemetry, advertising SDK or tracking endpoint unless explicitly reviewed and approved.
2. No image upload to a server in the baseline image-processing workflow.
3. No network request is required to fetch the three bundled inference models after submodules are initialized and the app is built.
4. Any future network feature must document its purpose, data categories, destination, retention, user controls and failure behavior.
5. A network inspection and manifest/dependency audit must be performed on the final APK, not only on source.

## Release gate

- [ ] Identify the exact resolved tracker implementation for each build variant.
- [ ] Remove or disable Matomo in the derivative unless a separately approved opt-in design is implemented.
- [ ] Inspect manifest permissions and merged manifest.
- [ ] Inspect transitive dependencies for analytics, ads and crash-reporting SDKs.
- [ ] Capture network traffic during first launch, image selection and upscaling.
- [ ] Document any remaining outbound connections.

This is an engineering policy and a verification checklist, not a claim that telemetry has already been removed from the current APK.
