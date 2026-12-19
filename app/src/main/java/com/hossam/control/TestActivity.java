package com.hossam.control;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Step 3: try the brand's versions one by one until the device responds. */
public class TestActivity extends Activity {
    private String type;
    private Db.Brand brand;
    private List<Db.Version> versions = new ArrayList<>();
    private int pos = 0;
    private String testKey = "power"; // power | vol | ch | mute
    private TextView counter, model, hint, autoBtn;
    private LinearLayout keyRow;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean auto = false;
    private final AcState acTest = new AcState();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ir.init(this);
        type = getIntent().getStringExtra("type");
        String bid = getIntent().getStringExtra("brand");
        LinearLayout root = Ui.page(this, "تجربة الإصدارات", true);
        LinearLayout body = Ui.scrollBody(this, root);
        body.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView em = Ui.text(this, Db.typeEmoji(type), 72, Ui.TEXT, false);
        em.setGravity(Gravity.CENTER);
        body.addView(em);
        TextView title = Ui.text(this, "", 20, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        body.addView(title);
        counter = Ui.text(this, "جاري تحميل الأكواد…", 16, Ui.PRIMARY, true);
        counter.setGravity(Gravity.CENTER);
        counter.setPadding(0, Ui.dp(this, 8), 0, 0);
        body.addView(counter);
        model = Ui.text(this, "", 13, Ui.MUTED, false);
        model.setGravity(Gravity.CENTER);
        body.addView(model);

        hint = Ui.text(this, "", 15, Ui.TEXT, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 10));
        body.addView(hint);

        if (!type.equals("ac")) {
            keyRow = Ui.row(this);
            body.addView(keyRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            buildKeyRow();
        }

        TextView send = Ui.button(this, "📡  إرسال أمر الاختبار", Ui.PRIMARY, 0xFFFFFFFF, v -> sendCurrent());
        body.addView(send, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, Ui.dp(this, 6)));

