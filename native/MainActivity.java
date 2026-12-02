package com.walidadel.lidostore;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(LidoStorePlugin.class);
        super.onCreate(savedInstanceState);
    }
}
