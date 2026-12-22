package com.dwhyng.allinorfold;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.List;

/** Supplies the scrollable rows of the widget. */
public class WidgetListService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        final int wid = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
        final Context c = getApplicationContext();
        return new RemoteViewsFactory() {
            List<PortWidget.Row> rows = new ArrayList<>();
            double total = 0, usd = 0;
            public void onCreate() { }
            public void onDataSetChanged() { PortWidget.Sum s = PortWidget.compute(c, wid); rows = s.rows; total = s.tv; usd = s.usd; }
            public void onDestroy() { rows.clear(); }
            public int getCount() { return rows.size(); }
            public RemoteViews getViewAt(int i) {
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_row);
                if (i >= rows.size()) return v;
                PortWidget.Row r = rows.get(i);
                v.setTextViewText(R.id.r_name, r.name);
                v.setTextViewText(R.id.r_share, total > 0 ? String.format(java.util.Locale.US, "%.0f%%", r.val / total * 100) : "");
                v.setTextViewText(R.id.r_val, PortWidget.money(r.val, usd));
                v.setTextViewText(R.id.r_pct, PortWidget.pct(r.val, r.cost));
                v.setTextColor(R.id.r_pct, r.val >= r.cost ? PortWidget.GREEN : PortWidget.PINK);
                v.setOnClickFillInIntent(R.id.r_root, new Intent());
                return v;
            }
            public RemoteViews getLoadingView() { return null; }
            public int getViewTypeCount() { return 1; }
            public long getItemId(int i) { return i; }
            public boolean hasStableIds() { return false; }
        };
    }
}
