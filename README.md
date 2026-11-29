# Fallen Leaves

Client-side Fabric mod for Minecraft Java 26.3.

- Leaf particles from leaf blocks (the ones added in 1.21.5) drift on a soft, gusty wind. Wind picks up in rain.
- When a leaf lands it turns into a flat leaf lying on the ground for 45-90 s. Walk, sprint or ride through them and they get shoved around; a hard kick makes them flutter up.
- A leaf that lands in water floats at the surface with low friction, bobs, drifts with the wind and can be pushed too (60-120 s).
- If the block under a leaf is removed, it falls again. If a block is placed on it, it disappears.

## Compatibility

The mod never issues its own draw calls. Resting leaves are normal vanilla particles using the leaf's own sprite, tint and render layer, so the vanilla Vulkan pipeline, Sodium and similar mods draw them. It only mixes into one class (`FallingLeavesParticle.tick`). It needs no Fabric API and works client-only (safe on servers).

## Build

Needs JDK 25.

1. Copy `gradlew`, `gradlew.bat` and the `gradle/` folder from another 26.x Fabric project (for example your Water Foam project), or run `gradle wrapper --gradle-version 9.7.0` here.
2. `./gradlew build`
3. Put `build/libs/fallen-leaves-1.0.0+mc26.3.jar` in your mods folder (not the `-sources` jar).

Test with `./gradlew runClient`.

## Tuning

Everything (wind strength, lifetimes, friction, push strength, max leaf count) is in `src/main/java/dev/fallenleaves/LeafConfig.java`.

## If the build fails

This was written without access to the 26.3 jars, so a few vanilla names are from the 26.1-26.2 era and may have shifted:

- `SingleQuadParticle` constructor `(ClientLevel, x, y, z, TextureAtlasSprite)` and its `sprite` / `quadSize` fields
- `getFacingCameraMode()` and `getLayer()` overrides (`RestingLeafParticle`)
- import path of `TextureAtlasSprite`
- `Minecraft#particleEngine.add(Particle)`

Each is used in one or two places, so a compile error points straight at the fix.
