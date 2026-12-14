package co.retrobox.lite.core;

import java.util.Locale;

/** Consolas soportadas: carpeta, extensiones y nucleos libretro (el primero es el recomendado). */
public enum Platform {
    ATARI("Atari 2600", "Atari2600", 0xFFB5651D, "a26 bin zip 7z", "stella2014 stella", ""),
    NES("Nintendo NES", "NES", 0xFFC62828, "nes fds unf zip 7z", "fceumm nestopia quicknes", ""),
    SNES("Super Nintendo", "SNES", 0xFF5E35B1, "sfc smc fig swc zip 7z", "snes9x2005_plus snes9x2010 snes9x2005", ""),
    GB("Game Boy / Color", "GameBoy", 0xFF558B2F, "gb gbc zip 7z", "gambatte", ""),
    GBA("Game Boy Advance", "GBA", 0xFF283593, "gba zip 7z", "gpsp mgba vba_next", "BIOS opcional: gba_bios.bin"),
    GENESIS("Sega Genesis", "Genesis", 0xFF00695C, "md gen smd bin zip 7z", "genesis_plus_gx picodrive", ""),
    NEOGEO("Neo Geo", "NeoGeo", 0xFFAD1457, "zip 7z", "fbalpha2012_neogeo fbneo", "Requiere neogeo.zip junto a los juegos y en BIOS"),
    PS1("PlayStation 1", "PS1", 0xFF37474F, "cue chd pbp m3u", "pcsx_rearmed", "BIOS recomendada: scph5501.bin"),
    ARCADE("Arcade", "Arcade", 0xFFEF6C00, "zip 7z", "mame2003_plus fbalpha2012 fbneo", "El ZIP debe corresponder a la version del nucleo");

    public final String title, folder, biosNote;
    public final int color;
    private final String[] extensions;
    public final String[] cores;

    Platform(String title, String folder, int color, String ext, String cores, String biosNote) {
        this.title = title;
        this.folder = folder;
        this.color = color;
        this.extensions = ext.split(" ");
        this.cores = cores.split(" ");
        this.biosNote = biosNote;
    }

    public boolean accepts(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0 || fileName.startsWith(".")) return false;
        String e = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        for (String x : extensions) if (x.equals(e)) return true;
        return false;
    }

    /** neogeo.zip es una BIOS, no un juego. */
    public boolean isBios(String fileName) {
        return this == NEOGEO && fileName.equalsIgnoreCase("neogeo.zip");
    }

    public static String coreFile(String core) {
        return core + "_libretro_android.so";
    }
}
