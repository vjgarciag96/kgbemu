A Game Boy emulator for Android, built with Kotlin.

https://rylev.github.io/DMG-01/public/book is used as a reference to build the emulator.

See [#47](https://github.com/vjgarciag96/kgbemu/issues/47) for the project vision: running on Android TV, controlled from a phone.

### Modules

* [/emulator](./emulator/src) is the emulator core: a plain Kotlin (JVM) module with no Android dependencies.
* [/app](./app/src) is the Android app, built with Jetpack Compose.

### Build and run

```shell
./gradlew :app:assembleDebug
```

The app opens a ROM with the system file picker. No games are included; `emulator/src/test/resources/dmg-acid2/dmg-acid2.gb` is a free ROM to try.

### Run the tests

```shell
./gradlew :emulator:test
```
