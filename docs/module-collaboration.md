# Moduldienste und Entwicklerdiagnose

## Dienste zwischen Add-ons

`ServiceKey<T>(id, major, minor, contract)` legt Namen, Version und Java-Vertrag eines Dienstes fest. Ein veröffentlichter Schlüssel gehört zum eigenen Fabric-Namensraum. Jeder Dienst hat zu einem Zeitpunkt einen Anbieter. Der Verbraucher erhält das Angebot bei identischer Java-Klasse, gleicher Hauptversion und mindestens der angeforderten Nebenversion. Wähle eine neue Hauptversion für inkompatible Änderungen. Mehrere Dienste können denselben Java-Typ unter verschiedenen IDs verwenden.

Veröffentliche den Dienst über `scope.publishService(key, implementation)` in einer Aktivierung. Erst aktive Anbieter sind auflösbar. `context.service(key)` gibt ein `Optional<T>` zurück. Hole die Referenz auf dem Clientthread direkt vor der Benutzung. Speichere sie nicht dauerhaft im Verbraucher. Der Core entfernt beim Ausschalten des Anbieters den Dienst und dessen über `ModuleScope` verwaltete Ressourcen. Die vorhandenen `Class<T>`-Überladungen bleiben für ältere Add-ons verfügbar.

Nach `registry.register` kann ein Verbraucher `registry.addServiceRequirement(id, ServiceRequirement.required(key))` oder `ServiceRequirement.optional(key)` deklarieren. Ein eingeschalteter Verbraucher mit fehlendem oder inkompatiblem Pflichtdienst wartet. Sobald alle Voraussetzungen aktiv sind, startet er. Verliert er einen Pflichtdienst, schließt Core seine Aktivierung. Das Einschaltziel bleibt gesetzt, bis der Nutzer es ändert. Optionale Abhängigkeiten lassen den Verbraucher weiterlaufen. Verwende dann einen lokalen Standardwert oder blende den betroffenen Funktionsbeitrag aus. Core startet ein Anbietermodul nicht selbstständig.

Für optionale Verbindungen muss die Vertragsklasse auch ohne die Anbieter-JAR vorhanden sein. Verwende einen passenden JDK-Typ oder verteile den gemeinsamen Vertrag unabhängig vom Anbieter und in einer einzigen Laufzeitkopie. Der Preset-Dienst `kyvero_preset:hud_offset` verwendet `IntSupplier` und liefert bei Aufruf den aktuellen Abstand der Preset-HUD-Zeile. Der Skill enthält ein [verbrauchendes Beispiel](../skills/kyvero-addon/references/collaboration.md).

## Eingaben und Aktionen abstimmen

`scope.claimInput(Key key)` und `scope.claimAction(String namespacedActionId)` reservieren Ressourcen zwischen kooperierenden Add-ons. Verwende für eine gemeinsame Aktion dieselbe technische ID in beiden Add-ons. Die Methoden liefern `false`, wenn eine andere Aktivierung die Ressource bereits beansprucht. Daraufhin kann ein Modul beispielsweise eine zweite Belegung anbieten oder seinen betroffenen Funktionsbeitrag auslassen. Der Core gibt die Ressource beim Schließen des aktivierenden Scopes frei. Für eine geänderte feste Belegung kann das Modul neu aktiviert werden. Diese Ansprüche sperren keine unmittelbaren Minecraft-Aktionen und verändern vorhandene, durch KYVERO verwaltete Tastenbelegungen nicht.

## Diagnose lokal prüfen und kopieren

Unter **Developer** kannst du ein Modul nach Name oder ID auswählen. Die Übersicht zeigt Identität, registrierte API-Version, Aktivierungszustand, Dienstvoraussetzungen, Konflikte, verwaltete Beiträge und die jüngsten strukturierten Fehler. Fehlgeschlagene Provider-Registrierungen stehen separat, auch wenn dadurch kein Modul aufgenommen wurde. **Measure callbacks** aktiviert für die laufende Spielsitzung Zeitmessungen an verwalteten Callback-Grenzen. Ein Messwert kann mehrere Beiträge derselben Callback-Gruppe enthalten.

**Copy diagnostics for coding AI** öffnet eine Vorschau. Erst **Copy preview** legt genau diesen Bericht in die lokale Zwischenablage. Der Bericht verwendet technische IDs, Versionsnummern und strukturierte Felder. Er lässt rohe Exception-Texte, Stacktraces, Profil- und Einstellungswerte, Server- und Weltinformationen, Pfade, Nutzernamen und Zugangsdaten aus. Bevor du die Vorschau extern weitergibst, kannst du sie vollständig lesen.
