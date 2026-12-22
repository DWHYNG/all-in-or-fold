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
import org.json.JSONArray;
import org.json.JSONObject;

public class PortWidget extends AppWidgetProvider {
    static final int GREEN = Color.parseColor("#6FE3B0");
    static final int PINK = Color.parseColor("#FF5C8A");
    static final int MUTED = Color.parseColor("#A9C1DA");

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, build(c));
    }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, PortWidget.class));
        for (int id : ids) m.updateAppWidget(id, build(c));
    }

    static RemoteViews build(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_port);
        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.w_root, pi);
        String raw = c.getSharedPreferences("aiof_widget", Context.MODE_PRIVATE).getString("data", "");
        try {
            JSONObject d = new JSONObject(raw);
            v.setTextViewText(R.id.w_at, d.optString("at", ""));
            v.setTextViewText(R.id.w_total, d.optString("total", "–") + " ฿");
            v.setTextViewText(R.id.w_pl, d.optString("pl", ""));
            v.setTextColor(R.id.w_pl, d.optBoolean("pos", true) ? GREEN : PINK);
            v.setTextViewText(R.id.w_year, d.optString("year", ""));
            SpannableStringBuilder sb = new SpannableStringBuilder();
            JSONArray ps = d.optJSONArray("ports");
            if (ps != null) for (int i = 0; i < ps.length(); i++) {
                JSONObject p = ps.getJSONObject(i);
                if (sb.length() > 0) sb.append("\n");
                sb.append(p.optString("n", "")).append("  ").append(p.optString("v", "")).append("  ");
                int st = sb.length();
                sb.append(p.optString("pl", ""));
                sb.setSpan(new ForegroundColorSpan(p.optBoolean("pos", true) ? GREEN : PINK), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            v.setTextViewText(R.id.w_ports, sb);
        } catch (Exception e) {
            v.setTextViewText(R.id.w_total, "เปิดแอปเพื่อโหลดข้อมูล");
            v.setTextViewText(R.id.w_pl, "");
            v.setTextViewText(R.id.w_year, "");
            v.setTextViewText(R.id.w_ports, "");
            v.setTextViewText(R.id.w_at, "");
        }
        return v;
    }
}
