package dev.ryanhcode.sable.render.dynamic_shade;


import dev.ryanhcode.sable.compatibility.SableIrisCompat;

public class SableDynamicDirectionalShading {

    private static volatile boolean isEnabled;
    private static final ThreadLocal<Boolean> PLOT_COMPILE = new ThreadLocal<>();

    public static boolean isEnabled() {
        // The face index is packed into the light coordinate, which shader pack programs read directly
        return isEnabled && !SableIrisCompat.isShaderPackInUse();
    }

    public static void setIsEnabled(final boolean isEnabled) {
        SableDynamicDirectionalShading.isEnabled = isEnabled;
    }

    public static void beginPlotCompile() {
        PLOT_COMPILE.set(Boolean.TRUE);
    }

    public static boolean isCompilingPlot() {
        return Boolean.TRUE.equals(PLOT_COMPILE.get());
    }

    public static void endPlotCompile() {
        PLOT_COMPILE.remove();
    }
}
