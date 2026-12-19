# So bekommst du die fertige Mod (.jar)

Die ZIP enthält den Quellcode. Zum Spielen brauchst du die .jar-Datei. Zwei Wege:

## Weg 1: Automatisch bauen lassen (nichts installieren)
1. Kostenloses GitHub-Konto anlegen und ein neues, leeres Repository erstellen.
2. Diese ZIP entpacken und ALLE Dateien (auch den versteckten Ordner .github) in das Repository hochladen
   ("Add file" -> "Upload files").
3. Oben auf "Actions" gehen, der Build "Build FreeMenu" startet automatisch (ca. 3 Minuten).
4. Auf den fertigen Lauf klicken, unten bei "Artifacts" `freemenu-jar` herunterladen und entpacken.
5. Die Datei `freemenu-0.5.0-beta.jar` (nicht die "-sources") in `.minecraft/mods` legen.

## Weg 2: Selbst bauen
Java 21 und Gradle 9.2+ installieren, im entpackten Ordner `gradle build` ausführen.
Die Datei liegt dann in build/libs/.

## Zum Spielen
Minecraft 1.21.11 mit Fabric Loader 0.18+ und Fabric API 0.141.3+1.21.11 (beide ebenfalls in .minecraft/mods bzw. über den Fabric-Installer).
Menü öffnen: Rechte Shift.
Wenn der Build Fehler zeigt: Fehlermeldung kopieren und mir schicken.
