package com.dwhyng.allinorfold;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Fetches latest prices for every holding the app handed over, then redraws the widgets. */
public class Updater {
    static final String UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("aiof_widget", Context.MODE_PRIVATE); }

    static String get(String u) throws Exception {
        String sep = u.contains("?") ? "&" : "?";
        HttpURLConnection h = (HttpURLConnection) new URL(u + sep + "_=" + System.currentTimeMillis()).openConnection();
        h.setConnectTimeout(10000); h.setReadTimeout(12000);
        h.setRequestProperty("User-Agent", UA);
        h.setRequestProperty("Accept", "application/json,text/plain,*/*");
        try {
            if (h.getResponseCode() / 100 != 2) return null;
            BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder(); String ln;
            while ((ln = r.readLine()) != null) sb.append(ln);
            return sb.toString();
        } finally { h.disconnect(); }
    }

    static long isoMs(String s) {
        if (s == null || s.isEmpty()) return 0;
        String[] fm = {"yyyy-MM-dd'T'HH:mm:ss.SSSZ", "yyyy-MM-dd'T'HH:mm:ssZ"};
        for (String f : fm) try { return new SimpleDateFormat(f, Locale.US).parse(s).getTime(); } catch (Exception ignored) { }
        return 0;
    }

    static double parse(String k, String body) throws Exception {
        JSONObject j = new JSONObject(body);
        if ("f".equals(k)) {
            JSONObject d = j.optJSONObject("data");
            return d == null ? 0 : d.optDouble("value", 0);
        }
        if ("w".equals(k)) {
            double c = j.optDouble("close", 0), pp = j.optDouble("pPrice", 0);
            long mt = isoMs(j.optString("mkTradeTime")), tt = isoMs(j.optString("tradeTime"));
            if (pp > 0 && mt > 0 && tt > mt) return pp;
            return c;
        }
        JSONObject res = j.getJSONObject("chart").getJSONArray("result").getJSONObject(0);
        JSONObject m = res.getJSONObject("meta");
        double rp = m.optDouble("regularMarketPrice", 0);
        long rt = m.optLong("regularMarketTime", 0);
        JSONArray ts = res.optJSONArray("timestamp");
        JSONArray cl = null;
        try { cl = res.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0).getJSONArray("close"); } catch (Exception ignored) { }
        if (ts != null && cl != null) for (int i = Math.min(ts.length(), cl.length()) - 1; i >= 0; i--) {
            double v = cl.optDouble(i, 0);
            if (v > 0 && !Double.isNaN(v) && ts.optLong(i) >= rt) { if (ts.optLong(i) > rt + 60) return v; break; }
        }
        return rp;
    }

    static synchronized void refresh(Context c) throws Exception {
        String raw = prefs(c).getString("data", "");
        if (raw.isEmpty()) return;
        JSONObject d = new JSONObject(raw);
        JSONArray hold = d.optJSONArray("hold");
        Map<String, Double> got = new HashMap<>();
        if (hold != null) for (int i = 0; i < hold.length(); i++) {
            JSONObject h = hold.getJSONObject(i);
            String url = h.optString("url", "");
            if (url.isEmpty() || h.optBoolean("m")) continue;
            Double np = got.get(url);
            if (np == null) {
                np = 0.0;
                try { String b = get(url); if (b != null) np = parse(h.optString("k"), b); } catch (Exception ignored) { }
                got.put(url, np);
            }
            double old = h.optDouble("p", 0);
            if (np > 0 && (old <= 0 || (np / old < 3 && np / old > 1.0 / 3))) h.put("p", np);
        }
        JSONObject fx = d.optJSONObject("fx");
        if (fx != null) {
            Iterator<String> it = fx.keys();
            java.util.List<String> keys = new java.util.ArrayList<>();
            while (it.hasNext()) keys.add(it.next());
            for (String cur : keys) {
                try {
                    String b = get("https://query1.finance.yahoo.com/v8/finance/chart/" + cur + "THB=X?range=1d&interval=1d");
                    if (b != null) {
                        double r = new JSONObject(b).getJSONObject("chart").getJSONArray("result").getJSONObject(0).getJSONObject("meta").optDouble("regularMarketPrice", 0);
                        double old = fx.optDouble(cur, 0);
                        if (r > 0 && (old <= 0 || (r / old < 1.5 && r / old > 0.66))) fx.put(cur, r);
                    }
                } catch (Exception ignored) { }
            }
        }
        if (!got.isEmpty() || fx != null) d.put("at", new SimpleDateFormat("d/M HH:mm", Locale.US).format(new Date()));
        prefs(c).edit().putString("data", d.toString()).apply();
        PortWidget.refreshAll(c);
    }
}
