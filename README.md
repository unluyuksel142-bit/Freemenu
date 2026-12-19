# FreeMenu (Beta 0.5.0) - für Minecraft 1.21.11
Fabric-Mod. Menü: RECHTE SHIFT. Zoom: C (halten).

Voraussetzungen: Minecraft 1.21.11, Fabric Loader 0.18+, Fabric API 0.141+1.21.11, Java 21.
Build: Gradle 9.2+ (`gradle wrapper`, dann `./gradlew build`) -> build/libs/freemenu-0.5.0-beta.jar

- Skins: PNGs aus config/freemenu/skins, Skin per Spielername kopieren (Mojang-API), Web-Suche, Wide/Slim
- Capes & Accessoires (10 gratis, mehrere gleichzeitig, Overlay im Skin-Layout)
- Emotes (5, gratis)
- Mods: FPS, Koordinaten, Ping, Tasten-Anzeige, Auto-Sprint, Zoom, Max-Helligkeit, FPS-Boost-Preset
- Pack-Creator: "Farben", "Items" (Pixel-Editor je Textur, PvP-Liste mit End Crystal/Totem/Schwertern),
  "Mixen" (eigene Packs laden, Texturen aus mehreren Packs kombinieren, Pink/Cyan Crystals eingebaut)
- Freunde: lokale Liste mit Online-Status
Grenzen: Skins/Capes/Accessoires/Emotes sieht nur der Spieler selbst; Accessoires sind 2D-Skin-Overlays.
Packs werden mit min_format/max_format 75 (1.21.11) erzeugt.
