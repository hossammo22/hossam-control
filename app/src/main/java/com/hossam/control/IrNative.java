package com.hossam.control;

/** Native IRremoteESP8266 (A/C protocols). */
public final class IrNative {
    private static boolean loaded;
    static {
        try {
            System.loadLibrary("hossamir");
            loaded = true;
        } catch (Throwable t) {
            loaded = false;
        }
    }
    private IrNative() {}

    public static boolean available() { return loaded; }

    /** Returns { carrierHz, mark, space, ... } or an empty array. */
    public static native int[] acCode(int protocol, int model, int[] state, int[] prevState);

    public static native boolean isSupported(int protocol);
}
