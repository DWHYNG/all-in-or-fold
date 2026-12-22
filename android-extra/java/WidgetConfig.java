package com.dwhyng.allinorfold;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Settings for one widget, with a live preview drawn by the widget's own code. */
public class WidgetConfig extends Activity {
    static final int[] COLORS = {WidgetOpt.NAVY, 0xFF000000, 0xFFFFFFFF, 0xFF3A3F47, 0xFFF3E9D8, 0xFF0B4F3C, 0xFF4A1D6B, 0xFF8C1D40, 0xFF1D4ED8, 0xFFFFD1DC, 0xFFBFE8D4};
    static final String[] NAMES = {"น้ำเงินเดิม", "ดำ", "ขาว", "เทา", "ครีม", "เขียว", "ม่วง", "แดง", "ฟ้า", "ชมพูอ่อน", "เขียวอ่อน"};
    int wid = AppWidgetManager.INVALID_APPWIDGET_ID;
    WidgetOpt o;
    FrameLayout preview;
    LinearLayout body, swatches;
    TextView opLabel, colorName;
    SeekBar opBar;
    final float[] hsv = {210, .6f, .4f};

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        wid = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        final Intent res = new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid);
        setResult(RESULT_CANCELED, res);
        if (wid == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }
        o = WidgetOpt.load(this, wid);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        preview = new FrameLayout(this);
        preview.setPadding(dp(12), dp(12), dp(12), dp(12));
        // colourful backdrop, so transparency can be judged
        preview.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF3B4A7A, 0xFFB5651D, 0xFF5B7F3A}));
        root.addView(preview, new LinearLayout.LayoutParams(-1, dp(224)));
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), 0, dp(16), dp(16));
        ScrollView sv = new ScrollView(this);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        head("พอร์ตที่จะแสดง");
        List<String> ids = new ArrayList<>(), names = new ArrayList<>();
        ids.add("all"); names.add("🌐 ทุกพอร์ต");
        try {
            JSONArray ps = new JSONObject(Updater.prefs(this).getString("data", "")).getJSONArray("ports");
            for (int i = 0; i < ps.length(); i++) { ids.add(ps.getJSONObject(i).optString("id")); names.add(ps.getJSONObject(i).optString("n")); }
        } catch (Exception e) { note("เปิดแอป All in or Fold แล้วล็อกอินก่อน รายชื่อพอร์ตจะขึ้นที่นี่"); }
        radios(names.toArray(new String[0]), Math.max(0, ids.indexOf(o.port)), false, i -> o.port = ids.get(i));

        head("สกุลเงิน");
        radios(new String[]{"บาท (THB)", "ดอลลาร์ (USD)"}, o.usd ? 1 : 0, true, i -> o.usd = i == 1);

        head("คอลัมน์ที่จะแสดง (ไม่เกิน " + WidgetOpt.MAX_COLS + ")");
        for (int i = 0; i < WidgetOpt.COLS.length; i++) {
            final String k = WidgetOpt.COLS[i];
            CheckBox cb = new CheckBox(this);
            cb.setText(WidgetOpt.COL_LABEL[i]);
            cb.setChecked(o.cols.contains(k));
            cb.setOnCheckedChangeListener((x, on) -> {
                if (on == o.cols.contains(k)) return;
                if (on && o.cols.size() >= WidgetOpt.MAX_COLS) {
                    x.setChecked(false);
                    Toast.makeText(this, "เลือกได้ไม่เกิน " + WidgetOpt.MAX_COLS + " คอลัมน์ เอาอันอื่นออกก่อน", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (on) o.cols.add(k); else o.cols.remove(k);
                draw();
            });
            body.addView(cb);
        }
        CheckBox hd = new CheckBox(this);
        hd.setText("แสดงหัวคอลัมน์");
        hd.setChecked(o.head);
        hd.setOnCheckedChangeListener((x, on) -> { o.head = on; draw(); });
        body.addView(hd);
        note("ราคาและจำนวนหน่วยแสดงเฉพาะตอนเลือกพอร์ตเดียว ยิ่งเลือกน้อย ชื่อกองยิ่งเห็นได้ยาวขึ้น");

        head("สีพื้นหลัง");
        swatches = new LinearLayout(this);
        swatches.setOrientation(LinearLayout.VERTICAL);
        body.addView(swatches);
        colorName = note("");
        note("ผสมสีเอง: เฉดสี / ความสด / ความสว่าง");
        if (o.bg != WidgetOpt.NAVY) Color.colorToHSV(o.bg, hsv);
        for (int i = 0; i < 3; i++) {
            final int k = i;
            bar(i == 0 ? 360 : 100, Math.round(i == 0 ? hsv[0] : hsv[i] * 100), p -> {
                hsv[k] = k == 0 ? p : p / 100f;
                o.bg = Color.HSVToColor(hsv);
                paintSwatches();
            });
        }

        head("ความทึบของพื้นหลัง");
        LinearLayout quick = new LinearLayout(this);
        final int[] qv = {0, 50, 100};
        final String[] qn = {"ใส", "ขุ่น", "ทึบ"};
        for (int i = 0; i < 3; i++) {
            final int v = qv[i];
            Button q = new Button(this);
            q.setAllCaps(false);
            q.setText(qn[i]);
            q.setOnClickListener(x -> { o.opacity = v; opBar.setProgress(v); opLabel.setText(v + "%"); draw(); });
            quick.addView(q, new LinearLayout.LayoutParams(0, -2, 1));
        }
        body.addView(quick);
        opBar = bar(100, o.opacity, p -> { o.opacity = p; opLabel.setText(p + "%"); });
        opLabel = note(o.opacity + "%");

        head("สีตัวหนังสือ");
        radios(new String[]{"อัตโนมัติ", "ขาว", "ดำ"}, o.text, true, i -> o.text = i);

        Button save = new Button(this);
        save.setAllCaps(false);
        save.setText("บันทึก");
        save.setTextSize(16);
        save.setOnClickListener(x -> {
            o.save(this, wid);
            PortWidget.refreshAll(this);
            setResult(RESULT_OK, res);
            finish();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(56));
        lp.setMargins(dp(12), dp(4), dp(12), dp(8));
        root.addView(save, lp);
        setContentView(root);
        paintSwatches();
        draw();
    }

    interface Pick { void on(int i); }

    void head(String t) {
        TextView v = new TextView(this);
        v.setText(t); v.setTextSize(16); v.setTextColor(0xFF8FD3FF);
        v.setPadding(0, dp(18), 0, dp(4));
        body.addView(v);
    }

    TextView note(String t) {
        TextView v = new TextView(this);
        v.setText(t); v.setTextSize(13); v.setPadding(0, dp(4), 0, dp(2));
        body.addView(v);
        return v;
    }

    void radios(String[] names, int cur, boolean row, Pick p) {
        RadioGroup g = new RadioGroup(this);
        g.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        for (int i = 0; i < names.length; i++) {
            RadioButton r = new RadioButton(this);
            r.setId(i + 1); r.setText(names[i]);
            r.setPadding(r.getPaddingLeft(), 0, dp(14), 0);
            g.addView(r);
        }
        g.check(cur + 1);
        g.setOnCheckedChangeListener((x, id) -> { if (id > 0) { p.on(id - 1); draw(); } });
        body.addView(g);
    }

    SeekBar bar(int max, int cur, Pick p) {
        SeekBar s = new SeekBar(this);
        s.setMax(max); s.setProgress(cur);
        s.setPadding(dp(16), dp(10), dp(16), dp(10));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int v, boolean user) { if (user) { p.on(v); draw(); } }
            public void onStartTrackingTouch(SeekBar b) { }
            public void onStopTrackingTouch(SeekBar b) { }
        });
        body.addView(s, new LinearLayout.LayoutParams(-1, -2));
        return s;
    }

    void paintSwatches() {
        swatches.removeAllViews();
        LinearLayout line = null;
        String nm = "สีผสมเอง " + String.format("#%06X", o.bg & 0xFFFFFF);
        for (int i = 0; i < COLORS.length; i++) {
            if (i % 6 == 0) { line = new LinearLayout(this); swatches.addView(line); }
            final int col = COLORS[i];
            boolean on = col == o.bg;
            if (on) nm = NAMES[i];
            GradientDrawable g = new GradientDrawable();
            g.setColor(col == WidgetOpt.NAVY ? 0xFF173A63 : col);
            g.setCornerRadius(dp(10));
            g.setStroke(dp(on ? 3 : 1), on ? 0xFFFF5C8A : 0xFF8A94A0);
            View v = new View(this);
            v.setBackground(g);
            v.setContentDescription(NAMES[i]);
            v.setOnClickListener(x -> { o.bg = col; paintSwatches(); draw(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
            lp.setMargins(0, dp(4), dp(10), dp(4));
            line.addView(v, lp);
        }
        colorName.setText("เลือกอยู่: " + nm);
    }

    void draw() {
        preview.removeAllViews();
        final PortWidget.Sum s = PortWidget.compute(this, o);
        View w = PortWidget.build(this, wid, o).apply(this, preview);
        preview.addView(w, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        ((ListView) w.findViewById(R.id.w_list)).setAdapter(new BaseAdapter() {
            public int getCount() { return s.rows.size(); }
            public Object getItem(int i) { return i; }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup p) { return PortWidget.row(WidgetConfig.this, s.rows.get(i), s, o).apply(WidgetConfig.this, p); }
        });
        View shield = new View(this); // the preview is only for looking
        shield.setClickable(true);
        preview.addView(shield, new FrameLayout.LayoutParams(-1, -1));
    }
}
