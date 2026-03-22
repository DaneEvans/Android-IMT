# Project Guidelines

## Code Style
- Language: Kotlin (JVM target 17), Jetpack Compose UI, Hilt DI, Room persistence.
- Keep package structure aligned to existing boundaries: `goneepic.imt.ui`, `goneepic.imt.domain`, `goneepic.imt.data`, `goneepic.imt.di`, `goneepic.imt.meshtastic`.
- Follow existing model mapping conventions:
  - Entity -> domain via `toDomain()` extensions.
  - Domain -> entity via `fromDomain()` companion helpers on entities.
- Prefer `StateFlow`-based UI state in ViewModels and collect it in Compose.

## Architecture
- Main flow: Compose screen -> `@HiltViewModel` -> repository/use case -> Room DAO.
- Keep responsibilities separated:
  - `ui/*`: Composables and ViewModels only.
  - `domain/usecase/*`: orchestration and app actions.
  - `data/repository/*` and `data/local/*`: persistence and queries.
  - `meshtastic/*`: mesh service integration and broadcast handling.
- Keep Meshtastic integration behind `MeshtasticCommunicator`; bind implementations in Hilt modules.
- External integration baseline:
  - Use Meshtastic Android app (`https://github.com/meshtastic/Meshtastic-Android`) as the primary reference for mesh service interaction.
  - Treat its mesh service implementation as the first port of call when adding or debugging service-level behavior.
  - Use ATAK Plugin (`https://github.com/meshtastic/ATAK-Plugin`) as a similar app example that interacts with MeshService.

## Build and Test
- Preferred commands:
  - `./gradlew build` (or `./gradlew assembleDebug` for faster debug build)
  - `./gradlew clean`
  - `./gradlew installDebug` (requires connected emulator/device)
- If wrappers are invoked from PowerShell/cmd on Windows, use `gradlew.bat`.
- Run a full Gradle build after changing Room entities/DAOs, Hilt modules, or annotations so KSP-generated code is refreshed.

## Conventions
- Hilt modules:
  - Use `@Provides` for concrete factory creation.
  - Use `@Binds` for interface-to-implementation bindings.
  - Install app-wide dependencies in `SingletonComponent` unless lifecycle scope requires otherwise.
- Repository methods should expose `Flow` for streams and `suspend` for writes/mutations.
- Keep navigation definitions in `ui/navigation/AppNavigation.kt` consistent with screen sealed class routes.

## Project Gotchas
- Avoid DI cycles around mesh communication:
  - Do not inject `StatusRepository` into `MeshtasticServiceImpl`.
  - Apply inbound mesh updates with DAOs where needed to keep dependency direction clean.
- Use `@ApplicationContext` for constructor-injected `Context` in singleton services.
- Meshtastic features depend on `com.geeksville.mesh` being installed on target devices and on manifest receiver/query declarations.
- `fallbackToDestructiveMigration()` is currently configured for Room; treat schema changes carefully if preserving user data becomes a requirement.
- Local Android SDK path must be set correctly in `local.properties` (`sdk.dir=...`).

## References
- High-level project context: `README.md`
- Android permissions, queries, and mesh receiver actions: `app/src/main/AndroidManifest.xml`
- Hilt cycle/context caveats: `/memories/repo/hilt-context.md`
- Primary mesh service reference implementation: `https://github.com/meshtastic/Meshtastic-Android`
- Similar mesh service consumer app: `https://github.com/meshtastic/ATAK-Plugin`
