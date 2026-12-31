package com.timefreak7.inkmap;

import android.content.Intent;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** What a widget or long-press shortcut asked for (inkmap://open/...). Handed over once: "open" tells the page to take it. */
@CapacitorPlugin(name = "Launch")
public class LaunchPlugin extends Plugin {
    @PluginMethod
    public void take(PluginCall call) {
        Intent intent = getActivity().getIntent();
        // from the recent-apps list Android repeats the old link
        boolean again = (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0;
        String url = again ? null : intent.getDataString();
        intent.setData(null);
        call.resolve(new JSObject().put("url", url == null ? "" : url));
    }

    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);
        getActivity().setIntent(intent);
        notifyListeners("open", new JSObject());
    }
}
