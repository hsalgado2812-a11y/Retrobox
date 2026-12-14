package co.retrobox.lite.core;

/** Genera un retroarch.cfg ligero. Las claves ausentes conservan el valor por defecto de RetroArch. */
public final class RetroConfig {
    private RetroConfig() {}

    public static String build(String base, long totalRamMb) {
        boolean low = totalRamMb <= 1536;
        StringBuilder s = new StringBuilder();
        line(s, "menu_driver", low ? "rgui" : "ozone");
        line(s, "video_smooth", "false");
        line(s, "video_shader_enable", "false");
        line(s, "video_threaded", "true");
        line(s, "rewind_enable", "false");
        line(s, "run_ahead_enabled", "false");
        line(s, "menu_wallpaper_opacity", "0.000000");
        line(s, "menu_dynamic_wallpaper_enable", "false");
        line(s, "input_overlay_enable", "false");
        line(s, "audio_latency", low ? "96" : "64");
        line(s, "input_autodetect_enable", "true");
        line(s, "input_menu_toggle_gamepad_combo", "4"); // Start + Select
        line(s, "config_save_on_exit", "true");
        line(s, "savefile_directory", base + "/Partidas");
        line(s, "savestate_directory", base + "/Estados");
        line(s, "system_directory", base + "/BIOS");
        return s.toString();
    }

    private static void line(StringBuilder s, String k, String v) {
        s.append(k).append(" = \"").append(v.replace("\"", "")).append("\"\n");
    }
}
