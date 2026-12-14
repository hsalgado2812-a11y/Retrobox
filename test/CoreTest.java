import co.retrobox.lite.core.*;
import java.io.StringReader;

public class CoreTest {
    static int n;
    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        n++;
    }
    public static void main(String[] args) throws Exception {
        check(Platform.NES.accepts("Juego.NES"), "ext mayuscula");
        check(!Platform.NES.accepts(".oculto.nes"), "oculto");
        check(!Platform.PS1.accepts("disco.bin"), "bin suelto PS1");
        check(Platform.NEOGEO.isBios("NeoGeo.zip"), "bios neogeo");
        check(Platform.coreFile("fceumm").equals("fceumm_libretro_android.so"), "core");

        String cfg = RetroConfig.build("/sdcard/RetroBox", 990);
        check(cfg.contains("menu_driver = \"rgui\""), "rgui en 1 GB");
        check(cfg.contains("system_directory = \"/sdcard/RetroBox/BIOS\""), "bios");

        FdroidIndex.Release e = FdroidIndex.entry(new StringReader(
            "{\"timestamp\":1,\"version\":20002,\"index\":{\"name\":\"/index-v2.json\",\"sha256\":\"ab\",\"size\":42,\"numPackages\":3},\"diffs\":{}}"));
        check(e.name.equals("/index-v2.json") && e.size == 42 && e.sha256.equals("ab"), "entry");

        String v = "\"%s\":{\"added\":1,\"file\":{\"name\":\"/%s.apk\",\"sha256\":\"h%s\",\"size\":5},"
            + "\"manifest\":{\"versionCode\":%s,\"usesSdk\":{\"minSdkVersion\":%s},\"nativecode\":[\"%s\"]},\"x\":[true,null,{\"y\":\"}\\\"\"}]}";
        String index = "{\"repo\":{\"a\":[1,-2.5e3,false]},\"packages\":{\"otro\":{\"versions\":{}},\"com.retroarch\":{\"metadata\":{\"n\":\"R\\u00e9\"},\"versions\":{"
            + String.format(v, "a", "1", "1", "1", "16", "armeabi-v7a") + ","
            + String.format(v, "b", "2", "2", "2", "16", "armeabi-v7a") + ","
            + String.format(v, "c", "3", "3", "3", "26", "armeabi-v7a") + ","
            + String.format(v, "d", "4", "4", "4", "16", "x86") + "}}}}";
        FdroidIndex.Release r = FdroidIndex.latest(new StringReader(index), "com.retroarch", 24,
            new String[] {"armeabi-v7a", "armeabi"});
        check(r.versionCode == 2 && r.name.equals("/2.apk") && r.sha256.equals("h2"), "elige la compatible mas nueva");
        boolean failed = false;
        try { FdroidIndex.latest(new StringReader(index), "no.existe", 24, new String[] {"x86"}); }
        catch (java.io.IOException x) { failed = true; }
        check(failed, "paquete ausente");
        System.out.println("OK: " + n + " comprobaciones");
    }
}
