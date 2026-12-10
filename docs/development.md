# KYVERO entwickeln

- [HUD-Registrierung und Layouts](hud.md)
- [Minecraft-Auswahlfelder](selectors.md)
- [Automatische Profile](automatic-profiles.md)
- [Versionierte Dienste und Entwicklerdiagnose](module-collaboration.md)

## Weg zum ersten Add-on

Die [Anleitung zum ersten Add-on](first-addon.md) zeigt, wie du das Preset um einen eigenen HUD-Schalter erweiterst.

1. Entpacke `kyvero-preset-template-0.1.2.zip` außerhalb dieses Repositories. Das passende SDK-Maven-Verzeichnis gehört neben den Wrapper oder wird mit `-PkyveroSdk=<Pfad>` angegeben. Der [Build-Matrix](build-matrix.md) entnimmst du JDK und Zielversion.
2. Ändere in `gradle.properties` Mod-ID, Anzeigename, Autor, Archivnamen, Java-Paket und vollständig qualifizierte Provider-Klasse. Passe `rootProject.name`, die Paketzeile, den Java-Pfad und `fabric.mod.json` an. Lege das Icon unter `src/main/resources/assets/<mod-id>/icon.png` ab und ändere beide Icon-Verweise. Die Modul-ID beginnt mit `<mod-id>:` und bleibt nach der ersten Veröffentlichung stabil.
3. Implementiere `ModuleProvider.registerModules`. Melde jedes Modul mit `ModuleRegistry.register`, einem `ModuleDescriptor`, den `Setting`-Definitionen und einem `FeatureModule` an. Die [SDK-Referenz](../skills/kyvero-addon/references/api.md) und die [Statuszeile](../skills/kyvero-addon/examples/StatusProvider.java) zeigen die echten Signaturen.
4. Baue unter PowerShell mit `.\gradlew.bat '-Pminecraft=1.21.11' build`, unter macOS oder Linux mit `./gradlew -Pminecraft=1.21.11 build`. Lege die installierbare JAR aus `build/libs/` neben die passende Core- und Fabric-API-JAR. Führe die [Integrationsprüfung](../skills/kyvero-addon/references/verify.md) aus.

## Komponenten und Registrierung

| Pfad | Zuständigkeit |
| --- | --- |
| `api/src/main/java/dev/kyvero/api` | Minecraft-neutrale API, öffentliche Typen und Lebenszyklusverträge |
| `core/src/main/java/dev/kyvero/core` | Registry, Modulzustände, Konfigurationsschema, Such- und Menülogik |
| `core/src/mc<version>` | Minecraft-Einstieg, Eingabeevents, Spiel- und Renderadapter für das genaue Ziel |
| `preset-template` | Separater Fabric-Build und referenzierbares API-Beispiel |
| `skills/kyvero-addon` | Kanonischer Skill für Codex und Claude Code mit geprüftem Java-Beispiel |

