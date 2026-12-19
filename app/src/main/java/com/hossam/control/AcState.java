package com.hossam.control;

import org.json.JSONObject;

/** A/C state, mirrored to IRremoteESP8266's stdAc::state_t (see bridge.cpp). */
public final class AcState {
    // stdAc enums
    public static final int[] MODES = {1, 2, 3, 4, 0};          // cool, heat, dry, fan, auto
    public static final String[] MODE_AR = {"تبريد ❄️", "تدفئة 🔥", "تجفيف 💧", "مروحة 🌀", "أوتوماتيك 🔄"};
    public static final int[] FANS = {0, 2, 3, 4};               // auto, low, medium, high
    public static final String[] FAN_AR = {"أوتوماتيك", "منخفضة", "متوسطة", "عالية"};

    public boolean power = true;
    public int modeIdx = 0;
    public int temp = 24;
    public int fanIdx = 0;
    public boolean swing = false;
    public boolean turbo = false;
    public boolean light = true;
    public boolean econo = false;
    public boolean quiet = false;
    public boolean sleep = false;

    public int[] toArray() {
        return new int[]{
                power ? 1 : 0, MODES[modeIdx], temp * 10, FANS[fanIdx], swing ? 0 : -1,
                turbo ? 1 : 0, light ? 1 : 0, econo ? 1 : 0, quiet ? 1 : 0, 0, 0, sleep ? 0 : -1, -1};
    }

    public AcState copy() {
        AcState s = new AcState();
        s.power = power; s.modeIdx = modeIdx; s.temp = temp; s.fanIdx = fanIdx; s.swing = swing;
        s.turbo = turbo; s.light = light; s.econo = econo; s.quiet = quiet; s.sleep = sleep;
        return s;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("pw", power); o.put("m", modeIdx); o.put("t", temp); o.put("f", fanIdx); o.put("sw", swing);
            o.put("tu", turbo); o.put("li", light); o.put("ec", econo); o.put("qu", quiet); o.put("sl", sleep);
        } catch (Exception ignored) {
        }
        return o;
    }

    public static AcState fromJson(JSONObject o) {
        AcState s = new AcState();
        if (o == null) return s;
        s.power = o.optBoolean("pw", true); s.modeIdx = o.optInt("m", 0); s.temp = o.optInt("t", 24);
        s.fanIdx = o.optInt("f", 0); s.swing = o.optBoolean("sw", false); s.turbo = o.optBoolean("tu", false);
        s.light = o.optBoolean("li", true); s.econo = o.optBoolean("ec", false); s.quiet = o.optBoolean("qu", false);
        s.sleep = o.optBoolean("sl", false);
        return s;
    }

    /** Sends this state. prev may be null (first message). */
    public static int[] code(int proto, int model, AcState cur, AcState prev) {
        if (!IrNative.available()) return null;
        int[] r = IrNative.acCode(proto, model, cur.toArray(), prev == null ? null : prev.toArray());
        return (r == null || r.length < 3) ? null : r;
    }
}
