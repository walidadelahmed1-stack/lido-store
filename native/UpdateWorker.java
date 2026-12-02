package com.walidadel.lidostore;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

public class UpdateWorker extends Worker {
    private static final String CATALOG =
        "https://raw.githubusercontent.com/walidadelahmed1-stack/lido-store/main/www/catalog.json";

    public UpdateWorker(@NonNull Context ctx, @NonNull WorkerParameters p) {
        super(ctx, p);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            Context ctx = getApplicationContext();
            HttpURLConnection c = (HttpURLConnection) new URL(CATALOG + "?t=" + System.currentTimeMillis()).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(15000);
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            JSONArray apps = new JSONObject(sb.toString()).getJSONArray("apps");
            PackageManager pm = ctx.getPackageManager();
            SharedPreferences sp = ctx.getSharedPreferences("lido_updates", Context.MODE_PRIVATE);
            for (int i = 0; i < apps.length(); i++) {
                JSONObject a = apps.getJSONObject(i);
                String id = a.getString("id");
                long latest = a.getLong("versionCode");
                long have;
                try {
                    have = pm.getPackageInfo(id, 0).getLongVersionCode();
                } catch (PackageManager.NameNotFoundException e) {
                    continue;
                }
                if (have < latest && sp.getLong("notified_" + id, 0) < latest) {
                    notifyUpdate(ctx, a.getString("name"), id.hashCode());
                    sp.edit().putLong("notified_" + id, latest).apply();
                }
            }
            return Result.success();
        } catch (Exception e) {
            return Result.retry();
        }
    }

    private void notifyUpdate(Context ctx, String name, int nid) {
        if (Build.VERSION.SDK_INT >= 33
                && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("updates", "Updates", NotificationManager.IMPORTANCE_DEFAULT);
            ctx.getSystemService(NotificationManager.class).createNotificationChannel(ch);
        }
        Intent open = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, "updates")
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("تحديث جديد")
            .setContentText(name + " فيها نسخة جديدة. افتح المتجر وحدّث.")
            .setAutoCancel(true)
            .setContentIntent(pi);
        NotificationManagerCompat.from(ctx).notify(nid, b.build());
    }
}
