package com.dwhyng.allinorfold;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

/** Lets the person choose which portfolio a widget shows. */
public class WidgetConfig extends Activity {
    int wid = AppWidgetManager.INVALID_APPWIDGET_ID;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Bundle ex = getIntent().getExtras();
        if (ex != null) wid = ex.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        Intent res = new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid);
        setResult(RESULT_CANCELED, res);
        if (wid == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }
        setTitle("เลือกพอร์ตที่จะแสดง");
        int pad = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16, getResources().getDisplayMetrics());
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(pad, pad / 2, pad, pad);
        String cur = Updater.prefs(this).getString("w_" + wid, "all");
        addBtn(ll, "🌐 ทุกพอร์ต", "all", cur, res);
        try {
            JSONArray ps = new JSONObject(Updater.prefs(this).getString("data", "")).getJSONArray("ports");
            for (int i = 0; i < ps.length(); i++) {
                JSONObject p = ps.getJSONObject(i);
                addBtn(ll, p.optString("n"), p.optString("id"), cur, res);
            }
        } catch (Exception e) {
            TextView t = new TextView(this);
            t.setText("เปิดแอป All in or Fold แล้วล็อกอินก่อน รายชื่อพอร์ตจะขึ้นที่นี่");
            t.setPadding(0, pad / 2, 0, 0);
            ll.addView(t);
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(ll);
        setContentView(sv);
    }

    void addBtn(LinearLayout ll, String label, final String pid, String cur, final Intent res) {
        Button bt = new Button(this);
        bt.setAllCaps(false);
        bt.setText((pid.equals(cur) ? "✓ " : "") + label);
        bt.setOnClickListener(v -> {
            Updater.prefs(this).edit().putString("w_" + wid, pid).apply();
            PortWidget.refreshAll(this);
            setResult(RESULT_OK, res);
            finish();
        });
        ll.addView(bt);
    }
}
