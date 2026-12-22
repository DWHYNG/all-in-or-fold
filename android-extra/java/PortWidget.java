package com.dwhyng.allinorfold;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.RemoteViews;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public class PortWidget extends AppWidgetProvider {
    static final String REFRESH = "com.dwhyng.allinorfold.WIDGET_REFRESH";
    static final int GREEN = Color.parseColor("#6FE3B0");
    static final int PINK = Color.parseColor("#FF5C8A");

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, build(c, id));
        PriceJob.schedule(c);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (REFRESH.equals(i.getAction())) {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            for (int id : m.getAppWidgetIds(new ComponentName(c, PortWidget.class))) {
                RemoteViews v = build(c, id);
                v.setTextViewText(R.id.w_at, "กำลังอัปเดต…");
                m.updateAppWidget(id, v);
            }
            PriceJob.runNow(c);
        }
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        for (int id : ids) Updater.prefs(c).edit().remove("w_" + id).apply();
    }

    @Override
    public void onDisabled(Context c) { PriceJob.cancelAll(c); }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, PortWidget.class))) m.updateAppWidget(id, build(c, id));
    }

    static final DecimalFormat F0 = new DecimalFormat("#,##0");
    static String pl(double v, double c) {
        return (v - c >= 0 ? "+" : "") + F0.format(v - c) + " (" + String.format(java.util.Locale.US, "%.2f", c > 0 ? (v - c) / c * 100 : 0) + "%)";
    }

    static RemoteViews build(Context c, int wid) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_port);
        Intent open = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        Intent ref = new Intent(c, PortWidget.class).setAction(REFRESH);
        v.setOnClickPendingIntent(R.id.w_ref, PendingIntent.getBroadcast(c, 1, ref, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        String sel = Updater.prefs(c).getString("w_" + wid, "all");
        try {
            JSONObject d = new JSONObject(Updater.prefs(c).getString("data", ""));
            JSONObject fx = d.optJSONObject("fx");
            JSONArray ports = d.getJSONArray("ports");
            Map<String, String> pname = new HashMap<>();
            Map<String, Double> pv = new HashMap<>(), pc = new HashMap<>();
            double inv = 0;
            for (int i = 0; i < ports.length(); i++) {
                JSONObject p = ports.getJSONObject(i);
                pname.put(p.optString("id"), p.optString("n"));
                if (sel.equals("all") || sel.equals(p.optString("id"))) inv += p.optDouble("inv", 0);
            }
            double tv = 0, tc = 0;
            List<Object[]> rows = new ArrayList<>();
            JSONArray hold = d.getJSONArray("hold");
            for (int i = 0; i < hold.length(); i++) {
                JSONObject h = hold.getJSONObject(i);
                String pid = h.optString("pid", "main");
                double rate = "THB".equals(h.optString("cur", "THB")) || fx == null ? 1 : fx.optDouble(h.optString("cur"), 1);
                double val, cost = h.optDouble("cn", 0) * rate;
                if (h.optBoolean("m")) val = h.optDouble("v", cost);
                else { double p = h.optDouble("p", 0); val = p > 0 ? h.optDouble("u", 0) * p * rate : cost; }
                pv.put(pid, pv.getOrDefault(pid, 0.0) + val);
                pc.put(pid, pc.getOrDefault(pid, 0.0) + cost);
                if (sel.equals("all") || sel.equals(pid)) {
                    tv += val; tc += cost;
                    if (!sel.equals("all")) rows.add(new Object[]{h.optString("s"), val, cost});
                }
            }
            if (sel.equals("all")) for (String id : pv.keySet()) rows.add(new Object[]{pname.containsKey(id) ? pname.get(id) : id, pv.get(id), pc.get(id)});
            Collections.sort(rows, (a, b) -> Double.compare((double) b[1], (double) a[1]));
            v.setTextViewText(R.id.w_title, sel.equals("all") ? "🃏 ทุกพอร์ต" : (pname.containsKey(sel) ? pname.get(sel) : "พอร์ตนี้ถูกลบแล้ว"));
            v.setTextViewText(R.id.w_at, d.optString("at", ""));
            v.setTextViewText(R.id.w_total, F0.format(tv) + " ฿");
            v.setTextViewText(R.id.w_pl, pl(tv, tc));
            v.setTextColor(R.id.w_pl, tv >= tc ? GREEN : PINK);
            v.setTextViewText(R.id.w_year, d.optString("yl", "ลงทุนปีนี้") + ": " + F0.format(inv) + " ฿");
            SpannableStringBuilder sb = new SpannableStringBuilder();
            int n = 0;
            for (Object[] r : rows) {
                double rv = (double) r[1], rc = (double) r[2];
                if (rv <= 0 || n++ >= 4) continue;
                if (sb.length() > 0) sb.append("\n");
                sb.append((String) r[0]).append("  ").append(F0.format(rv)).append("  ");
                int st = sb.length();
                sb.append(String.format(java.util.Locale.US, "%+.1f%%", rc > 0 ? (rv - rc) / rc * 100 : 0));
                sb.setSpan(new ForegroundColorSpan(rv >= rc ? GREEN : PINK), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            v.setTextViewText(R.id.w_ports, sb);
        } catch (Exception e) {
            v.setTextViewText(R.id.w_title, "🃏 All in or Fold");
            v.setTextViewText(R.id.w_total, "เปิดแอปเพื่อโหลดข้อมูล");
            v.setTextViewText(R.id.w_pl, "");
            v.setTextViewText(R.id.w_year, "");
            v.setTextViewText(R.id.w_ports, "");
            v.setTextViewText(R.id.w_at, "");
        }
        return v;
    }
}
