package com.hossam.control;

import android.content.Context;
import android.hardware.ConsumerIrManager;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Sends patterns through the phone's IR blaster. */
public final class Ir {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static ConsumerIrManager mgr;
    private static Vibrator vib;

    private Ir() {}

    public static void init(Context c) {
        if (mgr == null) mgr = (ConsumerIrManager) c.getApplicationContext().getSystemService(Context.CONSUMER_IR_SERVICE);
        if (vib == null) vib = (Vibrator) c.getApplicationContext().getSystemService(Context.VIBRATOR_SERVICE);
    }

    public static boolean hasEmitter() {
        try {
            return mgr != null && mgr.hasIrEmitter();
        } catch (Throwable t) {
            return false;
        }
    }

    /** pattern[0] is the carrier frequency. Returns false if nothing could be sent. */
    public static boolean send(int[] pattern) {
        if (pattern == null || pattern.length < 3) return false;
        buzz();
        if (!hasEmitter()) return false;
        final int freq = pattern[0];
        int n = pattern.length - 1;
        // Android limits a transmission to 2 seconds; keep well under it.
        long total = 0;
        int cut = n;
        for (int i = 0; i < n; i++) {
            total += pattern[i + 1];
            if (total > 1900000) { cut = i; break; }
        }
        final int[] p = new int[cut];
        System.arraycopy(pattern, 1, p, 0, cut);
        EXEC.execute(() -> {
            try {
                mgr.transmit(freq, p);
            } catch (Throwable ignored) {
            }
        });
        return true;
    }

    public static boolean sendSignal(String sig) {
        return send(IrEncoder.encode(sig));
    }

    private static void buzz() {
        try {
            if (vib == null) return;
            if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createOneShot(25, 120));
            else vib.vibrate(25);
        } catch (Throwable ignored) {
        }
    }
}
