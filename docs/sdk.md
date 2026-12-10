# KYVERO 0.1.2 SDK

The archive expands into a Maven repository. Keep the directory containing `dev/` and point Gradle at it. If you have the Preset Template, it already includes the same Maven coordinates under `sdk-maven/`.

The Maven artifact version is **0.1.2**. The public provider contract stays at **API 0.1.1**, which is the value returned by `ModuleProvider.apiVersion()` by default. Keep the provider API version and the Fabric dependency on Core separate. The bundled 0.1.2 Preset Template declares `>=0.1.2 <0.2.0` for Core.

```groovy
repositories {
    maven { url = uri('sdk-maven') }
}

dependencies {
    compileOnly 'dev.kyvero:kyvero-api:0.1.2-mc1.21.11'
}
```

| Minecraft | Maven version | Java class-file major |
|---|---|---:|
| 1.21.11 | `0.1.2-mc1.21.11` | 65 |
| 26.1 | `0.1.2-mc26.1` | 69 |
| 26.2 | `0.1.2-mc26.2` | 69 |
| 26.3 | `0.1.2-mc26.3` | 69 |

Use the coordinate for your exact game target. Gradle can attach the `sources` classifier in your IDE. The SDK contains public Java classes with no Minecraft name mappings or runtime dependencies. The installed KYVERO Core mod provides these classes. Install Core and the matching Fabric API when testing your add-on in the game.

Entpacke das Archiv als Maven-Repository. Der Gradle-Pfad zeigt auf das Verzeichnis, in dem `dev/` liegt. Das SDK steht als `compileOnly` in den Abhängigkeiten deiner Erweiterung. Wähle die Koordinate nach der exakten Zielversion aus der Tabelle. Das SDK hat Version 0.1.2, der Provider-Vertrag bleibt bei API 0.1.1. Die Preset-Vorlage 0.1.2 setzt Core `>=0.1.2 <0.2.0` voraus. Für den Spielstart kommen die passende Core-Mod und Fabric API in den Mod-Ordner.
