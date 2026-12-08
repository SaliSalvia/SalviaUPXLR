# Upstream provenance

## Pinned baseline

- Project: [Lucchetto/SuperImage](https://github.com/Lucchetto/SuperImage)
- Tag: `v1.3.4`
- Commit: `a278817552474c47f94abb1c10685209744f95a4`
- Commit date: 2023-04-13
- Release publication date: 2023-04-13
- Upstream repository state at review time: archived
- License: GNU GPL version 3.0

The root repository records the upstream project as the `upstream/` Git submodule at the exact commit above. The upstream project itself declares nested submodules for MNN, Eigen, and Real-ESRGAN model assets. Their pinned commits in the v1.3.4 source tree are:

| Dependency | Upstream path | Pinned commit |
|---|---|---|
| MNN | `realesrgan/core/MNN` | `c97ab1ad79eec9a6f7622aae1731c301b76a1e92` |
| Eigen | `realesrgan/core/eigen` | `3147391d946bb4b6c68edd901f2add6ac1f31f8c` |
| Real-ESRGAN model assets | `realesrgan/android/src/main/assets` | `45f3f44c550e6ba972915ac8024bd197d463e00e` |

These nested gitlinks are defined by the upstream commit; do not silently update them. Any dependency update must be a separate reviewed change with build and output-quality validation.

## Relationship to the inspected APK

The inspected APK reports package `com.zhenxiang.superimage`, version `1.3.4 (134)`, minSdk 24, targetSdk 33, and ABI folders for `arm64-v8a` and `armeabi-v7a`. These match the v1.3.4 project's configuration and are consistent with the source lineage.

The inspected APK is 151,630,131 bytes. The upstream v1.3.4 GitHub release asset is 152,014,046 bytes. The byte-size difference is 383,915 bytes, so this repository does **not** claim the supplied APK is byte-for-byte identical to the official release asset. Use APK hash, signing certificate, manifest, DEX and native-library comparisons for any future stronger provenance claim.

## Fork/derivative rules

1. Keep the upstream remote and pinned baseline identifiable.
2. Keep changes from this repository in `patches/` until the project intentionally transitions to a full source fork.
3. Preserve upstream copyright and license notices.
4. Clearly identify derivative builds; do not imply they are official upstream releases.
5. For distribution of a GPL-covered derivative, satisfy GPL-3.0 source and notice obligations for the exact distributed binary.
