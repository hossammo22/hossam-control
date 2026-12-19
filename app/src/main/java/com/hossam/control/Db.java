package com.hossam.control;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Reads the bundled code database (assets/db). */
public final class Db {
    private Db() {}

    public static final String[] TYPES = {"tv", "ac", "stb", "box", "fan", "av", "dvd", "projector", "camera", "light"};

    public static String typeName(String t) {
        switch (t) {
            case "tv": return "شاشة";
            case "ac": return "تكييف";
            case "stb": return "ريسيفر";
            case "box": return "سمارت بوكس";
            case "fan": return "مروحة";
            case "av": return "أمبليفاير وساوند بار";
            case "dvd": return "DVD وبلوراي";
            case "projector": return "بروجكتور";
            case "camera": return "كاميرا";
            case "light": return "إضاءة LED";
        }
        return t;
    }

    public static String typeEmoji(String t) {
        switch (t) {
            case "tv": return "📺";
            case "ac": return "❄️";
            case "stb": return "📡";
            case "box": return "📦";
            case "fan": return "🌀";
            case "av": return "🔊";
            case "dvd": return "💿";
            case "projector": return "📽️";
            case "camera": return "📷";
            case "light": return "💡";
        }
        return "🎛️";
    }

    public static final class Brand {
        public String id, name, ar, ref;
        public int count;
        public boolean egypt, popular, family;
        public JSONArray acVersions; // A/C only
        public String label() { return ar.isEmpty() ? name : name + "  •  " + ar; }
    }

    /** One remote "version" (code set). */
    public static final class Version {
        public String model;
        public LinkedHashMap<String, String> keys = new LinkedHashMap<>();
        // A/C
        public int acProto = -1, acModel = -1;
        public String acProtoName;
    }

    private static JSONObject index;
    private static final Map<String, JSONObject> cache = new HashMap<>();

    /**
     * The repo stores *.json.gz; the Android build un-gzips them and drops the
     * ".gz", so try the plain name first and fall back to the gzip file.
     */
    static String readGz(Context c, String path) throws Exception {
        String plain = path.endsWith(".gz") ? path.substring(0, path.length() - 3) : path;
        try {
            return readAll(c.getAssets().open(plain));
        } catch (java.io.IOException notPlain) {
            return readAll(new GZIPInputStream(c.getAssets().open(path), 65536));
        }
    }

    private static String readAll(InputStream src) throws Exception {
        try (InputStream in = src) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    public static synchronized JSONObject index(Context c) throws Exception {
        if (index == null) index = new JSONObject(readGz(c, "db/index.json.gz"));
        return index;
    }

    public static List<Brand> brands(Context c, String type) throws Exception {
        JSONObject t = index(c).getJSONObject(type);
        JSONArray arr = t.getJSONArray("brands");
        List<Brand> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Brand b = new Brand();
            b.id = o.getString("id");
            b.name = o.getString("n");
            b.ar = o.optString("ar", "");
            b.count = o.optInt("c", 0);
            b.egypt = o.optInt("eg", 0) == 1;
            b.popular = o.optInt("pop", 0) == 1;
            b.family = o.optInt("fam", 0) == 1;
            b.ref = o.optString("ref", "");
            if (type.equals("ac")) b.acVersions = o.getJSONArray("v");
            out.add(b);
        }
        return out;
    }

    /** The "search all codes" pseudo-brand for a type. */
    public static Brand scanBrand(Context c, String type) throws Exception {
        Brand b = new Brand();
        b.id = "_scan";
        b.name = "بحث تلقائي في كل الأكواد";
        b.ar = "";
        b.ref = "_scan";
        if (type.equals("ac")) {
            b.acVersions = index(c).getJSONObject("ac").getJSONArray("all");
            b.count = b.acVersions.length();
        } else {
            b.count = index(c).getJSONObject(type).optInt("scan", 0);
        }
        return b;
    }

    private static synchronized JSONObject file(Context c, String type, String id) throws Exception {
        String key = type + "/" + id;
        JSONObject o = cache.get(key);
        if (o == null) {
            o = new JSONObject(readGz(c, "db/" + type + "/" + id + ".json.gz"));
            if (cache.size() > 40) cache.clear();
            cache.put(key, o);
        }
        return o;
    }

    /** Resolves every version of a brand (own versions, then family/scan list if any). */
    public static List<Version> versions(Context c, String type, Brand b) throws Exception {
        List<Version> out = new ArrayList<>();
        if (type.equals("ac")) {
            for (int i = 0; i < b.acVersions.length(); i++) {
                JSONObject v = b.acVersions.getJSONObject(i);
                Version ver = new Version();
                ver.model = v.getString("m");
                ver.acProto = v.getInt("p");
                ver.acModel = v.getInt("mo");
                ver.acProtoName = v.optString("pn", "");
                out.add(ver);
            }
            return out;
        }
        if (b.ref.isEmpty()) {
            addOwn(c, type, b.id, out);
            if (b.family) addRefs(c, type, out);
        } else {
            addRefs(c, type, out);
        }
        return out;
    }

    private static void addOwn(Context c, String type, String id, List<Version> out) throws Exception {
        JSONArray v = file(c, type, id).getJSONArray("v");
        for (int i = 0; i < v.length(); i++) out.add(parseVersion(v.getJSONObject(i)));
    }

    private static void addRefs(Context c, String type, List<Version> out) throws Exception {
        JSONArray r = file(c, type, "_scan").getJSONArray("r");
        for (int i = 0; i < r.length(); i++) {
            JSONArray ref = r.getJSONArray(i);
            try {
                JSONArray v = file(c, type, ref.getString(0)).getJSONArray("v");
                int idx = ref.getInt(1);
                if (idx < v.length()) out.add(parseVersion(v.getJSONObject(idx)));
            } catch (Exception ignored) {
            }
        }
    }

    static Version parseVersion(JSONObject o) throws Exception {
        Version v = new Version();
        v.model = o.optString("m", "");
        JSONObject k = o.getJSONObject("k");
        Iterator<String> it = k.keys();
        while (it.hasNext()) {
            String key = it.next();
            v.keys.put(key, k.getString(key));
        }
        return v;
    }
}
