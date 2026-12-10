# Automatische Profile

Öffne **Profiles → Automatic profiles**. **Add server** nimmt eine Minecraft-Serveradresse auf. **Add world** verwendet den Namen des Einzelspieler-Speicherordners unter `saves`. **Use current connection** übernimmt die Kennung der gerade geöffneten Welt oder des Servers. Der Standardport 25565 und Groß-/Kleinschreibung verändern die Server-Zuordnung nicht.

Wähle ein vorhandenes Profil und die Bereiche **Appearance**, **Module settings and bindings** und **HUD layout**. Nicht gewählte Bereiche verwenden das manuell ausgewählte Basisprofil. Die beiden Listen für automatisches Ein- und Ausschalten sind getrennt. Eine neue Zuordnung setzt zunächst keine automatischen Schalter. In der Modulliste kannst du gezielt freigeben, welche Module beim Betreten den Zustand aus dem Zielprofil übernehmen dürfen. Bei **Save** wird die Zuordnung lokal gespeichert.

Beim Betreten wendet Core die Zuordnung für diese Verbindung an. Ein Dimensionswechsel innerhalb derselben Verbindung löst keinen erneuten Profilwechsel aus. Beim Verlassen übernimmt Core wieder das Basisprofil. Wählst du in derselben Sitzung ein Profil manuell, setzt das die Automatik für die aktuelle Verbindung aus. **Resume automation** aktiviert sie wieder für diese Verbindung. Nach einem erneuten Beitritt gilt die Zuordnung erneut.

Beim Wechsel der Quelle der Moduleinstellungen beendet Core bestehende Aktivierungen und baut die gewünschten Aktivierungen mit den übernommenen Einstellungen neu auf. Änderungen an Darstellung oder HUD allein brauchen keinen Neustart der Modul-Scopes. Änderungen am aktiven Menübereich werden im Profil gespeichert, aus dem dieser Bereich gerade stammt. Die Menü-Öffnungstaste bleibt global. Der Profil-Export enthält das manuell gewählte Profil und dessen HUD-Layout. Server- und Weltzuordnungen bleiben in der lokalen Core-Konfiguration.

Die Freigaben steuern die Übernahme des gewünschten Modulzustands. Pflichtdienste beeinflussen zusätzlich die tatsächliche Ausführung. Ein aktiv gewünschtes Modul wartet auf seinen Anbieter und stoppt seine laufenden Beiträge, wenn der Anbieter ausfällt.

Die Konfiguration in Schema 2 lädt bisherige Profile und belegt fehlende HUD-Layouts und Zuordnungen mit ihren Standardwerten. Umbenennen aktualisiert zugehörige Zuordnungen. Löschen eines Profils entfernt dessen Zuordnungen. Kompakte HUD-Darstellung lässt sich im HUD-Editor pro Layout wählen und ändert die gespeicherten Positionen nicht.
