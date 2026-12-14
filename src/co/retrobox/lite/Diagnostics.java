package co.retrobox.lite;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.InputDevice;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

final class Diagnostics {
    static String report(Activity a, Store s) {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) a.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        DisplayMetrics d = new DisplayMetrics();
        a.getWindowManager().getDefaultDisplay().getRealMetrics(d);
        StringBuilder r = new StringBuilder();
        r.append("Fabricante: ").append(Build.MANUFACTURER).append("\nModelo: ").append(Build.MODEL)
         .append("\nProcesador: ").append(cpu()).append(" (").append(Runtime.getRuntime().availableProcessors()).append(" nucleos)")
         .append("\nPlaca: ").append(Build.HARDWARE).append(" / ").append(Build.BOARD)
         .append("\nArquitecturas: ");
        for (String x : Build.SUPPORTED_ABIS) r.append(x).append(' ');
        r.append("\nGPU: ").append(gpu())
         .append("\nAndroid: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(')')
         .append("\nRAM total: ").append(m.totalMem >> 20).append(" MB, disponible: ").append(m.availMem >> 20).append(" MB")
         .append(m.lowMemory ? " (memoria baja)" : "")
         .append("\nzRAM: ").append(zram())
         .append("\nPantalla: ").append(d.widthPixels).append(" x ").append(d.heightPixels);
        for (File v : Store.volumes(a))
            r.append("\nAlmacenamiento ").append(v).append(": ").append(v.getUsableSpace() >> 20)
             .append(" MB libres de ").append(v.getTotalSpace() >> 20);
        r.append("\nMandos: ");
        int pads = 0;
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice p = InputDevice.getDevice(id);
            if (p != null && (p.getSources() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) {
                r.append(pads++ > 0 ? ", " : "").append(p.getName());
            }
        }
        if (pads == 0) r.append("ninguno detectado");
        r.append("\nEmuladores instalados: ");
        String[] known = {"com.retroarch", "com.retroarch.ra32", "com.retroarch.aarch64", "org.ppsspp.ppsspp",
            "com.swordfish.lemuroid", "com.github.stenzek.duckstation"};
        int found = 0;
        for (String k : known) {
            try {
                a.getPackageManager().getPackageInfo(k, 0);
                r.append(found++ > 0 ? ", " : "").append(k);
            } catch (Exception ignored) { }
        }
        if (found == 0) r.append("ninguno");
        r.append("\n\nPerfil elegido: ").append((m.totalMem >> 20) <= 1536
            ? "bajo consumo (menu RGUI, sin shaders ni rebobinado, nucleos ligeros)"
            : "estandar (menu Ozone, sin shaders)");
        return r.toString();
    }

    private static String cpu() {
        try {
            BufferedReader in = new BufferedReader(new FileReader("/proc/cpuinfo"));
            try {
                for (String l; (l = in.readLine()) != null; )
                    if (l.startsWith("Hardware") || l.startsWith("model name"))
                        return l.substring(l.indexOf(':') + 1).trim();
            } finally {
                in.close();
            }
        } catch (Exception ignored) { }
        return Build.HARDWARE;
    }

    static String zram() {
        try {
            BufferedReader in = new BufferedReader(new FileReader("/proc/swaps"));
            try {
                for (String l; (l = in.readLine()) != null; )
                    if (l.contains("zram")) return "activa (" + (Long.parseLong(l.trim().split("\\s+")[2]) >> 10) + " MB)";
            } finally {
                in.close();
            }
            return "no activa";
        } catch (Exception e) {
            return "no se pudo consultar";
        }
    }

    private static String gpu() {
        EGLDisplay d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] v = new int[2];
        if (!EGL14.eglInitialize(d, v, 0, v, 1)) return "desconocida";
        EGLConfig[] cfg = new EGLConfig[1];
        int[] n = new int[1];
        EGL14.eglChooseConfig(d, new int[] {EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE}, 0, cfg, 0, 1, n, 0);
        if (n[0] == 0) return "desconocida";
        EGLContext ctx = EGL14.eglCreateContext(d, cfg[0], EGL14.EGL_NO_CONTEXT,
            new int[] {EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        EGLSurface sf = EGL14.eglCreatePbufferSurface(d, cfg[0],
            new int[] {EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE}, 0);
        EGL14.eglMakeCurrent(d, sf, sf, ctx);
        String name = GLES20.glGetString(GLES20.GL_RENDERER);
        EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
        EGL14.eglDestroySurface(d, sf);
        EGL14.eglDestroyContext(d, ctx);
        return name == null ? "desconocida" : name;
    }
}