        TextView q = Ui.text(this, "الجهاز استجاب؟", 18, Ui.TEXT, true);
        q.setGravity(Gravity.CENTER);
        q.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 4));
        body.addView(q);

        LinearLayout yn = Ui.row(this);
        yn.addView(Ui.button(this, "✅ أيوه، اشتغل", Ui.GREEN, 0xFFFFFFFF, v -> works()), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1, Ui.dp(this, 5)));
        yn.addView(Ui.button(this, "❌ لأ، اللي بعده", 0xFFE8ECF3, Ui.TEXT, v -> next(true)), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1, Ui.dp(this, 5)));
        body.addView(yn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout nav = Ui.row(this);
        nav.addView(Ui.button(this, "⏮ الإصدار السابق", 0xFFE8ECF3, Ui.TEXT, v -> prev()), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1, Ui.dp(this, 5)));
        autoBtn = Ui.button(this, "⚡ بحث تلقائي", 0xFFFFE8CC, 0xFF9A3412, v -> toggleAuto());
        nav.addView(autoBtn, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1, Ui.dp(this, 5)));
        body.addView(nav, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView note = Ui.text(this, "وجّه أعلى الموبايل ناحية الجهاز من مسافة 1–3 متر.\nالبحث التلقائي بيبعت إصدار كل ثانيتين — أول ما الجهاز يستجيب اضغط «وقف» ثم «أيوه».", 13, Ui.MUTED, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, Ui.dp(this, 16), 0, 0);
        body.addView(note);

        new Thread(() -> {
            try {
                Db.Brand br = null;
                if ("_scan".equals(bid)) br = Db.scanBrand(this, type);
                else for (Db.Brand x : Db.brands(this, type)) if (x.id.equals(bid)) { br = x; break; }
                final Db.Brand fb = br;
                final List<Db.Version> vs = fb == null ? new ArrayList<>() : Db.versions(this, type, fb);
                h.post(() -> {
                    brand = fb;
                    versions = vs;
                    title.setText(fb == null ? "" : fb.label());
                    if (type.equals("ac")) hint.setText("التكييف هيتبعتله: تشغيل • تبريد • 24° • مروحة أوتوماتيك.\nلو صفّر أو اشتغل يبقى الإصدار صح.");
                    pos = 0;
                    show();
                });
            } catch (Exception e) {
                h.post(() -> counter.setText("حصلت مشكلة في تحميل الأكواد"));
            }
        }).start();
    }

    private void buildKeyRow() {
        keyRow.removeAllViews();
        String[][] opts = {{"power", "تشغيل/إيقاف"}, {"vol", "الصوت +"}, {"ch", "القناة +"}, {"mute", "كتم"}};
        for (String[] o : opts) {
            boolean sel = o[0].equals(testKey);
            TextView t = Ui.button(this, o[1], sel ? Ui.PRIMARY_DARK : 0xFFE8ECF3, sel ? 0xFFFFFFFF : Ui.TEXT, v -> { testKey = o[0]; buildKeyRow(); });
            t.setTextSize(13);
            keyRow.addView(t, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1, Ui.dp(this, 3)));
        }
    }

    private void show() {
        if (versions.isEmpty()) {
            counter.setText("مفيش أكواد للماركة دي");
            return;
        }
        counter.setText("الإصدار " + (pos + 1) + " من " + versions.size());
        Db.Version v = versions.get(pos);
        model.setText(v.model);
        if (!type.equals("ac")) {
            hint.setText("اضغط «إرسال» وشوف الجهاز عمل إيه.\nلو الجهاز مقفول جرّب «تشغيل/إيقاف»، ولو شغال تقدر تجرّب الصوت.");
        }
    }

    private String testSignal(Db.Version v) {
        String[] order;
        switch (testKey) {
            case "vol": order = new String[]{"vol_up", "speed", "power", "power_on"}; break;
            case "ch": order = new String[]{"ch_up", "up", "power", "power_on"}; break;
            case "mute": order = new String[]{"mute", "power", "power_on"}; break;
            default: order = new String[]{"power", "power_off", "power_on", "osc", "speed", "vol_up"};
        }
        for (String k : order) if (v.keys.containsKey(k)) return v.keys.get(k);
        return v.keys.isEmpty() ? null : v.keys.values().iterator().next();
    }

    private void sendCurrent() {
        if (versions.isEmpty()) return;
        Db.Version v = versions.get(pos);
        boolean ok;
        if (type.equals("ac")) {
            ok = Ir.send(AcState.code(v.acProto, v.acModel, acTest, null));
        } else {
            ok = Ir.sendSignal(testSignal(v));
        }
        if (!ok && !Ir.hasEmitter()) Toast.makeText(this, "الموبايل مفيهوش IR", Toast.LENGTH_SHORT).show();
        else if (!ok) Toast.makeText(this, "الإصدار ده مش مدعوم — جرّب اللي بعده", Toast.LENGTH_SHORT).show();
    }

    private void next(boolean send) {
        if (versions.isEmpty()) return;
        if (pos < versions.size() - 1) {
            pos++;
            show();
            if (send) sendCurrent();
        } else {
            stopAuto();
            Toast.makeText(this, "خلصت كل الإصدارات. جرّب «بحث تلقائي في كل الأكواد» أو زرار اختبار تاني.", Toast.LENGTH_LONG).show();
        }
    }

    private void prev() {
        stopAuto();
        if (pos > 0) { pos--; show(); sendCurrent(); }
    }

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!auto) return;
            next(true);
            if (auto) h.postDelayed(this, 2000);
        }
    };

    private void toggleAuto() {
        if (auto) { stopAuto(); return; }
        auto = true;
        autoBtn.setText("⏹ وقف — الجهاز استجاب");
        sendCurrent();
        h.postDelayed(tick, 2000);
    }

    private void stopAuto() {
        auto = false;
        h.removeCallbacks(tick);
        if (autoBtn != null) autoBtn.setText("⚡ بحث تلقائي");
    }

    private void works() {
        stopAuto();
        if (versions.isEmpty()) return;
        Db.Version v = versions.get(pos);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        String bn = brand == null || "_scan".equals(brand.id) ? "" : " " + brand.name;
        e.setText(Db.typeName(type) + bn);
        new AlertDialog.Builder(this)
                .setTitle("تمام! سمّي الجهاز")
                .setMessage("مثال: تكييف الصالة، شاشة الأوضة")
                .setView(e)
                .setPositiveButton("حفظ", (d, w) -> {
                    Store.Device dev = new Store.Device();
                    dev.id = UUID.randomUUID().toString();
                    dev.name = e.getText().toString().trim().isEmpty() ? Db.typeName(type) : e.getText().toString().trim();
                    dev.type = type;
                    dev.brand = brand == null ? "" : ("_scan".equals(brand.id) ? "بحث تلقائي" : brand.name);
                    dev.model = v.model;
                    dev.version = v;
                    if (type.equals("ac")) dev.ac = acTest.copy();
                    Store.save(this, dev);
                    Intent i = new Intent(this, type.equals("ac") ? AcActivity.class : RemoteActivity.class).putExtra("id", dev.id);
                    i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
                    startActivity(i);
                    finish();
                })
                .setNegativeButton("إلغاء", null).show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopAuto();
    }
}
