# RetroBox Lite 1.0 (codigo fuente, APK aun sin compilar)

Estado al 2026-12-13:
- Probado: logica central (`test/CoreTest.java`, 10 comprobaciones) y sintaxis XML.
- Sin compilar: la parte Android (no habia SDK ni red). Sin probar en ningun equipo.

Compilar (chat nuevo con gestores de paquetes permitidos):
1. `sh retrobox-fuente.sh` (desempaqueta en ./retrobox)
2. `apt-get update && apt-get install -y aapt apksigner zipalign dalvik-exchange android-sdk-platform-23`
3. `sh retrobox/build.sh`  -> retrobox/RetroBox-Lite.apk
4. Conservar retrobox/retrobox.keystore: sin el, una actualizacion exige desinstalar.

Verificar en el TV Box: descarga desde F-Droid, lanzamiento con CONFIGFILE, lectura de USB,
nucleos disponibles en el Core Downloader.

No incluye juegos ni BIOS.
