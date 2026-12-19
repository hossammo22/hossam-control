package com.hossam.control;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Home: "أجهزتي" + add device. */
public class MainActivity extends Activity {
    private LinearLayout body;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ir.init(this);
        LinearLayout root = Ui.page(this, "Hossam Control", false);
        body = Ui.scrollBody(this, root);
        TextView add = Ui.button(this, "➕  إضافة جهاز جديد", Ui.PRIMARY, 0xFFFFFFFF,
                v -> startActivity(new Intent(this, TypeActivity.class)));
        root.addView(add, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, Ui.dp(this, 14)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        body.removeAllViews();
        if (!Ir.hasEmitter()) {
            TextView w = Ui.text(this, "⚠️ مش لاقي منفذ الأشعة تحت الحمراء (IR) في الموبايل ده. التطبيق محتاج موبايل فيه IR blaster.", 15, 0xFF92400E, false);
            w.setBackground(Ui.round(0xFFFEF3C7, Ui.dp(this, 12)));
            int p = Ui.dp(this, 12);
            w.setPadding(p, p, p, p);
            body.addView(w, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, Ui.dp(this, 4)));
        }
        if (!IrNative.available()) {
            TextView w = Ui.text(this, "⚠️ مكتبة التكييفات مش متحمّلة على الجهاز ده.", 14, 0xFF92400E, false);
            body.addView(w);
        }
        TextView h = Ui.text(this, "أجهزتي", 18, Ui.TEXT, true);
        h.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        body.addView(h);
        List<Store.Device> list = Store.all(this);
        if (list.isEmpty()) {
            TextView e = Ui.text(this, "لسه مفيش أجهزة.\nاضغط «إضافة جهاز جديد» واختار نوع الجهاز ثم الماركة، وجرّب الإصدارات لحد ما الجهاز يستجيب.", 15, Ui.MUTED, false);
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, Ui.dp(this, 40), 0, 0);
            body.addView(e);
            return;
        }
        for (Store.Device d : list) {
            LinearLayout card = Ui.row(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            int p = Ui.dp(this, 14);
            card.setPadding(p, p, p, p);
            Ui.clickable(card, Ui.CARD, Ui.dp(this, 18));
            TextView em = Ui.text(this, Db.typeEmoji(d.type), 30, Ui.TEXT, false);
            em.setPadding(0, 0, 0, 0);
            card.addView(em);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
            col.addView(Ui.text(this, d.name, 17, Ui.TEXT, true));
            col.addView(Ui.text(this, Db.typeName(d.type) + " • " + d.brand + " • " + d.model, 13, Ui.MUTED, false));
            card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            card.setOnClickListener(v -> open(d));
            card.setOnLongClickListener(v -> { manage(d); return true; });
            body.addView(card, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, Ui.dp(this, 5)));
        }
        TextView tip = Ui.text(this, "اضغط ضغطة طويلة على أي جهاز لتغيير الاسم أو الحذف.", 12, Ui.MUTED, false);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, Ui.dp(this, 10), 0, 0);
        body.addView(tip);
    }

    private void open(Store.Device d) {
        Class<?> cls = d.type.equals("ac") ? AcActivity.class : RemoteActivity.class;
        startActivity(new Intent(this, cls).putExtra("id", d.id));
    }

    private void manage(Store.Device d) {
        new AlertDialog.Builder(this)
                .setTitle(d.name)
                .setItems(new String[]{"تغيير الاسم", "حذف الجهاز"}, (dlg, which) -> {
                    if (which == 0) rename(d);
                    else new AlertDialog.Builder(this)
                            .setMessage("حذف «" + d.name + "»؟")
                            .setPositiveButton("حذف", (x, y) -> { Store.delete(this, d.id); render(); })
                            .setNegativeButton("إلغاء", null).show();
                }).show();
    }

    private void rename(Store.Device d) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setText(d.name);
        new AlertDialog.Builder(this).setTitle("اسم الجهاز").setView(e)
                .setPositiveButton("حفظ", (x, y) -> {
                    String n = e.getText().toString().trim();
                    if (!n.isEmpty()) { d.name = n; Store.save(this, d); render(); }
                })
                .setNegativeButton("إلغاء", null).show();
    }
}
