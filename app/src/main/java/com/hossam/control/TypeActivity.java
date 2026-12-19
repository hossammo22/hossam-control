package com.hossam.control;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Step 1: choose the device type. */
public class TypeActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = Ui.page(this, "اختار نوع الجهاز", true);
        LinearLayout body = Ui.scrollBody(this, root);
        LinearLayout row = null;
        for (int i = 0; i < Db.TYPES.length; i++) {
            if (i % 2 == 0) {
                row = Ui.row(this);
                body.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            final String t = Db.TYPES[i];
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            int p = Ui.dp(this, 18);
            card.setPadding(p, p, p, p);
            Ui.clickable(card, Ui.CARD, Ui.dp(this, 22));
            TextView em = Ui.text(this, Db.typeEmoji(t), 44, Ui.TEXT, false);
            em.setGravity(Gravity.CENTER);
            card.addView(em);
            TextView name = Ui.text(this, Db.typeName(t), 16, Ui.TEXT, true);
            name.setGravity(Gravity.CENTER);
            name.setPadding(0, Ui.dp(this, 8), 0, 0);
            card.addView(name);
            card.setOnClickListener(v -> startActivity(new Intent(this, BrandActivity.class).putExtra("type", t)));
            row.addView(card, Ui.lp(0, Ui.dp(this, 140), 1, Ui.dp(this, 6)));
        }
        if (Db.TYPES.length % 2 == 1 && row != null) {
            row.addView(new LinearLayout(this), Ui.lp(0, Ui.dp(this, 140), 1, Ui.dp(this, 6)));
        }
    }
}
