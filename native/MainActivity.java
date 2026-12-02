package com.walidadel.lidostore;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import com.getcapacitor.BridgeActivity;
import java.util.concurrent.TimeUnit;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(LidoStorePlugin.class);
        super.onCreate(savedInstanceState);
        try {
            Constraints cons = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
            PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(UpdateWorker.class, 6, TimeUnit.HOURS)
                .setConstraints(cons).build();
            WorkManager.getInstance(getApplicationContext())
                .enqueueUniquePeriodicWork("lido-update-check", ExistingPeriodicWorkPolicy.KEEP, req);
        } catch (Exception e) {
            // update check is optional
        }
        if (Build.VERSION.SDK_INT >= 33) {
            SharedPreferences sp = getSharedPreferences("lido_updates", Context.MODE_PRIVATE);
            if (!sp.getBoolean("asked_notif", false)
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                sp.edit().putBoolean("asked_notif", true).apply();
                requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, 7);
            }
        }
    }
}
