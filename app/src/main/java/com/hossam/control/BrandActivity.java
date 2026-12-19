package com.hossam.control;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Step 2: choose the brand (search + sections + A–Z index). */
public class BrandActivity extends Activity {
    private String type;
    private List<Db.Brand> all = new ArrayList<>();
    private final List<Object> rows = new ArrayList<>(); // String = header, Db.Brand = brand
    private final Map<String, Integer> letterPos = new LinkedHashMap<>();
    private ListView list;
    private LinearLayout index;
    private Adapter adapter;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        type = getIntent().getStringExtra("type");
        LinearLayout root = Ui.page(this, "اختار ماركة " + Db.typeName(type), true);

        EditText search = new EditText(this);
        search.setHint("🔍  ابحث عن الماركة (عربي أو إنجليزي)");
        search.setSingleLine(true);
        search.setTextSize(16);
        int p = Ui.dp(this, 12);
        search.setPadding(p, p, p, p);
        search.setBackground(Ui.round(0xFFE8ECF3, Ui.dp(this, 24)));
        root.addView(search, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, Ui.dp(this, 12)));

        LinearLayout content = Ui.row(this);
        content.setGravity(Gravity.TOP);
        list = new ListView(this);
        list.setDivider(null);
        list.setFastScrollEnabled(false);
        content.addView(list, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        index = new LinearLayout(this);
        index.setOrientation(LinearLayout.VERTICAL);
        index.setGravity(Gravity.CENTER);
        content.addView(index, new LinearLayout.LayoutParams(Ui.dp(this, 26), ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        try {
            all = Db.brands(this, type);
        } catch (Exception e) {
            all = new ArrayList<>();
        }
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, pos, id) -> {
            Object o = rows.get(pos);
            if (o instanceof Db.Brand) open((Db.Brand) o);
        });
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            public void onTextChanged(CharSequence s, int a, int c, int d) {}
            public void afterTextChanged(Editable s) { build(s.toString()); }
        });
        build("");
    }

    private void open(Db.Brand br) {
        startActivity(new Intent(this, TestActivity.class)
                .putExtra("type", type).putExtra("brand", br.id));
    }

    private void build(String q) {
        rows.clear();
        letterPos.clear();
        String ql = q.trim().toLowerCase(Locale.ROOT);
        if (ql.isEmpty()) {
            Db.Brand scan = new Db.Brand();
            scan.id = "_scan";
            scan.name = "🔎 بحث تلقائي في كل الأكواد";
            scan.ar = "";
            scan.count = -1;
            rows.add("مش لاقي ماركتك؟");
            rows.add(scan);
            List<Db.Brand> eg = new ArrayList<>(), pop = new ArrayList<>();
            for (Db.Brand b : all) {
                if (b.egypt) eg.add(b);
                if (b.popular && !b.egypt) pop.add(b);
            }
            if (!eg.isEmpty()) { rows.add("🇪🇬 ماركات مصرية ومنتشرة في مصر"); rows.addAll(eg); }
            if (!pop.isEmpty()) { rows.add("⭐ الأشهر عالميًا"); rows.addAll(pop); }
            rows.add("كل الماركات (A–Z)");
            String last = "";
            for (Db.Brand b : all) {
                String l = letter(b.name);
                if (!l.equals(last)) {
                    rows.add(l);
                    letterPos.put(l, rows.size() - 1);
                    last = l;
                }
                rows.add(b);
            }
        } else {
            for (Db.Brand b : all) {
                if (b.name.toLowerCase(Locale.ROOT).contains(ql) || b.ar.contains(q.trim())) rows.add(b);
            }
            if (rows.isEmpty()) {
                rows.add("مفيش ماركة بالاسم ده — جرّب البحث التلقائي");
                Db.Brand scan = new Db.Brand();
                scan.id = "_scan";
                scan.name = "🔎 بحث تلقائي في كل الأكواد";
                scan.ar = "";
                scan.count = -1;
                rows.add(scan);
            }
        }
        adapter.notifyDataSetChanged();
        list.setSelection(0);
        buildIndex();
    }

    private static String letter(String n) {
        if (n.isEmpty()) return "#";
        char c = Character.toUpperCase(n.charAt(0));
        return (c >= 'A' && c <= 'Z') ? String.valueOf(c) : "#";
    }

    private void buildIndex() {
        index.removeAllViews();
        for (Map.Entry<String, Integer> e : letterPos.entrySet()) {
            TextView t = Ui.text(this, e.getKey(), 11, Ui.PRIMARY, true);
            t.setGravity(Gravity.CENTER);
            final int pos = e.getValue();
            t.setOnClickListener(v -> list.setSelection(pos));
            index.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        }
    }

    private class Adapter extends BaseAdapter {
        public int getCount() { return rows.size(); }
        public Object getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return i; }
        public int getViewTypeCount() { return 2; }
        public int getItemViewType(int i) { return rows.get(i) instanceof String ? 0 : 1; }
        public boolean isEnabled(int i) { return rows.get(i) instanceof Db.Brand; }

        public View getView(int i, View cv, ViewGroup parent) {
            Object o = rows.get(i);
            if (o instanceof String) {
                TextView t = cv instanceof TextView ? (TextView) cv : Ui.text(BrandActivity.this, "", 14, Ui.PRIMARY_DARK, true);
                t.setText((String) o);
                t.setPadding(Ui.dp(BrandActivity.this, 16), Ui.dp(BrandActivity.this, 14), Ui.dp(BrandActivity.this, 16), Ui.dp(BrandActivity.this, 4));
                return t;
            }
            Db.Brand b = (Db.Brand) o;
            LinearLayout r;
            if (cv instanceof LinearLayout) r = (LinearLayout) cv;
            else {
                r = new LinearLayout(BrandActivity.this);
                r.setOrientation(LinearLayout.VERTICAL);
                int p = Ui.dp(BrandActivity.this, 16);
                r.setPadding(p, Ui.dp(BrandActivity.this, 12), p, Ui.dp(BrandActivity.this, 12));
                r.addView(Ui.text(BrandActivity.this, "", 18, Ui.TEXT, false));
                r.addView(Ui.text(BrandActivity.this, "", 12, Ui.MUTED, false));
            }
            ((TextView) r.getChildAt(0)).setText(b.label());
            String sub = b.count < 0 ? "يجرب كل الأكواد واحد واحد لحد ما الجهاز يستجيب" : (b.count + " إصدار");
            ((TextView) r.getChildAt(1)).setText(sub);
            return r;
        }
    }
}
