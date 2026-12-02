package com.walidadel.lidostore;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;

@CapacitorPlugin(name = "LidoStore")
public class LidoStorePlugin extends Plugin {

    private final Handler handler = new Handler(Looper.getMainLooper());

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
        final String url = call.getString("url");
        final String id = call.getString("id", "app");
        final Context ctx = getContext();
        if (!ctx.getPackageManager().canRequestPackageInstalls()) {
            Intent s = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + ctx.getPackageName()));
            s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(s);
            JSObject r = new JSObject();
            r.put("status", "need_permission");
            call.resolve(r);
            return;
        }
        try {
            final File dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            final File out = new File(dir, id + ".apk");
            if (out.exists()) out.delete();
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            req.setTitle(id);
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE);
            req.setDestinationUri(Uri.fromFile(out));
            final DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
            final long dlId = dm.enqueue(req);
            handler.post(new Runnable() {
                @Override
                public void run() {
                    DownloadManager.Query q = new DownloadManager.Query().setFilterById(dlId);
                    Cursor c = dm.query(q);
                    boolean done = false;
                    try {
                        if (c != null && c.moveToFirst()) {
                            int st = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                            long got = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                            long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                            JSObject ev = new JSObject();
                            ev.put("id", id);
                            ev.put("got", got);
                            ev.put("total", total);
                            notifyListeners("progress", ev);
                            if (st == DownloadManager.STATUS_SUCCESSFUL) {
                                done = true;
                                Uri u = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", out);
                                Intent i = new Intent(Intent.ACTION_VIEW);
                                i.setDataAndType(u, "application/vnd.android.package-archive");
                                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                                ctx.startActivity(i);
                                JSObject r = new JSObject();
                                r.put("status", "launched");
                                call.resolve(r);
                            } else if (st == DownloadManager.STATUS_FAILED) {
                                done = true;
                                call.reject("download failed");
                            }
                        }
                    } catch (Exception e) {
                        done = true;
                        call.reject("install failed: " + e.getMessage());
                    } finally {
                        if (c != null) c.close();
                    }
                    if (!done) handler.postDelayed(this, 500);
                }
            });
        } catch (Exception e) {
            call.reject("install failed: " + e.getMessage());
        }
    }
}
