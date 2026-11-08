# OpenSnaptube

<One sentence: what the app does and for whom.>

- Spec: [docs/PRD.md](docs/PRD.md) · Mockups: [docs/screens](docs/screens) · API: [docs/API.md](docs/API.md)
- Work plan: [docs/TASKS.md](docs/TASKS.md) · Agent guide: [AGENTS.md](AGENTS.md)

## Build

Requires JDK 17+ and the Android SDK (`local.properties` → `sdk.dir=…`).

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
./gradlew :app:installDebug
```

Debug builds run against a built-in fake server: any login, PIN `1234`.
