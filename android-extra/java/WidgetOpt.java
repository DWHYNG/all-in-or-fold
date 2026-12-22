package com.dwhyng.allinorfold;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Per-widget settings chosen on the settings screen. */
class WidgetOpt {
    static final String[] COLS = {"share", "price", "units", "cost", "val", "pl", "pct"};
    static final String[] COL_LABEL = {"สัดส่วนในพอร์ต %", "ราคาล่าสุด", "จำนวนหน่วย", "ต้นทุน", "มูลค่า", "กำไร/ขาดทุน (เงิน)", "กำไร/ขาดทุน %"};
    static final int MAX_COLS = 4;
    static final int NAVY = 0; // the original gradient

    String port = "all";
    boolean usd = false, head = true;
    List<String> cols = new ArrayList<>(Arrays.asList("share", "val", "pct"));
    int bg = NAVY, opacity = 100, text = 0; // text: 0 auto, 1 white, 2 black

    static WidgetOpt load(Context c, int wid) {
        SharedPreferences p = Updater.prefs(c);
        WidgetOpt o = new WidgetOpt();
        o.port = p.getString("w_" + wid, "all");
        o.usd = p.getBoolean("usd_" + wid, false);
        o.head = p.getBoolean("hd_" + wid, true);
        o.bg = p.getInt("bg_" + wid, NAVY);
        o.opacity = p.getInt("op_" + wid, 100);
        o.text = p.getInt("tx_" + wid, 0);
        String cs = p.getString("cols_" + wid, null);
        if (cs != null) {
            o.cols.clear();
            for (String k : cs.split(",")) if (!k.isEmpty()) o.cols.add(k);
        }
        return o;
    }

    void save(Context c, int wid) {
        StringBuilder sb = new StringBuilder();
        for (String k : cols) sb.append(k).append(',');
        Updater.prefs(c).edit().putString("w_" + wid, port).putBoolean("usd_" + wid, usd).putBoolean("hd_" + wid, head)
                .putInt("bg_" + wid, bg).putInt("op_" + wid, opacity).putInt("tx_" + wid, text)
                .putString("cols_" + wid, sb.toString()).apply();
    }

    static void forget(Context c, int wid) {
        SharedPreferences.Editor e = Updater.prefs(c).edit();
        for (String k : new String[]{"w_", "usd_", "hd_", "bg_", "op_", "tx_", "cols_"}) e.remove(k + wid);
        e.apply();
    }

    boolean darkText() {
        if (text != 0) return text == 2;
        if (bg == NAVY || opacity < 35) return false;
        return 0.299 * Color.red(bg) + 0.587 * Color.green(bg) + 0.114 * Color.blue(bg) > 150;
    }

    int ink() { return darkText() ? 0xFF10202F : 0xFFFFFFFF; }
    int muted() { return darkText() ? 0xFF4A5A6B : (bg == NAVY && opacity > 60 ? 0xFFA9C1DA : 0xFFDCE4EC); }
    int up() { return darkText() ? 0xFF087F5B : 0xFF6FE3B0; }
    int down() { return darkText() ? 0xFFC2255C : 0xFFFF7A9F; }
}
