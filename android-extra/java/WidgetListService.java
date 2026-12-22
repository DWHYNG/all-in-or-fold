package com.dwhyng.allinorfold;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

/** Supplies the scrollable rows of the widget. */
public class WidgetListService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        final int wid = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
        final Context c = getApplicationContext();
        return new RemoteViewsFactory() {
            WidgetOpt o = new WidgetOpt();
            PortWidget.Sum s = new PortWidget.Sum();
            public void onCreate() { }
            public void onDataSetChanged() { o = WidgetOpt.load(c, wid); s = PortWidget.compute(c, o); }
            public void onDestroy() {   }
            public int getCount() { return s.rows.size(); }
            public RemoteViews getViewAt(int i) {
                if (i >= s.rows.size()) return new RemoteViews(c.getPackageName(), R.layout.widget_row);
                RemoteViews v = PortWidget.row(c, s.rows.get(i), s, o);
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
