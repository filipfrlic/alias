# Alias

Društvena igra riječima za Android: jedan objašnjava, tim pogađa. Bez oglasa, bez interneta, bez
računa. Riječi i sučelje na hrvatskom, srpskom, slovenskom i engleskom.

[Preuzmi na Google Playu](https://play.google.com/store/apps/details?id=com.filipfrlic.alias)

Ukoliko imate pitanja vezana uz rad aplikacije, slobodno pošaljite upit na filipfrlic@gmail.com

## Development

Native Android app in Kotlin and Jetpack Compose. Needs JDK 17.

```bash
./gradlew :app:testDebugUnitTest   # unit tests
./gradlew :app:installDebug        # install on a connected device
```

| Folder | Contents |
| --- | --- |
| `app/` | The Android app, including the word lists (`src/main/res/raw`) |
| `web/` | The web version, deployed to GitHub Pages from `main` |
| `store/` | Google Play texts, screenshots and release notes |
| `scripts/` | Release and Play upload scripts |
| `docs/` | [Release guide](docs/release.md) and [growth plan](docs/growth/2026-12-05-growth-plan.md) |
