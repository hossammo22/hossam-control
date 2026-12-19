package com.hossam.control;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Remote screen for TVs, receivers, fans, etc. Only buttons the version has are shown. */
public class RemoteActivity extends Activity {
    private Store.Device dev;
    private Map<String, String> keys;
    private final Set<String> used = new HashSet<>();
    private final Handler h = new Handler(Looper.getMainLooper());

    static String label(String k) {
        switch (k) {
            case "power": return "⏻";
            case "power_on": return "تشغيل";
            case "power_off": return "إيقاف";
            case "mute": return "🔇";
            case "vol_up": return "＋";
            case "vol_dn": return "－";
            case "ch_up": return "⌃";
            case "ch_dn": return "⌄";
            case "up": return "▲";
            case "down": return "▼";
            case "left": return "◀";
            case "right": return "▶";
            case "ok": return "OK";
            case "back": return "↩ رجوع";
            case "exit": return "خروج";
            case "menu": return "☰ القائمة";
            case "home": return "⌂ الرئيسية";
            case "source": return "⇄ المصدر";
            case "info": return "ℹ معلومات";
            case "guide": return "الدليل";
            case "list": return "القنوات";
            case "fav": return "★ المفضلة";
            case "play": return "▶";
            case "pause": return "⏸";
            case "play_pause": return "⏯";
            case "stop": return "⏹";
            case "rew": return "⏪";
            case "ff": return "⏩";
            case "prev": return "⏮";
            case "next": return "⏭";
            case "rec": return "⏺";
            case "eject": return "⏏";
            case "netflix": return "Netflix";
            case "youtube": return "YouTube";
            case "sleep": return "😴 نوم";
            case "timer": return "⏲ مؤقت";
            case "subtitle": return "الترجمة";
            case "audio": return "الصوت/اللغة";
            case "text": return "تليتكست";
            case "speed": return "🌀 السرعة";
            case "speed_dn": return "السرعة −";
            case "osc": return "↔ لف";
            case "mode": return "الوضع";
            case "light": return "💡 الإضاءة";
        }
        if (k.startsWith("x:")) return k.substring(2).replace('_', ' ');
        return k;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ir.init(this);
        dev = Store.get(this, getIntent().getStringExtra("id"));
        if (dev == null) { finish(); return; }
        keys = dev.version.keys;
        LinearLayout root = Ui.page(this, dev.name, true);
        LinearLayout body = Ui.scrollBody(this, root);
        TextView sub = Ui.text(this, dev.brand + " • " + dev.model, 13, Ui.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        body.addView(sub);

        // top: power / source / mute
        LinearLayout top = Ui.row(this);
        addKey(top, "source", 0xFFE8ECF3, Ui.TEXT, 1);
        addKey(top, "power", Ui.RED, Color.WHITE, 1);
        addKey(top, "mute", 0xFFE8ECF3, Ui.TEXT, 1);
        addRow(body, top);
        LinearLayout onoff = Ui.row(this);
        addKey(onoff, "power_on", 0xFFDCFCE7, 0xFF166534, 1);
        addKey(onoff, "power_off", 0xFFFEE2E2, 0xFF991B1B, 1);
        addRow(body, onoff);

        // middle: volume | d-pad | channel
        LinearLayout mid = Ui.row(this);
        mid.setGravity(Gravity.CENTER_VERTICAL);
        mid.addView(column("vol_up", "الصوت", "vol_dn"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        mid.addView(dpad(), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2));
        mid.addView(column("ch_up", "القناة", "ch_dn"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        addRow(body, mid);

        grid(body, new String[]{"back", "home", "menu", "exit", "info", "guide", "list", "fav"}, 3, null);
        grid(body, new String[]{"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"}, 3, "الأرقام");
        grid(body, new String[]{"rew", "play", "pause", "play_pause", "stop", "ff", "prev", "next", "rec", "eject"}, 5, null);
        colors(body);
        grid(body, new String[]{"netflix", "youtube"}, 2, null);
        grid(body, new String[]{"speed", "speed_dn", "osc", "mode", "timer", "sleep", "light", "subtitle", "audio", "text"}, 3, null);

        List<String> extra = new ArrayList<>();
        for (String k : keys.keySet()) if (!used.contains(k)) extra.add(k);
        if (!extra.isEmpty()) grid(body, extra.toArray(new String[0]), 3, "أزرار إضافية");

        TextView change = Ui.button(this, "🔁 الريموت مش مظبوط؟ جرّب إصدار تاني", 0xFFE8ECF3, Ui.TEXT, v -> {
            startActivity(new Intent(this, BrandActivity.class).putExtra("type", dev.type));
        });
        body.addView(change, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, Ui.dp(this, 10)));
    }

    private void addRow(LinearLayout body, LinearLayout row) {
        if (row.getChildCount() > 0)
            body.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private TextView key(String k, int bg, int fg, float sp, boolean repeat) {
        TextView t = Ui.text(this, label(k), sp, fg, true);
        t.setGravity(Gravity.CENTER);
        int p = Ui.dp(this, 12);
        t.setPadding(p / 2, p, p / 2, p);
        t.setSingleLine(true);
        Ui.clickable(t, bg, Ui.dp(this, 18));
        final String sig = keys.get(k);
        used.add(k);
        if (repeat) {
            final Runnable[] rep = new Runnable[1];
            rep[0] = () -> { send(sig); h.postDelayed(rep[0], 220); };
            t.setOnTouchListener((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { v.setPressed(true); send(sig); h.postDelayed(rep[0], 450); }
                else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) { v.setPressed(false); h.removeCallbacks(rep[0]); }
                return true;
            });
        } else {
            t.setOnClickListener(v -> send(sig));
        }
        return t;
    }

    private void send(String sig) {
        if (!Ir.sendSignal(sig) && !Ir.hasEmitter())
            Toast.makeText(this, "الموبايل مفيهوش IR", Toast.LENGTH_SHORT).show();
    }

    private void addKey(LinearLayout row, String k, int bg, int fg, float w) {
        if (!keys.containsKey(k)) return;
        float sp = k.equals("power") || k.equals("mute") ? 24 : 15;
        row.addView(key(k, bg, fg, sp, false), Ui.lp(0, Ui.dp(this, 60), w, Ui.dp(this, 5)));
    }

    private View column(String up, String name, String down) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        if (!keys.containsKey(up) && !keys.containsKey(down)) return c;
        c.setBackground(Ui.round(Ui.KEY, Ui.dp(this, 30)));
        c.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        if (keys.containsKey(up)) c.addView(key(up, Ui.KEY, Ui.TEXT, 24, true), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 64)));
        TextView n = Ui.text(this, name, 12, Ui.MUTED, true);
        n.setGravity(Gravity.CENTER);
        c.addView(n);
        if (keys.containsKey(down)) c.addView(key(down, Ui.KEY, Ui.TEXT, 24, true), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 64)));
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        wrap.addView(c, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private View dpad() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        String[][] layout = {{null, "up", null}, {"left", "ok", "right"}, {null, "down", null}};
        boolean any = false;
        for (String[] r : layout) for (String k : r) if (k != null && keys.containsKey(k)) any = true;
        if (!any) return c;
        c.setBackground(Ui.round(Ui.KEY, Ui.dp(this, 100)));
        int p = Ui.dp(this, 6);
        c.setPadding(p, p, p, p);
        for (String[] r : layout) {
            LinearLayout row = Ui.row(this);
            for (String k : r) {
                if (k != null && keys.containsKey(k)) {
                    int bg = k.equals("ok") ? Ui.PRIMARY : Ui.KEY;
                    int fg = k.equals("ok") ? Color.WHITE : Ui.TEXT;
                    row.addView(key(k, bg, fg, 18, !k.equals("ok")), Ui.lp(0, Ui.dp(this, 54), 1, Ui.dp(this, 2)));
                } else {
                    row.addView(new View(this), Ui.lp(0, Ui.dp(this, 54), 1, Ui.dp(this, 2)));
                }
            }
            c.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        wrap.addView(c, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private void grid(LinearLayout body, String[] ks, int cols, String title) {
        List<String> present = new ArrayList<>();
        for (String k : ks) if (keys.containsKey(k) && !used.contains(k)) present.add(k);
        if (present.isEmpty()) return;
        if (title != null) {
            TextView t = Ui.text(this, title, 14, Ui.MUTED, true);
            t.setPadding(Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 2));
            body.addView(t);
        }
        LinearLayout row = null;
        for (int i = 0; i < present.size(); i++) {
            if (i % cols == 0) {
                row = Ui.row(this);
                body.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            String k = present.get(i);
            boolean digit = k.length() == 1 && Character.isDigit(k.charAt(0));
            row.addView(key(k, Ui.CARD, Ui.TEXT, digit ? 20 : 14, false), Ui.lp(0, Ui.dp(this, 52), 1, Ui.dp(this, 4)));
        }
        int rest = present.size() % cols;
        if (rest != 0 && row != null)
            for (int i = rest; i < cols; i++) row.addView(new View(this), Ui.lp(0, Ui.dp(this, 52), 1, Ui.dp(this, 4)));
    }

    private void colors(LinearLayout body) {
        String[] ks = {"red", "green", "yellow", "blue"};
        int[] cs = {0xFFE5484D, 0xFF16A34A, 0xFFEAB308, 0xFF2563EB};
        LinearLayout row = Ui.row(this);
        for (int i = 0; i < ks.length; i++) {
            if (!keys.containsKey(ks[i])) continue;
            TextView t = key(ks[i], cs[i], Color.WHITE, 12, false);
            t.setText(" ");
            row.addView(t, Ui.lp(0, Ui.dp(this, 34), 1, Ui.dp(this, 6)));
        }
        addRow(body, row);
    }
}
