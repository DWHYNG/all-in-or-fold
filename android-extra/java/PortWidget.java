package com.dwhyng.allinorfold;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public class PortWidget extends AppWidgetProvider {
    static final String REFRESH = "com.dwhyng.allinorfold.WIDGET_REFRESH";
    static final String TOGGLE = "com.dwhyng.allinorfold.WIDGET_CURRENCY";
    static final int GREEN = Color.parseColor("#6FE3B0");
    static final int PINK = Color.parseColor("#FF5C8A");
    static final DecimalFormat F0 = new DecimalFormat("#,##0"), F2 = new DecimalFormat("#,##0.00");

    /** Baht amount shown in the widget's chosen currency. */
    static String money(double thb, double usd) {
        if (usd <= 0) return F0.format(thb);
        double x = thb / usd;
        return (Math.abs(x) >= 100000 ? F0 : F2).format(x);
    }

    /** One line in the widget list. */
    static class Row { String name; double val, cost; Row(String n, double v, double c) { name = n; val = v; cost = c; } }

    static class Sum {
        String title = "🃏 All in or Fold", at = "", yl = "ลงทุนปีนี้";
        double tv, tc, inv, rate, usd; boolean ok; // usd > 0 means amounts are shown in USD
        List<Row> rows = new ArrayList<>();
    }

    static Sum compute(Context c, int wid) {
        Sum s = new Sum();
        String sel = Updater.prefs(c).getString("w_" + wid, "all");
        try {
            JSONObject d = new JSONObject(Updater.prefs(c).getString("data", ""));
            JSONObject fx = d.optJSONObject("fx");
            s.rate = fx == null ? 0 : fx.optDouble("USD", 0);
            if (s.rate <= 1) s.rate = 0;
            if (Updater.prefs(c).getBoolean("usd_" + wid, false)) s.usd = s.rate;
            JSONArray ports = d.getJSONArray("ports");
            Map<String, String> pname = new HashMap<>();
            Map<String, Double> pv = new HashMap<>(), pc = new HashMap<>();
            for (int i = 0; i < ports.length(); i++) {
                JSONObject p = ports.getJSONObject(i);
                pname.put(p.optString("id"), p.optString("n"));
                if (sel.equals("all") || sel.equals(p.optString("id"))) s.inv += p.optDouble("inv", 0);
            }
            Map<String, Row> bySym = new HashMap<>();
            JSONArray hold = d.getJSONArray("hold");
            for (int i = 0; i < hold.length(); i++) {
                JSONObject h = hold.getJSONObject(i);
                String pid = h.optString("pid", "main");
                double rate = "THB".equals(h.optString("cur", "THB")) || fx == null ? 1 : fx.optDouble(h.optString("cur"), 1);
                double val, cost = h.optDouble("cn", 0) * rate;
                if (h.optBoolean("m")) val = h.optDouble("v", cost);
                else { double p = h.optDouble("p", 0); val = p > 0 ? h.optDouble("u", 0) * p * rate : cost; }
                pv.put(pid, (pv.containsKey(pid) ? pv.get(pid) : 0.0) + val);
                pc.put(pid, (pc.containsKey(pid) ? pc.get(pid) : 0.0) + cost);
                if (sel.equals("all") || sel.equals(pid)) {
                    s.tv += val; s.tc += cost;
                    if (!sel.equals("all")) {
                        Row r = bySym.get(h.optString("s"));
                        if (r == null) bySym.put(h.optString("s"), new Row(h.optString("s"), val, cost));
                        else { r.val += val; r.cost += cost; }
                    }
                }
            }
            if (sel.equals("all")) {
                for (String id : pv.keySet()) s.rows.add(new Row(pname.containsKey(id) ? pname.get(id) : id, pv.get(id), pc.get(id)));
            } else s.rows.addAll(bySym.values());
            List<Row> keep = new ArrayList<>();
            for (Row r : s.rows) if (r.val > 0) keep.add(r);
            Collections.sort(keep, (a, b) -> Double.compare(b.val, a.val));
            s.rows = keep;
            s.title = sel.equals("all") ? "🃏 ทุกพอร์ต" : (pname.containsKey(sel) ? pname.get(sel) : "พอร์ตนี้ถูกลบแล้ว");
            s.at = d.optString("at", "");
            s.yl = d.optString("yl", "ลงทุนปีนี้");
            s.ok = true;
        } catch (Exception ignored) { }
        return s;
    }

    static String pct(double v, double c) { return String.format(Locale.US, "%+.1f%%", c > 0 ? (v - c) / c * 100 : 0); }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, build(c, id));
        m.notifyAppWidgetViewDataChanged(ids, R.id.w_list);
        PriceJob.schedule(c);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (TOGGLE.equals(i.getAction())) {
            int id = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return;
            String k = "usd_" + id;
            Updater.prefs(c).edit().putBoolean(k, !Updater.prefs(c).getBoolean(k, false)).apply();
            refreshAll(c);
        } else if (REFRESH.equals(i.getAction())) {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            for (int id : m.getAppWidgetIds(new ComponentName(c, PortWidget.class))) {
                RemoteViews v = build(c, id);
                v.setTextViewText(R.id.w_at, "กำลังอัปเดต…");
                m.updateAppWidget(id, v);
            }
            if (!PriceJob.runNow(c)) {
                final PendingResult pr = goAsync();
                final Context app = c.getApplicationContext();
                new Thread(() -> { Updater.refreshSafe(app); pr.finish(); }).start();
            }
        }
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        for (int id : ids) Updater.prefs(c).edit().remove("w_" + id).remove("usd_" + id).apply();
    }

    @Override
    public void onDisabled(Context c) { PriceJob.cancelAll(c); }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, PortWidget.class));
        for (int id : ids) m.updateAppWidget(id, build(c, id));
        m.notifyAppWidgetViewDataChanged(ids, R.id.w_list);
    }

    static RemoteViews build(Context c, int wid) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_port);
        Intent open = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent po = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.w_head, po);
        PendingIntent pt = PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        v.setPendingIntentTemplate(R.id.w_list, pt);
        Intent ref = new Intent(c, PortWidget.class).setAction(REFRESH);
        v.setOnClickPendingIntent(R.id.w_ref, PendingIntent.getBroadcast(c, 1, ref, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        Intent tog = new Intent(c, PortWidget.class).setAction(TOGGLE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid)
                .setData(Uri.parse("aiof://currency/" + wid));
        v.setOnClickPendingIntent(R.id.w_cur, PendingIntent.getBroadcast(c, 3, tog, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        Intent svc = new Intent(c, WidgetListService.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid);
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        v.setRemoteAdapter(R.id.w_list, svc);
        v.setEmptyView(R.id.w_list, R.id.w_empty);
        Sum s = compute(c, wid);
        v.setTextViewText(R.id.w_title, s.title);
        v.setTextViewText(R.id.w_at, s.at);
        if (s.ok) {
            v.setTextViewText(R.id.w_total, s.usd > 0 ? "$" + money(s.tv, s.usd) : F0.format(s.tv) + " ฿");
            v.setTextViewText(R.id.w_pl, (s.tv - s.tc >= 0 ? "+" : "") + money(s.tv - s.tc, s.usd) + " (" + String.format(Locale.US, "%.2f", s.tc > 0 ? (s.tv - s.tc) / s.tc * 100 : 0) + "%)");
            v.setTextColor(R.id.w_pl, s.tv >= s.tc ? GREEN : PINK);
            v.setTextViewText(R.id.w_year, s.yl + ": " + (s.usd > 0 ? "$" + money(s.inv, s.usd) : F0.format(s.inv) + " ฿"));
            v.setTextViewText(R.id.w_empty, "ยังไม่มีรายการ");
            v.setTextViewText(R.id.w_fx, s.usd > 0 ? "$1 = " + F2.format(s.rate) + " ฿" : "");
            v.setTextViewText(R.id.w_cur, s.usd > 0 ? "USD ⇄" : "THB ⇄");
            v.setViewVisibility(R.id.w_cur, s.rate > 0 ? View.VISIBLE : View.GONE);
        } else {
            v.setTextViewText(R.id.w_total, "เปิดแอปเพื่อโหลดข้อมูล");
            v.setTextViewText(R.id.w_pl, "");
            v.setTextViewText(R.id.w_year, "");
            v.setTextViewText(R.id.w_empty, "");
            v.setTextViewText(R.id.w_fx, "");
            v.setViewVisibility(R.id.w_cur, View.GONE);
        }
        return v;
    }
}
