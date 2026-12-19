package com.hossam.control;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Saved devices ("أجهزتي"). */
public final class Store {
    private Store() {}

    public static final class Device {
        public String id, name, type, brand, model;
        public Db.Version version = new Db.Version();
        public AcState ac;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("devices", Context.MODE_PRIVATE);
    }

    public static List<Device> all(Context c) {
        List<Device> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("list", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(fromJson(a.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return out;
    }

    public static Device get(Context c, String id) {
        for (Device d : all(c)) if (d.id.equals(id)) return d;
        return null;
    }

    public static void save(Context c, Device d) {
        List<Device> list = all(c);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(d.id)) { list.set(i, d); found = true; }
        }
        if (!found) list.add(d);
        write(c, list);
    }

    public static void delete(Context c, String id) {
        List<Device> list = all(c);
        List<Device> keep = new ArrayList<>();
        for (Device d : list) if (!d.id.equals(id)) keep.add(d);
        write(c, keep);
    }

    private static void write(Context c, List<Device> list) {
        JSONArray a = new JSONArray();
        for (Device d : list) a.put(toJson(d));
        prefs(c).edit().putString("list", a.toString()).apply();
    }

    static JSONObject toJson(Device d) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", d.id); o.put("name", d.name); o.put("type", d.type); o.put("brand", d.brand);
            o.put("model", d.model);
            JSONObject k = new JSONObject();
            for (Map.Entry<String, String> e : d.version.keys.entrySet()) k.put(e.getKey(), e.getValue());
            o.put("keys", k);
            o.put("acp", d.version.acProto); o.put("acm", d.version.acModel);
            o.put("acpn", d.version.acProtoName == null ? "" : d.version.acProtoName);
            if (d.ac != null) o.put("ac", d.ac.toJson());
        } catch (Exception ignored) {
        }
        return o;
    }

    static Device fromJson(JSONObject o) throws Exception {
        Device d = new Device();
        d.id = o.getString("id");
        d.name = o.optString("name");
        d.type = o.optString("type");
        d.brand = o.optString("brand");
        d.model = o.optString("model");
        JSONObject k = o.optJSONObject("keys");
        if (k != null) {
            JSONArray names = k.names();
            if (names != null) for (int i = 0; i < names.length(); i++) d.version.keys.put(names.getString(i), k.getString(names.getString(i)));
        }
        d.version.model = d.model;
        d.version.acProto = o.optInt("acp", -1);
        d.version.acModel = o.optInt("acm", -1);
        d.version.acProtoName = o.optString("acpn", "");
        if (o.has("ac")) d.ac = AcState.fromJson(o.optJSONObject("ac"));
        return d;
    }
}
