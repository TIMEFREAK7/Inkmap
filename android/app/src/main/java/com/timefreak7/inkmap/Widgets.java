package com.timefreak7.inkmap;

import android.content.Context;
import org.json.JSONObject;

public final class Widgets {
    static final Class<?>[] ALL = { InkmapWidget.class, India.class };
    static final String[][] SHORTCUTS = {
        { "add", "Add a city", "plus", "inkmap://open/add" },
        { "boarding", "Scan boarding pass", "plane", "inkmap://open/boarding" },
        { "postcard", "Make a postcard", "photoCard", "inkmap://open/postcard" },
        { "stats", "Stats", "chart", "inkmap://open/stats" } };

    static void shapes(WidgetKit.Pen p, JSONObject map, int sea, float border) {
        String land = map.optString("land"), seen = map.optString("seen");
        p.fill(land, p.col("#a7c3c4", "#34505e"));
        p.line(land, sea, border);
        p.fill(seen, p.col("#0b6b62", "#5ee0c8"));
        p.line(seen, sea, border);
    }

    /** India's states and union territories. */
    public static class India extends WidgetKit {
        public India() { super(158, 160); }
        @Override String home() { return "inkmap://open/india"; }
        @Override void draw(Pen p, JSONObject data, Context c) {
            int sea = p.col("#d3e9ec", "#0b2433");
            p.ground(158, 160, 26, sea);
            JSONObject map = data.optJSONObject("india");
            if (map == null) { p.empty(158, 160, "Inkmap"); return; }
            shapes(p, map, sea, .6f);
            p.text(14, 128, "" + map.optInt("n"), 32, 800, p.col("#07302f", "#ffffff"), -1, 46);
            p.text(14, 146, "of " + map.optInt("of"), 12.5f, 700, p.col("#2c5a5c", "#b8d2d8"), -1, 46);
            p.says = "India, " + map.optInt("n") + " of " + map.optInt("of") + " states and territories";
        }
    }
}
