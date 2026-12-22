package com.dwhyng.allinorfold;

import android.content.Context;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "PortWidget")
public class WidgetPlugin extends Plugin {
    @PluginMethod
    public void update(PluginCall call) {
        String data = call.getString("data", "");
        Context c = getContext();
        c.getSharedPreferences("aiof_widget", Context.MODE_PRIVATE).edit().putString("data", data).apply();
        PortWidget.refreshAll(c);
        call.resolve();
    }
}
