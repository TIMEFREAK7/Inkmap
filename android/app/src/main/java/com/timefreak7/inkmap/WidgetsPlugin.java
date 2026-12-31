package com.timefreak7.inkmap;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** The page hands over what the home-screen widgets show. From widget-kit/ on the SSD. */
@CapacitorPlugin(name = "Widgets")
public class WidgetsPlugin extends Plugin {
    @PluginMethod
    public void save(PluginCall call) {
        WidgetKit.save(getContext(), Widgets.ALL, call.getString("json", "{}"));
        call.resolve();
    }
}
