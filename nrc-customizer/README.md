# NRC Customizer (Fabric, Minecraft 1.21.11)

Client-Mod: Customizer-Menue (Standard-Taste RIGHT SHIFT, in Optionen > Steuerung aenderbar),
7 Items mit je eigenem Resource Pack, 8 selbst erzeugte Anime-Skys (1024px-Cubemaps), Vanilla-Sky.
Einstellungen: `.minecraft/config/nrctweaks.json` (gelten global: Neustart, Welt- und Serverwechsel).

## Bauen
1. Empfohlen: Fabric-Template fuer 1.21.11 von https://fabricmc.net/develop/template/ erzeugen und `gradlew`,
   `gradlew.bat` und den Ordner `gradle/` in dieses Projekt kopieren (ich konnte den Gradle-Wrapper offline nicht erzeugen).
2. Versionen in `gradle.properties` mit https://fabricmc.net/develop/ abgleichen.
3. `./gradlew build`  ->  fertige JAR in `build/libs/nrc-customizer-1.0.0.jar` (nicht die `-sources.jar`).
4. JAR + Fabric API in den mods-Ordner legen.

## Funktionsweise (Items)
Die Mod baut aus den gewaehlten Texturen ein kleines Pack `resourcepacks/nrc_customizer_auto`, schaltet es
ganz oben ein und laedt Ressourcen neu. Unterstuetzt werden Texturen (PNG); Custom-Modelle/CIT nicht.

## Unsichere Stellen (nicht gegen die 1.21.11-Quellen pruefbar gewesen)
- `SkyRendererMixin` (Injektionsziel `SkyRenderer#renderSkyDisc`) und `SkyboxRenderer` (`RenderType.celestial`).
  Die Mixin-Config ist `required:false`, d.h. bei falscher Signatur startet das Spiel trotzdem, nur der Sky bleibt Vanilla.
- Fehler bitte als Log/Build-Ausgabe schicken, dann wird exakt nachgezogen.
