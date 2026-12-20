# GuideME for Fabric

This Gradle subproject builds GuideME for [Fabric](https://fabricmc.net/) from the same sources as the NeoForge build.
It does not copy them: it compiles `../src/main/java`, `../src/main/resources` and `../src/generated/resources`
directly and adds the Fabric versions of the few NeoForge-only parts.

The Fabric build is only part of the Gradle build when the property `enableFabric` is set: `gradlew -PenableFabric ...`,
`enableFabric=true` in `~/.gradle/gradle.properties`, or the environment variable `ORG_GRADLE_PROJECT_enableFabric=true`.
Without it, the NeoForge build does not configure Fabric Loom and does not depend on the Fabric port being up to date.
Upstream's CI builds it in a separate step that does not fail the workflow (`.github/workflows/build.yml`).

## Layout

| Path | What it is |
|---|---|
| `build.gradle` | Fabric Loom build: source sets, dependencies (same shaded libraries as the NeoForge jar), runs, jar checks |
| `gradle.properties` | Fabric Loader / Fabric API versions to build against, and the minimums for `fabric.mod.json` |
| `neoforge-only.txt` | Every NeoForge-only file under `../src` and how the Fabric build handles it (see below) |
| `neoforge-only.gradle` | Reads that list, checks it and applies the patches |
| `patches/` | Small patches for upstream files with minor loader differences |
| `src/main/java/guideme/internal/...` | Fabric versions of upstream classes (same class names: entry points, startup, fluids) |
| `src/main/java/guideme/fabric/...` | Fabric-only glue: client config, client command, mixins, and the NeoForge methods on vanilla classes that the shared sources call (`extension/`) |
| `src/main/resources` | `fabric.mod.json`, the access widener (instead of the access transformer), mixin config |
| `src/testmod` | The Fabric parts of the test mod: `fabric.mod.json` and its mod class (the rest comes from `../src/testmod`) |
| `src/test` | The test environment of the shared unit tests (NeoForge sets it up with its test framework) |

## The NeoForge-only list

Each NeoForge-only upstream file is listed in `neoforge-only.txt` with one of three modes:

- `drop`: not part of the Fabric build (data generation, NeoForge's model loader).
- `patch`: compiled from a copy with `patches/<path>.patch` applied. Every hunk must match the upstream text exactly
  (hunks may move), otherwise the build fails and names the file.
- `replace <sha256> [<fabric path>]`: Fabric has its own version. The hash is the one of the upstream file the
  Fabric version was written for; when upstream changes that file, the build fails until the change has been ported
  and the hash updated.

`:fabric:checkNeoForgeOnly` (runs before every Fabric build) fails when a file under `../src` uses NeoForge without
being listed: a Java file that mentions `net.neoforged`, NeoForge metadata (`neoforge.mods.toml`, the access
transformer), a file in a `neoforge` directory (such as NeoForge data maps), or a JSON resource (also the generated
ones) with a `"neoforge:` id (NeoForge conditions, model loaders, ingredient types). A new NeoForge file upstream
therefore stops the Fabric build instead of being compiled or left out silently. Other NeoForge-only content, such as
an override of a NeoForge extension method without `@Override`, is not detected. Uses of NeoForge's extension methods on vanilla classes
(no `net.neoforged` import) fail the Fabric compilation. The ones the shared sources need on `GuiGraphics` and
`RenderPipeline` are provided on Fabric with the same names (`src/main/java/guideme/fabric/extension`, Loom interface
injection declared in `fabric.mod.json`, implemented by mixins).

After rebasing onto a new upstream version:

```
gradlew -PenableFabric :fabric:build
# a patch no longer applies:
gradlew -PenableFabric :fabric:preparePatchWorkspace -Pforce   # copies the patched files to fabric/build/patch-workspace
# ... edit the files there ...
gradlew -PenableFabric :fabric:makePatches                     # writes fabric/patches (needs git)
# a "replace" file changed upstream: port the change to the Fabric version, then
gradlew -PenableFabric :fabric:updateNeoForgeOnlyHashes
```

## Tasks

| Task | What it does |
|---|---|
| `gradlew -PenableFabric :fabric:build` | Fabric jar (`fabric/build/libs/guideme-fabric-<version>.jar`), the shared unit tests (in Fabric Loader), jar checks |
| `gradlew -PenableFabric :fabric:runFabricClient` | Client with GuideME and the test mod (`fabric/run`) |
| `gradlew -PenableFabric :fabric:runFabricGuide` | Client that opens the test mod's guide on startup (`guideme.showOnStartup`) |
| `gradlew -PenableFabric :fabric:runFabricGametestWorld` | Client that joins the world `GametestWorld` |
| `gradlew -PenableFabric :fabric:runFabricServer` | Dedicated server (`fabric/run/server`) |
| `gradlew -PenableFabric :fabric:test` | The unit tests of `../src/test` |

The plain `runClient` / `runServer` stay the NeoForge runs of the root project.

To check the minimum versions of `fabric.mod.json`, run with exactly those versions:

```
gradlew -PenableFabric :fabric:build :fabric:runFabricGuide -PexactFabricVersions -Pfabric_loader_version=<min> -Pfabric_api_version=<min>
```

## Differences to NeoForge

- Minecraft is not obfuscated since 26.1: Loom runs without remapping, the jar is the shaded jar itself, and the access
  widener uses the `official` names.
- Scenes render without NeoForge's model data, level-aware model material flags and custom fluid renderers (Fabric
  API's fluid renderers hook the vanilla fluid renderer). Their feature renderers are registered with Fabric API's
  `FeatureRendererRegistry` and submitted to its `SubmitRenderPhases` (NeoForge: `RenderPhaseKeys`).
- Before entering a world, GuideME loads the data packs itself to show recipes; the mods' data packs come from Fabric
  API's mod pack source (Fabric API has no public API for it).
- Recipes reach the client through Fabric API's recipe synchronization, which works by recipe serializer (NeoForge:
  by recipe type). GuideME synchronizes the vanilla serializers (among them those of crafting, smelting, blasting and smithing); mods
  whose guide pages show recipes with their own serializers synchronize those with
  `RecipeSynchronization.synchronizeRecipeSerializer`.
- The render pipelines are compiled when first used (NeoForge precompiles registered pipelines), and the logic op GPU
  feature is not requested (GuideME does not use it).
- Fluid sprites and colors come from the vanilla fluid models, without NeoForge's fluid tint sources (water gets the
  default water color outside a level, as on NeoForge); fluid names from
  Fabric API (`FluidVariantAttributes`). `RenderContext.renderFluid(FluidStack, ...)` does not exist; use
  `renderFluid(Fluid, ...)`.
- The navigation tree's item icons are `guideme.fabric.util.Lazy` (NeoForge: `net.neoforged.neoforge.common.util.Lazy`,
  same methods), so code calling `NavigationNode.iconFactory()` is source compatible.
- The guide hotkey has no key conflict context (Fabric has none), so the controls screen may show a conflict with an
  in-game key bound to the same key.
- The client config is `config/guideme.toml` with the same keys, but there is no config screen.
- The click sound event is registered on both sides (Fabric syncs the sound event registry).
- Data generation and the NeoForge test framework are not used; the generated resources are shared. The unit tests
  run in Fabric Loader with Minecraft bootstrapped and the vanilla data loaded (`src/test`); the tests that need
  NeoForge's ephemeral test server use that instead.
