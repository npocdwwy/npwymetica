# Changelog

## 1.0.1

- Render equipped cosmetics only on the local player, matching the client-only design and preventing the local loadout from appearing on every remote player.
- Apply root animation consistently to both the ModelPart and per-face UV render paths.
- Separate root animation from named bone animators so a bone-only clip is not accidentally applied to the whole cosmetic.
- Treat a single named animator as a bone animator; the previous multi-bone-count check skipped it.
- Apply per-cube animation transforms in the per-face UV path.
- Use stable unique ModelPart child names and keep their indices aligned when invalid cubes are skipped.
- Remove fuzzy partial-name animation matching that could animate an unrelated cube.
- Restore bone and matrix state in `finally` blocks to avoid leaking transforms after a render exception.
- Document remaining Blockbench group hierarchy limitations.

## Verification

- All bundled `.json` and `.bbmodel` files passed JSON parsing.
- Gradle build could not be run in the editing environment because the Gradle distribution was not cached and network access to `services.gradle.org` was unavailable. Compile/runtime verification is therefore still required in a network-enabled Java 21 environment.
