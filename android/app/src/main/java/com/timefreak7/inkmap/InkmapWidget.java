package com.timefreak7.inkmap;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

/** The map of places visited, zoomed to them. The page sends the shapes ready to draw (src/widgetMap.js). The class keeps its old name, so a placed widget stays. */
public class InkmapWidget extends WidgetKit {
    public InkmapWidget() { super(330, 160); }
    @Override String home() { return "inkmap://open/globe"; }
    @Override void draw(Pen p, JSONObject data, Context c) {
        int sea = p.col("#d3e9ec", "#0b2433"), text = p.col("#07302f", "#ffffff"), soft = p.col("#2c5a5c", "#b8d2d8");
        p.ground(330, 160, 26, sea);
        JSONObject map = data.optJSONObject("world");
        if (map == null) { p.empty(330, 160, "Inkmap"); return; }
        Widgets.shapes(p, map, sea, .7f);
        JSONArray dots = list(map, "dots");
        for (int i = 0; i < dots.length(); i++) {
            JSONArray d = dots.optJSONArray(i);
            p.circle((float) d.optDouble(0), (float) d.optDouble(1), 2.6f, p.col("#ff7a59", "#ffffff"));
        }
        int countries = data.optInt("countries"), cities = data.optInt("cities");
        String a = countries == 1 ? "country" : "countries", b = cities == 1 ? "city" : "cities";
        count(p, 116, "" + countries, a, text, soft, sea);
        count(p, 146, "" + cities, b, text, soft, sea);
        int on = p.col("#ffffff", "#00382f");
        p.rect(230, 14, 86, 34, 17, p.col("#0b6b62", "#5ee0c8"));
        p.icon("plus", 236, 22, 18, on);
        p.text(282, 36, "Add city", 12.5f, 800, on, 0, 62);
        p.tap(222, 4, 108, 54, "inkmap://open/add", "Add a city");
        p.says = "Inkmap, " + countries + " " + a + " and " + cities + " " + b;
    }
    /** With an edge of sea around the letters, as on a printed map: there can be land behind them. */
    private static void count(Pen p, float y, String n, String what, int text, int soft, int sea) {
        for (int i = 0; i <= 12; i++) {
            float dx = i == 12 ? 0 : (float) Math.cos(i * Math.PI / 6) * 2, dy = i == 12 ? 0 : (float) Math.sin(i * Math.PI / 6) * 2;
            float wide = p.text(17 + dx, y + dy, n, 30, 800, i == 12 ? text : sea, -1, 110);
            p.text(22 + wide + dx, y + dy, what, 13, 700, i == 12 ? soft : sea, -1, 80);
        }
    }
}