Der Fabric-Entrypoint für Add-ons lautet `kyvero:module_provider`. Core fragt die Entrypoint-Container beim Clientstart ab und ordnet Provider über deren Fabric-Metadaten der Ursprungsmod zu. `registerModules` ist das Registrierungsfenster. `registry.find(id)` und `registry.isActive(id)` lesen danach den Core-Zustand. Core hat keine Gameplay-Module. Drittmods, die keinen KYVERO-Provider anbieten, erscheinen durch ihre Installation allein nicht in der Modulliste. [Fabric-Entrypoints](https://wiki.fabricmc.net/documentation:entrypoint) · [Fabric-Metadaten](https://docs.fabricmc.net/develop/loader/fabric-mod-json)

`ModuleProvider.apiVersion()` meldet weiterhin den öffentlichen Vertrag 0.1.1. Die abweichende SDK-Artefaktversion 0.1.2 bezeichnet diese Auslieferung. Die eigenständige Preset-Vorlage deklariert Core `>=0.1.2 <0.2.0` in den Fabric-Metadaten. [SDK-Koordinaten](sdk.md)

`ModuleCatalog` normalisiert Metadaten bei der Registrierung und behält Sortierungen sowie die letzte Suchanfrage im Speicher. Die UI zeichnet das sichtbare Fenster und je nach Ansichtsmodus einen kleinen Puffer. Beim geschlossenen Menü entfällt die Listenabfrage. Synthetische Module für Skalierungstests entstehen in einer separaten Entwicklungsfixture unter `core/src/test/fixture`.

Das SDK ist eine `compileOnly`-Abhängigkeit. Zur Laufzeit kommen die API-Klassen aus Core. Verwende für jedes Minecraft-Ziel dessen eigene SDK-Koordinate und dieselbe API-Version, die der ausgeführte Core unterstützt. Ein Fabric-Loader-Abhängigkeitsfehler tritt vor der Initialisierung der KYVERO-Oberfläche auf.

## Lebenszyklus und Thread

Modulzustände sind `REGISTERED`, `DISABLED`, `ACTIVATING`, `ACTIVE`, `DEACTIVATING` und `ERROR`. Ein geladenes Add-on stellt `activate(ModuleContext, ModuleScope)` bereit. Für jede Aktivierung entsteht ein neuer Scope. Er besitzt die verwalteten Tick-, HUD-, Weltwechsel- und Funktionstastenbeiträge. Im Deaktivierungspfad entfallen diese Beiträge und zeitgesteuerte sowie nachträglich eingereichte Arbeit verliert ihre Berechtigung. Der Java-Code der installierten Mod bleibt geladen. Fabric-Mixins bleiben angewendet. Prüfe deshalb vor jedem verändernden Mixin-Zweig `registry.isActive(moduleId)`.

Ein Modul kann Ressourcen mit `scope.onClose(cleanup)` übernehmen. Registriere den Cleanup sofort nach dem Anlegen der Ressource, auch wenn ein späterer Aktivierungsschritt scheitern kann. Setze dort gehaltene Eingaben, eigene Abonnements und temporären Zustand zurück. Verwende `scope.schedule` für verzögerte Minecraft-Arbeit und `scope.execute` für Ergebnisse von Hintergrundarbeit, die nur während der aktuellen Aktivierung angewendet werden dürfen. Die Callbacks laufen auf dem Clientthread. Kapsle wiederverwendbare Arbeit in kleine Operationen und halte die Render- und Tick-Hooks kurz.

Verwende `EventKey<T>` mit qualifizierter ID und Payload-Klasse, um über `context.emit` eine Nachricht an aktive Abonnenten zu senden. `scope.onEvent` bindet das Abonnement an die Aktivierung. `scope.publishService(Class<T>, T)` stellt einen Dienst bereit, der über `context.service(Class<T>)` aufgelöst werden kann. Hole die `Optional<T>`-Referenz unmittelbar vor Benutzung, da der Dienst bei Deaktivierung verschwindet. Ein Modul kann damit beispielsweise die Schnittstelle für einen späteren Online-Dienst anbieten. Core enthält keinen KYVERO-Anmeldedienst.

Für neue Integrationen heißen die entsprechenden Schlüssel `ServiceKey<T>`. Sie unterstützen Namensräume und kompatible Versionen. [Moduldienste, Eingabe- und Aktionsansprüche sowie Entwicklerdiagnose](module-collaboration.md)

Ein Weltwechsel-Hook meldet die Anwesenheit einer Welt. Benutze ihn beim Verlassen für weltgebundene Ressourcen und prüfe `context.hasWorld()` vor weltabhängigen Operationen. Wenn du direkt auf den Spieler zugreifst, prüfe auf `null`. Ein `Hud`-Objekt gilt nur im zugehörigen Draw-Callback. Die verwaltete Welt- und HUD-Anbindung übernimmt die jeweilige Spielversion. Beim Spielende schließt Core seine aktiven Scopes und sichert ausstehende Einstellungen. Ressourcen-Reloads dürfen keine Ressourceninstanzen in Add-ons hängen lassen.

## Einstellungen und Eingaben

Definiere `Setting<T>` einmal pro Modul und verwende dasselbe Objekt bei Registrierung und `context.get`. `presentation` setzt Gruppe und Hilfetext, `visibleWhen` steuert die bedingte Darstellung, und `validateWith` ergänzt die Standardprüfung. Über `Label.of(en, de)` bleiben Beschreibung und Wertehilfe bei Sprachwechsel verständlich. `Setting`-Definitionen lassen sich mit der automatischen Einstellungsoberfläche verwenden. Mit `registry.addSettingsWidget(moduleId, widget)` darf der Provider direkt nach `register` eine `SettingsWidget`-Aktion für spezielle Bedienelemente registrieren. Die Aktion erhält bei einem aktiven Modul den `ModuleContext`. Für Minecraft-spezifische Widgets kann sie einen getrennten, versionsgebundenen `Screen` öffnen. Gib die verwendete UI beim Schließen des Scopes frei. Die interne `UiCanvas` gehört zum Core und ist kein SDK-Vertrag.

Die Menütaste, ein Modul-Verwaltungskürzel und ein Funktionskürzel haben verschiedene Aufgaben. Das Verwaltungskürzel kann ein deaktiviertes Modul einschalten. Ein Funktionskürzel, das über `scope.onFunctionKey` angemeldet wurde, gilt nur für die aktive Funktion. Verwende `Key`-Bezeichner aus der API. Der Spieladapter übersetzt die native Eingabe. Achte beim Testen auf Konflikte mit vorhandenen Belegungen, Wiederholtasten und Texteingabefokus.

## Lokale Daten

Core speichert Daten unter `config/kyvero/`. In `config.json` stehen Schemaversion, aktives Profil, Menütaste und Profile. Ein Profil umfasst die Darstellung, modulbezogene Werte, Zustände, Favoriten und die Verwaltungskürzel. Exporte liegen unter `profiles/`, sofern die Oberfläche den Standardordner nutzt. Ein Import legt ein Profil aus JSON an. Die JARs im Instanzordner bleiben dabei unverändert.

Der Parser begrenzt Eingaben auf 4 MiB und zehn Verschachtelungsebenen. Er prüft Schemaversion, Struktur, Typen und weitere Wertebereiche. Wenn ein Modul fehlt, bleiben seine gespeicherten primitiven Einstellungen erhalten. Die Einstellungen werden gegen das registrierte Schema geprüft, wenn das Modul wieder vorhanden ist. Die alte schema-0-Struktur wird in ein Standardprofil übernommen. Fehlerhafte lokale Dateien werden als `config.invalid-<UUID>.json` gesichert, sofern der Ordner beschreibbar ist. Schreibvorgänge werden zusammengefasst, in eine temporäre Datei geschrieben und per atomarem Austausch abgeschlossen, sofern das Dateisystem ihn zulässt.

## Rendering und Portierung

`Viewport.fit` rechnet zwischen Designkoordinaten, GUI-Koordinaten und Framebuffer um. Es zentriert einen Layoutbereich bis 1040 × 720 Designeinheiten und zielt auf höchstens 90 Prozent der verfügbaren Breite und Höhe. Layout und Klickprüfung nutzen die gleiche Transformation. Die `RoundedMesh`-Geometrie begrenzt Radien auf die halbe kürzere Kantenlänge und nutzt einen farblich interpolierten Alpha-Rand von ungefähr einem Framebufferpixel. Die Adapter reichen Zeichenbefehle an Minecrafts GUI-Pipeline weiter. Der dunkle Hintergrund und regelbare Transparenz kommen ohne eigene Unschärferessourcen aus.

Beim Portieren bleiben Fachlogik, UI und API in ihren gemeinsamen Quellverzeichnissen. Prüfe im Spieladapter das GUI-Rendering, die Text- und Mauskoordinaten, die Rückgabe des Fokusses an Minecraft und das Entfernen von HUD-Beiträgen. Unterscheide bei 26.2 und 26.3 die OpenGL- und Vulkan-Pfade und bei 26.3 SDL-Eingabe und Textkomposition. Die [Build-Matrix](build-matrix.md) führt Versionspins, Mappings und offizielle Portierungshinweise auf.

## Visuelle Referenz

Die öffentliche NoRisk-Seite zeigt einen Launcher mit direkten Profilwechseln und verstellbaren Farben und Ecken sowie eine Präsentation des HUD-Editors. Eine öffentlich zugängliche ältere Drittanbieteraufnahme zeigt ein In-Game-Menü mit Suche über den Modulkarten und einer separaten Navigationszeile. Die genaue Clientversion der Aufnahme und die aktuelle In-Game-Modulübersicht konnten wir nicht bestätigen. KYVERO übernimmt als Orientierung die auffindbare Suche und die direkte Anpassbarkeit. Es verwendet eine eigene Seitenleiste, geometrische Marke, Palette und Layoutreferenz von 1040 × 720. [NoRisk-Produktseite](https://norisk.gg/) · [Ältere Drittanbieteraufnahme](https://www.9minecraft.net/wp-content/uploads/2025/07/NoRisk-Client-Launcher-Screenshots-7.jpg)
