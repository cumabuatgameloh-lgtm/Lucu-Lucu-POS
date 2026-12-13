package com.valan.luculucupos;

import android.os.Bundle;

import com.getcapacitor.BridgeActivity;
import com.valan.luculucupos.printer.LuculucuPrinterPlugin;

public class MainActivity extends BridgeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(LuculucuPrinterPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
