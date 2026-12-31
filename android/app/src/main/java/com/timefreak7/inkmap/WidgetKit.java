package com.timefreak7.inkmap;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Home-screen widgets drawn as pictures, with invisible buttons on top. Master copy: widget-kit/ on the SSD;
 * change it there and run widget-kit/sync.mjs, not here.
 * The app saves what the widgets need (save), because a widget cannot open the app's own data.
 */
public abstract class WidgetKit extends AppWidgetProvider {
    static final String PREFS = "widget_kit";
    private static final String KEY = "do:";
    private static final int TAPS = 16;
    private static Typeface font;

    final int w, h;
    /** Size in dp on a four-column home screen. */
    WidgetKit(int w, int h) { this.w = w; this.h = h; }

    /** Draws the widget and places its buttons. data is what the app saved last, empty when it never did. */
    abstract void draw(Pen p, JSONObject data, Context c);
    /** Where a tap beside the buttons goes: a link the app knows, "app:" and another app's id, or "" to just open. */
    String home() { return ""; }
    /** A button that works on the widget itself (its go starts with "do:"). */
    void press(Context c, String what) {}

    /* ---- what the app saved */
    static void save(Context c, Class<?>[] all, String json) {
        c.getSharedPreferences(PREFS, 0).edit().putString("data", json).apply();
        redraw(c, all);
    }
    static JSONObject data(Context c) {
        try { return new JSONObject(c.getSharedPreferences(PREFS, 0).getString("data", "{}")); } catch (Exception e) { return new JSONObject(); }
    }
    /** Changes one saved value from the widget itself; null removes it. */
    static void put(Context c, String key, Object value) {
        try { c.getSharedPreferences(PREFS, 0).edit().putString("data", data(c).put(key, value).toString()).apply(); } catch (JSONException e) { throw new IllegalStateException(e); }
    }
    static String day(int plus) {
        Calendar d = Calendar.getInstance();
        d.add(Calendar.DATE, plus);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d.getTime());
    }
    static JSONObject today(JSONObject data) { JSONObject d = data.optJSONObject("days"); return d == null ? null : d.optJSONObject(day(0)); }
    static String date(String pattern) { return new SimpleDateFormat(pattern, Locale.ENGLISH).format(new Date()); }

    /* ---- Android's side */
    static void redraw(Context c, Class<?>[] all) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (Class<?> k : all) {
            int[] ids = m.getAppWidgetIds(new ComponentName(c, k));
            if (ids.length == 0) continue;
            try { ((WidgetKit) k.getDeclaredConstructor().newInstance()).onUpdate(c, m, ids); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        }
    }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) { Bundle o = m.getAppWidgetOptions(id); m.updateAppWidget(id, views(c, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))); }
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { onUpdate(c, m, new int[] { id }); }
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (a != null && a.startsWith(KEY)) { press(c, a.substring(KEY.length())); redraw(c, new Class<?>[] { getClass() }); } else super.onReceive(c, i);
    }

    RemoteViews views(Context c, int roomW, int roomH) {
        float s = roomW <= 0 || roomH <= 0 ? 1 : Math.max(.5f, Math.min(1.6f, Math.min((float) roomW / w, (float) roomH / h)));
        RemoteViews v = new RemoteViews(c.getPackageName(), id(c, "layout", "widget_canvas"));
        int img = id(c, "id", "w_img"), box = id(c, "id", "w_box");
        Pen p;
        if (Build.VERSION.SDK_INT >= 31) {
            Pen light = picture(c, s, false);
            p = picture(c, s, true);
            v.setIcon(img, "setImageIcon", Icon.createWithBitmap(light.bitmap), Icon.createWithBitmap(p.bitmap));
            v.setViewLayoutWidth(box, w * s, TypedValue.COMPLEX_UNIT_DIP);
            v.setViewLayoutHeight(box, h * s, TypedValue.COMPLEX_UNIT_DIP);
        } else {
            p = picture(c, s, (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
            v.setImageViewBitmap(img, p.bitmap);
        }
        v.setContentDescription(box, p.says);
        v.setOnClickPendingIntent(box, open(c, home(), 0));
        // Buttons can only be placed on Android 12 and newer. Before that the whole widget opens the app.
        for (int i = 0; i < TAPS; i++) {
            int t = id(c, "id", "w_t" + i);
            boolean on = i < p.taps.size() && Build.VERSION.SDK_INT >= 31;
            v.setViewVisibility(t, on ? View.VISIBLE : View.GONE);
            if (!on) continue;
            Tap a = p.taps.get(i);
            v.setViewLayoutMargin(t, RemoteViews.MARGIN_LEFT, a.x * s, TypedValue.COMPLEX_UNIT_DIP);
            v.setViewLayoutMargin(t, RemoteViews.MARGIN_TOP, a.y * s, TypedValue.COMPLEX_UNIT_DIP);
            v.setViewLayoutWidth(t, a.w * s, TypedValue.COMPLEX_UNIT_DIP);
            v.setViewLayoutHeight(t, a.h * s, TypedValue.COMPLEX_UNIT_DIP);
            v.setContentDescription(t, a.label);
            v.setOnClickPendingIntent(t, a.go.startsWith(KEY) ? PendingIntent.getBroadcast(c, 0, new Intent(c, getClass()).setAction(a.go), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT) : open(c, a.go, i + 1));
        }
        return v;
    }
    private Pen picture(Context c, float s, boolean dark) {
        float k = s * c.getResources().getDisplayMetrics().density;
        Bitmap b = Bitmap.createBitmap(Math.round(w * k), Math.round(h * k), Bitmap.Config.ARGB_8888);
        Pen p = new Pen(b, c, dark, k);
        draw(p, data(c), c);
        return p;
    }
    private PendingIntent open(Context c, String go, int code) {
        return PendingIntent.getActivity(c, code, link(c, getClass().getPackage().getName(), go), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    /** pkg is where the code lives: a test build has another application id but the same classes. */
    private static Intent link(Context c, String pkg, String go) {
        Intent i = new Intent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (go.startsWith("app:")) return i.setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(go.substring(4), go.substring(4) + ".MainActivity");
        i.setClassName(c, pkg + ".MainActivity");
        return go.isEmpty() ? i.setAction(Intent.ACTION_MAIN) : i.setAction(Intent.ACTION_VIEW).setData(Uri.parse(go));
    }
    /** Long-press menu of the app's icon. Each row: id, label, icon, link. */
    static void shortcuts(Context c, String colour, String[][] rows) {
        List<ShortcutInfo> all = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            Bitmap b = Bitmap.createBitmap(324, 324, Bitmap.Config.ARGB_8888);
            Pen p = new Pen(b, c, false, 3);
            p.rect(0, 0, 108, 108, 0, Pen.hex(colour));
            p.icon(rows[i][2], 32, 32, 44, 0xffffffff);
            all.add(new ShortcutInfo.Builder(c, rows[i][0]).setShortLabel(rows[i][1]).setRank(i).setIcon(Icon.createWithAdaptiveBitmap(b)).setIntent(link(c, WidgetKit.class.getPackage().getName(), rows[i][3])).build());
        }
        try { c.getSystemService(ShortcutManager.class).setDynamicShortcuts(all); } catch (IllegalStateException | IllegalArgumentException ignored) {} // the launcher is busy or takes fewer: the app works without them
    }
    private static int id(Context c, String type, String name) { return c.getResources().getIdentifier(name, type, c.getPackageName()); }

    static class Tap { float x, y, w, h; String go, label; }

    /** The drawing calls, in dp, in the shape of the SVG the widgets were designed in. */
    static class Pen {
        final Bitmap bitmap; final Canvas g; final boolean dark; final List<Tap> taps = new ArrayList<>(); String says = "";
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); private final Context c;
        Pen(Bitmap b, Context c, boolean dark, float k) {
            bitmap = b; g = new Canvas(b); this.c = c; this.dark = dark; g.scale(k, k);
            if (font == null) try { font = Typeface.createFromAsset(c.getAssets(), "widget-font.ttf"); } catch (RuntimeException e) { font = Typeface.DEFAULT; }
        }
        int col(String light, String night) { return hex(dark ? night : light); }
        static int hex(String s) { long v = Long.parseLong(s.substring(1), 16); return s.length() == 7 ? (int) (0xff000000L | v) : (int) ((v & 0xff) << 24 | v >> 8); } // #rrggbb or #rrggbbaa, as in CSS
        private Paint ink(int colour, Paint.Style st) { paint.reset(); paint.setFlags(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); paint.setColor(colour); paint.setStyle(st); return paint; }
        /** Ground with round corners; everything after it stays inside. */
        void ground(float w, float h, float r, int colour) { Path p = new Path(); p.addRoundRect(new RectF(0, 0, w, h), r, r, Path.Direction.CW); g.drawPath(p, ink(colour, Paint.Style.FILL)); g.clipPath(p); }
        void rect(float x, float y, float w, float h, float r, int colour) { g.drawRoundRect(new RectF(x, y, x + w, y + h), r, r, ink(colour, Paint.Style.FILL)); }
        void oval(float x, float y, float rx, float ry, float turn, int colour) { g.save(); g.rotate(turn, x, y); g.drawOval(new RectF(x - rx, y - ry, x + rx, y + ry), ink(colour, Paint.Style.FILL)); g.restore(); }
        void circle(float x, float y, float r, int colour) { g.drawCircle(x, y, r, ink(colour, Paint.Style.FILL)); }
        void ring(float x, float y, float r, int colour, float wide) { ink(colour, Paint.Style.STROKE).setStrokeWidth(wide); g.drawCircle(x, y, r, paint); }
        void fill(String d, int colour) { fill(path(d), colour); }
        void fill(Path d, int colour) { g.drawPath(d, ink(colour, Paint.Style.FILL)); }
        void line(String d, int colour, float wide, float... dash) { line(path(d), colour, wide, dash); }
        void line(Path d, int colour, float wide, float... dash) {
            Paint p = ink(colour, Paint.Style.STROKE); p.setStrokeWidth(wide); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            if (dash.length > 0) p.setPathEffect(new DashPathEffect(dash, 0));
            g.drawPath(d, p);
        }
        /** align: -1 starts at x, 0 is centred, 1 ends at x. room: the most dp it may take; it is cut with dots there. */
        float text(float x, float y, String s, float size, int weight, int colour, int align, float room) { return text(x, y, s, size, weight, colour, align, room, font); }
        float text(float x, float y, String s, float size, int weight, int colour, int align, float room, Typeface face) {
            Paint p = ink(colour, Paint.Style.FILL); p.setTextSize(size); p.setTypeface(face);
            if (face == font && Build.VERSION.SDK_INT >= 26) p.setFontVariationSettings("'wght' " + weight);
            p.setTextAlign(align < 0 ? Paint.Align.LEFT : align > 0 ? Paint.Align.RIGHT : Paint.Align.CENTER);
            if (p.measureText(s) > room) { int n = s.length(); while (n > 1 && p.measureText(s.substring(0, n).trim() + "…") > room) n--; s = s.substring(0, n).trim() + "…"; }
            g.drawText(s, x, y, p);
            return p.measureText(s);
        }
        /** The same, but a long text gets smaller first, down to least. */
        float fit(float x, float y, String s, float size, float least, int weight, int colour, int align, float room) {
            Paint p = ink(colour, Paint.Style.FILL); p.setTypeface(font); p.setTextSize(size);
            if (Build.VERSION.SDK_INT >= 26) p.setFontVariationSettings("'wght' " + weight);
            while (size > least && p.measureText(s) > room) p.setTextSize(size -= 1);
            return text(x, y, s, size, weight, colour, align, room);
        }
        void at(float x, float y, float s, Runnable inner) { g.save(); g.translate(x, y); g.scale(s, s); inner.run(); g.restore(); }
        void icon(String name, float x, float y, float size, int colour) { at(x, y, size / 24, () -> Icons.draw(this, name, colour)); }
        void tap(float x, float y, float w, float h, String go, String label) { Tap t = new Tap(); t.x = x; t.y = y; t.w = w; t.h = h; t.go = go; t.label = label; taps.add(t); }
        /** Shown until the app has saved something. */
        void empty(float w, float h, String app) { empty(w, h, app, dark ? 0xffffffff : 0xff1b2126); }
        void empty(float w, float h, String app, int ink) { fit(w / 2, h / 2 + 5, "Open " + app + " once", 15, 11, 700, ink, 0, w - 16); says = app + ". Open the app once to fill this widget."; }
    }

    /** SVG path data: M L H V C S Q A Z, both cases. */
    static Path path(String d) {
        Path p = new Path(); int n = d.length(), i = 0; char cmd = 'M'; float x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0; float[] a = new float[7];
        while (true) {
            while (i < n && (d.charAt(i) == ' ' || d.charAt(i) == ',')) i++;
            if (i >= n) return p;
            char ch = d.charAt(i);
            if (Character.isLetter(ch)) { cmd = ch; i++; }
            char u = Character.toUpperCase(cmd); boolean rel = cmd != u;
            if (u == 'Z') { p.close(); x = sx; y = sy; continue; }
            int want = u == 'A' ? 7 : u == 'C' ? 6 : u == 'S' || u == 'Q' ? 4 : u == 'H' || u == 'V' ? 1 : 2;
            for (int k = 0; k < want; k++) {
                while (d.charAt(i) == ' ' || d.charAt(i) == ',') i++;
                int from = i; boolean flag = u == 'A' && (k == 3 || k == 4), dot = false;
                if (flag) i++; else { if (d.charAt(i) == '-' || d.charAt(i) == '+') i++; while (i < n && (Character.isDigit(d.charAt(i)) || d.charAt(i) == '.' && !dot)) { dot |= d.charAt(i) == '.'; i++; } }
                a[k] = Float.parseFloat(d.substring(from, i));
            }
            float ox = rel ? x : 0, oy = rel ? y : 0;
            if (u == 'H') { x = ox + a[0]; p.lineTo(x, y); } else if (u == 'V') { y = oy + a[0]; p.lineTo(x, y); }
            else if (u == 'M') { x = ox + a[0]; y = oy + a[1]; p.moveTo(x, y); sx = x; sy = y; cmd = rel ? 'l' : 'L'; }
            else if (u == 'L') { x = ox + a[0]; y = oy + a[1]; p.lineTo(x, y); }
            else if (u == 'C') { p.cubicTo(ox + a[0], oy + a[1], cx = ox + a[2], cy = oy + a[3], x = ox + a[4], y = oy + a[5]); continue; }
            else if (u == 'S') { float rx = 2 * x - cx, ry = 2 * y - cy; p.cubicTo(rx, ry, cx = ox + a[0], cy = oy + a[1], x = ox + a[2], y = oy + a[3]); continue; }
            else if (u == 'Q') { p.quadTo(ox + a[0], oy + a[1], x = ox + a[2], y = oy + a[3]); }
            else if (u == 'A') { float ex = ox + a[5], ey = oy + a[6]; arc(p, x, y, ex, ey, a[0], a[3] != 0, a[4] != 0); x = ex; y = ey; }
            cx = x; cy = y;
        }
    }
    /** Circular arcs only (the drawings have no others). */
    private static void arc(Path p, float x1, float y1, float x2, float y2, float r, boolean large, boolean sweep) {
        double dx = x2 - x1, dy = y2 - y1, q = Math.hypot(dx, dy);
        if (q == 0) return;
        double rad = Math.max(r, q / 2), off = Math.sqrt(Math.max(0, rad * rad - q * q / 4)) / q * (large == sweep ? -1 : 1);
        double mx = (x1 + x2) / 2 - dy * off, my = (y1 + y2) / 2 + dx * off;
        double from = Math.toDegrees(Math.atan2(y1 - my, x1 - mx)), turn = Math.toDegrees(Math.atan2(y2 - my, x2 - mx)) - from;
        if (sweep && turn < 0) turn += 360; else if (!sweep && turn > 0) turn -= 360;
        p.arcTo(new RectF((float) (mx - rad), (float) (my - rad), (float) (mx + rad), (float) (my + rad)), (float) from, (float) turn);
    }

    /** 24 x 24 line icons. Each entry: s stroke width and path, or f and a filled path. */
    static final class Icons {
        private static final String[][] ALL = { { "task", "2.6", "M5 12.5l4.5 4.5L19 7" },
            { "thought", "2", "M5 19l1-4L16 5l3 3L9 18zM13.5 7.5l3 3" },
            { "photo", "2", "M4 8h3.5l1.5-2.5h6L16.5 8H20v11H4z", "2", "M8.8 13A3.2 3.2 0 0 1 15.2 13A3.2 3.2 0 0 1 8.8 13Z" },
            { "kcal", "2", "M7 4v6a2.5 2.5 0 0 0 5 0V4M9.500 4v16M17 20V4c-3 2-3 7 0 9" },
            { "plus", "2.6", "M12 5v14M5 12h14" },
            { "job", "2", "M4 8.500h16V19H4zM9 8V5h6v3M4 13h16" },
            { "learn", "2", "M12 7c-2-1.600-5-2-8-1.500V18c3-.5 6 0 8 1.500 2-1.500 5-2 8-1.500V5.500C17 5 14 5.400 12 7zM12 7v12" },
            { "scan", "2", "M4 9V4h5M15 4h5v5M20 15v5h-5M9 20H4v-5M8 12h8" },
            { "up", "2.4", "M12 19V6M6 11l6-6 6 6" },
            { "down", "2.4", "M12 5v13M6 13l6 6 6-6" },
            { "bus", "2", "M5 6h14v11H5zM5 12h14M8 17v2M16 17v2" },
            { "bolt", "f", "M13 3L5.500 13.500H11L10 21l8-11h-5.500z" },
            { "bag", "2", "M5.500 8.500h13L19.500 20h-15zM9 8.500V7a3 3 0 0 1 6 0v1.500" },
            { "cross", "f", "M9.500 4.500h5v5h5v5h-5v5h-5v-5h-5v-5h5z" },
            { "play", "f", "M8 5l11 7-11 7z" },
            { "plane", "f", "M20.500 4.200c-1-1-2.600-.6-3.600.4L13.700 7.800 5 5.500 3.500 7l7 4-3 3-2.700-.4L3.600 15l3.200 2 2 3.200 1.300-1.200-.4-2.800 3-3 4 7 1.500-1.500-2.300-8.700 3.200-3.200c1-1 1.500-2.700.4-3.600z" },
            { "bowl", "2", "M4 11h16c0 5-3 8-8 8s-8-3-8-8zM9 7.500c0-1.500 1.500-1.500 1.500-3M13.500 7.500c0-1.500 1.500-1.500 1.500-3" },
            { "pin", "2", "M12 21c-4-5-6.500-8-6.500-11a6.500 6.500 0 0 1 13 0c0 3-2.500 6-6.500 11z", "f", "M9.7 10A2.3 2.3 0 0 1 14.3 10A2.3 2.3 0 0 1 9.7 10Z" },
            { "dice", "2", "M5 5h14v14H5z", "f", "M7.6 9A1.4 1.4 0 0 1 10.4 9A1.4 1.4 0 0 1 7.6 9Z", "f", "M13.6 9A1.4 1.4 0 0 1 16.4 9A1.4 1.4 0 0 1 13.6 9Z", "f", "M10.6 12A1.4 1.4 0 0 1 13.4 12A1.4 1.4 0 0 1 10.6 12Z", "f", "M7.6 15A1.4 1.4 0 0 1 10.4 15A1.4 1.4 0 0 1 7.6 15Z", "f", "M13.6 15A1.4 1.4 0 0 1 16.4 15A1.4 1.4 0 0 1 13.6 15Z" },
            { "mic", "2", "M12 4a3 3 0 0 1 3 3v4a3 3 0 0 1-6 0V7a3 3 0 0 1 3-3zM6 11a6 6 0 0 0 12 0M12 17v3" },
            { "send", "2", "M4 12L20 5l-5 15-3.500-6.500z" },
            { "star", "2", "M12 4l2.400 5.200 5.600.6-4.200 3.800 1.200 5.600-5-2.900-5 2.900 1.200-5.600L4 9.800l5.600-.6z" },
            { "date", "2", "M4 6h16v14H4zM4 10.500h16M8 4v4M16 4v4" },
            { "sheet", "2", "M6 3h9l4 4v14H6zM9 12h7M9 16h7" },
            { "merge", "2", "M4 4h7v9H4zM13 11h7v9h-7zM15 5h3v3M6 19h3v-3" },
            { "sign", "2", "M4 17c3-9 6-12 7-9s-4 8-2 8 3-4 5-4 0 4 2 4 2-1 4-2M4 21h16" },
            { "squeeze", "2", "M12 3v6M9 6.500L12 9.500l3-3M12 21v-6M9 17.500l3-3 3 3M4 12h16" },
            { "gym", "2.4", "M3 12h18M7 6.500v11M17 6.500v11M4 9.500v5M20 9.500v5" },
            { "heart", "2", "M3 12h4l2.500-6 4 12 2.500-6h5" },
            { "chart", "2.6", "M5 20V11M12 20V4M19 20v-6" },
            { "search", "2", "M4.5 10.5A6 6 0 0 1 16.5 10.5A6 6 0 0 1 4.5 10.5Z", "2", "M15 15l5 5" },
            { "sync", "2", "M19 9a7.500 7.500 0 0 0-13.500-1M5 4v4.500h4.500M5 15a7.500 7.500 0 0 0 13.500 1M19 20v-4.500h-4.500" },
            { "photoCard", "2", "M4 5h16v14H4zM4 16l5-5 4 4 2-2 5 4" } };
        static void draw(Pen p, String name, int colour) {
            for (String[] i : ALL) if (i[0].equals(name)) { for (int k = 1; k < i.length; k += 2) if (i[k].equals("f")) p.fill(i[k + 1], colour); else p.line(i[k + 1], colour, Float.parseFloat(i[k])); return; }
            throw new IllegalArgumentException("no icon " + name);
        }
    }
    static JSONArray list(JSONObject o, String key) { JSONArray a = o == null ? null : o.optJSONArray(key); return a == null ? new JSONArray() : a; }
    static JSONObject item(JSONArray a, int i) { JSONObject o = a.optJSONObject(i); return o == null ? new JSONObject() : o; }
}
