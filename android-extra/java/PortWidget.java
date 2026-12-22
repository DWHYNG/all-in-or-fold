package com.dwhyng.allinorfold;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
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
    static final DecimalFormat F0 = new DecimalFormat("#,##0"), F2 = new DecimalFormat("#,##0.00");

    /** Baht amount shown in the widget's chosen currency. */
    static String money(double thb, double usd) {
        if (usd <= 0) return F0.format(thb);
        double x = thb / usd;
        return (Math.abs(x) >= 100000 ? F0 : F2).format(x);
    }

    /** One line in the widget list. */
    static class Row {
        String name, cur = "THB"; double val, cost, price, units;
        Row(String n, double v, double c) { name = n; val = v; cost = c; }
    }

    static class Sum {
        String title = "🃏 All in or Fold", at = "", yl = "ลงทุนปีนี้";
        double tv, tc, inv, rate, usd; boolean ok; // usd > 0 means amounts are shown in USD
        List<Row> rows = new ArrayList<>();
    }

    static Sum compute(Context c, WidgetOpt o) {
        Sum s = new Sum();
        String sel = o.port;
        try {
            JSONObject d = new JSONObject(Updater.prefs(c).getString("data", ""));
            JSONObject fx = d.optJSONObject("fx");
            s.rate = fx == null ? 0 : fx.optDouble("USD", 0);
            if (s.rate <= 1) s.rate = 0;
            if (o.usd) s.usd = s.rate;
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
                        if (r == null) bySym.put(h.optString("s"), r = new Row(h.optString("s"), val, cost));
                        else { r.val += val; r.cost += cost; }
                        if (!h.optBoolean("m")) { r.units += h.optDouble("u", 0); r.price = h.optDouble("p", 0); r.cur = h.optString("cur", "THB"); }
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
        for (int id : ids) WidgetOpt.forget(c, id);
    }

    @Override
    public void onDisabled(Context c) { PriceJob.cancelAll(c); }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, PortWidget.class));
        for (int id : ids) m.updateAppWidget(id, build(c, id));
        m.notifyAppWidgetViewDataChanged(ids, R.id.w_list);
    }

    static RemoteViews build(Context c, int wid) { return build(c, wid, WidgetOpt.load(c, wid)); }

    static RemoteViews build(Context c, int wid, WidgetOpt o) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_port);
        int fl = Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP;
        int im = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        v.setOnClickPendingIntent(R.id.w_head, PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).setFlags(fl), im));
        v.setPendingIntentTemplate(R.id.w_list, PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class).setFlags(fl),
                (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0) | PendingIntent.FLAG_UPDATE_CURRENT));
        v.setOnClickPendingIntent(R.id.w_ref, PendingIntent.getBroadcast(c, 1, new Intent(c, PortWidget.class).setAction(REFRESH), im));
        v.setOnClickPendingIntent(R.id.w_cur, PendingIntent.getBroadcast(c, 3, new Intent(c, PortWidget.class).setAction(TOGGLE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid).setData(Uri.parse("aiof://currency/" + wid)), im));
        v.setOnClickPendingIntent(R.id.w_set, PendingIntent.getActivity(c, 4, new Intent(c, WidgetConfig.class)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid).setData(Uri.parse("aiof://settings/" + wid))
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK), im));
        Intent svc = new Intent(c, WidgetListService.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid);
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        v.setRemoteAdapter(R.id.w_list, svc);
        v.setEmptyView(R.id.w_list, R.id.w_empty);

        v.setImageViewResource(R.id.w_bg, o.bg == WidgetOpt.NAVY ? R.drawable.widget_bg : R.drawable.widget_solid);
        v.setInt(R.id.w_bg, "setColorFilter", o.bg == WidgetOpt.NAVY ? 0 : (0xFF000000 | o.bg));
        v.setInt(R.id.w_bg, "setImageAlpha", o.opacity * 255 / 100);
        for (int id : new int[]{R.id.w_title, R.id.w_at, R.id.w_year, R.id.w_fx, R.id.w_empty, R.id.w_ref, R.id.w_set}) v.setTextColor(id, o.muted());
        v.setTextColor(R.id.w_total, o.ink());
        v.setTextColor(R.id.w_cur, o.ink());

        Sum s = compute(c, o);
        v.setTextViewText(R.id.w_title, s.title);
        v.setTextViewText(R.id.w_at, s.at);
        boolean cols = s.ok && o.head && !o.cols.isEmpty() && !s.rows.isEmpty();
        v.setViewVisibility(R.id.w_cols, cols ? View.VISIBLE : View.GONE);
        if (cols) {
            v.removeAllViews(R.id.w_cols);
            RemoteViews h = new RemoteViews(c.getPackageName(), R.layout.widget_row_head);
            h.setTextViewText(R.id.r_name, o.port.equals("all") ? "พอร์ต" : "ชื่อ");
            h.setTextColor(R.id.r_name, o.muted());
            for (int i = 0; i < WidgetOpt.COLS.length; i++) {
                h.setViewVisibility(COL_ID[i], o.cols.contains(WidgetOpt.COLS[i]) ? View.VISIBLE : View.GONE);
                h.setTextColor(COL_ID[i], o.muted());
            }
            v.addView(R.id.w_cols, h);
        }
        if (s.ok) {
            v.setTextViewText(R.id.w_total, s.usd > 0 ? "$" + money(s.tv, s.usd) : F0.format(s.tv) + " ฿");
            v.setTextViewText(R.id.w_pl, signed(s.tv - s.tc, s.usd) + " (" + String.format(Locale.US, "%.2f", s.tc > 0 ? (s.tv - s.tc) / s.tc * 100 : 0) + "%)");
            v.setTextColor(R.id.w_pl, s.tv >= s.tc ? o.up() : o.down());
            v.setTextViewText(R.id.w_year, s.yl + ": " + (s.usd > 0 ? "$" + money(s.inv, s.usd) : F0.format(s.inv) + " ฿"));
            v.setTextViewText(R.id.w_empty, "ยังไม่มีรายการ");
            v.setTextViewText(R.id.w_fx, s.usd > 0 ? "$1 = " + F2.format(s.rate) + " ฿" : "");
            v.setTextViewText(R.id.w_cur, s.usd > 0 ? "USD ⇄" : "THB ⇄");
            v.setViewVisibility(R.id.w_cur, s.rate > 0 ? View.VISIBLE : View.GONE);
        } else {
            v.setTextViewText(R.id.w_total, "เปิดแอปเพื่อโหลดข้อมูล");
            for (int id : new int[]{R.id.w_pl, R.id.w_year, R.id.w_empty, R.id.w_fx}) v.setTextViewText(id, "");
            v.setViewVisibility(R.id.w_cur, View.GONE);
        }
        return v;
    }

    static final int[] COL_ID = {R.id.r_share, R.id.r_price, R.id.r_units, R.id.r_cost, R.id.r_val, R.id.r_pl, R.id.r_pct};

    static String signed(double thb, double usd) { return (thb >= 0 ? "+" : "") + money(thb, usd); }

    static RemoteViews row(Context c, Row r, Sum s, WidgetOpt o) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_row);
        int pc = r.val >= r.cost ? o.up() : o.down();
        String[] t = {
            s.tv > 0 ? String.format(Locale.US, "%.0f%%", r.val / s.tv * 100) : "",
            r.price > 0 ? ("USD".equals(r.cur) ? "$" : "") + new DecimalFormat(r.price < 100 && !"USD".equals(r.cur) ? "#,##0.00##" : "#,##0.00").format(r.price) : "–",
            r.units > 0 ? new DecimalFormat(r.units >= 1000 ? "#,##0" : "#,##0.##").format(r.units) : "–",
            money(r.cost, s.usd), money(r.val, s.usd), signed(r.val - r.cost, s.usd), pct(r.val, r.cost)};
        int[] col = {o.muted(), o.ink(), o.muted(), o.muted(), o.ink(), pc, pc};
        v.setTextViewText(R.id.r_name, r.name);
        v.setTextColor(R.id.r_name, o.ink());
        for (int i = 0; i < COL_ID.length; i++) {
            v.setViewVisibility(COL_ID[i], o.cols.contains(WidgetOpt.COLS[i]) ? View.VISIBLE : View.GONE);
            v.setTextViewText(COL_ID[i], t[i]);
            v.setTextColor(COL_ID[i], col[i]);
        }
        return v;
    }
}
