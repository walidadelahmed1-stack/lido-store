package com.walidadel.lidostore;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "LidoStore")
public class LidoStorePlugin extends Plugin {


    @PluginMethod
    public void getInstalled(PluginCall call) {
        JSObject apps = new JSObject();
        try {
            JSArray pkgs = call.getArray("packages");
            PackageManager pm = getContext().getPackageManager();
            for (int i = 0; i < pkgs.length(); i++) {
                String p = pkgs.getString(i);
                try {
                    PackageInfo pi = pm.getPackageInfo(p, 0);
                    apps.put(p, pi.getLongVersionCode());
                } catch (PackageManager.NameNotFoundException e) {
                    // not installed
                }
            }
        } catch (Exception e) {
            call.reject("getInstalled failed: " + e.getMessage());
            return;
        }
        JSObject res = new JSObject();
        res.put("apps", apps);
        call.resolve(res);
    }

    @PluginMethod
    public void openApp(PluginCall call) {
        String p = call.getString("package");
        Intent i = getContext().getPackageManager().getLaunchIntentForPackage(p);
        if (i == null) {
            call.reject("not installed");
            return;
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getContext().startActivity(i);
        call.resolve();
    }

    @PluginMethod
    public void install(final PluginCall call) {
        // No in-app installer: hand the APK link to the system browser/downloader.
        // The normal Android installer then handles it (no REQUEST_INSTALL_PACKAGES needed).
        final String url = call.getString("url");
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            JSObject r = new JSObject();
            r.put("status", "launched");
            call.resolve(r);
        } catch (Exception e) {
            call.reject("open failed: " + e.getMessage());
        }
    }

    @PluginMethod
    public void cancel(PluginCall call) {
        JSObject r = new JSObject();
        r.put("status", "cancelled");
        call.resolve(r);
    }
}
