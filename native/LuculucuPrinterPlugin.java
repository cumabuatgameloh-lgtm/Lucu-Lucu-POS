package com.valan.luculucupos.printer;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Base64;

import androidx.core.content.ContextCompat;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

import java.io.OutputStream;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Cetak struk ke printer thermal Bluetooth Classic (SPP).
 * Dipakai lewat window.Capacitor.Plugins.LuculucuPrinter.
 */
@CapacitorPlugin(
    name = "LuculucuPrinter",
    permissions = {
        @Permission(alias = "bluetooth", strings = { Manifest.permission.BLUETOOTH_CONNECT })
    }
)
public class LuculucuPrinterPlugin extends Plugin {

    private static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private BluetoothSocket socket;

    private BluetoothAdapter adapter() {
        BluetoothManager manager = (BluetoothManager) getContext().getSystemService(Context.BLUETOOTH_SERVICE);
        return manager != null ? manager.getAdapter() : null;
    }

    private boolean hasBluetoothPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
        return ContextCompat.checkSelfPermission(getContext(), Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    @PluginMethod
    public void listDevices(PluginCall call) {
        if (!hasBluetoothPermission()) {
            requestPermissionForAlias("bluetooth", call, "listDevicesPermissionCallback");
            return;
        }
        BluetoothAdapter bt = adapter();
        if (bt == null) {
            call.reject("Perangkat ini tidak punya Bluetooth.");
            return;
        }
        JSArray devices = new JSArray();
        try {
            boolean enabled = bt.isEnabled();
            if (enabled) {
                Set<BluetoothDevice> bonded = bt.getBondedDevices();
                for (BluetoothDevice device : bonded) {
                    JSObject item = new JSObject();
                    String name = device.getName();
                    item.put("name", (name == null || name.trim().isEmpty()) ? "Tanpa nama" : name);
                    item.put("address", device.getAddress());
                    devices.put(item);
                }
            }
            JSObject result = new JSObject();
            result.put("enabled", enabled);
            result.put("devices", devices);
            call.resolve(result);
        } catch (SecurityException e) {
            call.reject("Izin Bluetooth ditolak. Izinkan akses perangkat sekitar untuk aplikasi ini.");
        }
    }

    @PermissionCallback
    private void listDevicesPermissionCallback(PluginCall call) {
        if (!hasBluetoothPermission()) {
            call.reject("Izin Bluetooth ditolak. Izinkan akses perangkat sekitar untuk aplikasi ini.");
            return;
        }
        listDevices(call);
    }

    @PluginMethod
    public void print(PluginCall call) {
        if (!hasBluetoothPermission()) {
            requestPermissionForAlias("bluetooth", call, "printPermissionCallback");
            return;
        }
        String address = call.getString("address");
        String data = call.getString("data");
        if (address == null || address.trim().isEmpty()) {
            call.reject("Pilih printer Bluetooth dulu.");
            return;
        }
        if (data == null || data.isEmpty()) {
            call.reject("Isi struk kosong.");
            return;
        }
        final byte[] bytes;
        try {
            bytes = Base64.decode(data, Base64.DEFAULT);
        } catch (Exception e) {
            call.reject("Data struk tidak valid.");
            return;
        }
        final String target = address;
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    BluetoothAdapter bt = adapter();
                    if (bt == null) throw new IllegalStateException("Perangkat ini tidak punya Bluetooth.");
                    if (!bt.isEnabled()) throw new IllegalStateException("Bluetooth HP masih mati.");
                    BluetoothDevice device = bt.getRemoteDevice(target);
                    try {
                        bt.cancelDiscovery();
                    } catch (SecurityException ignored) {
                    }
                    closeSocket();
                    socket = device.createRfcommSocketToServiceRecord(SPP_UUID);
                    socket.connect();
                    OutputStream out = socket.getOutputStream();
                    int chunkSize = 200;
                    for (int i = 0; i < bytes.length; i += chunkSize) {
                        int len = Math.min(chunkSize, bytes.length - i);
                        out.write(bytes, i, len);
                        out.flush();
                        Thread.sleep(30);
                    }
                    out.flush();
                    Thread.sleep(150);
                    call.resolve();
                } catch (SecurityException e) {
                    call.reject("Izin Bluetooth ditolak. Izinkan akses perangkat sekitar untuk aplikasi ini.");
                } catch (Exception e) {
                    closeSocket();
                    String msg = e.getMessage();
                    call.reject("Gagal mencetak: " + ((msg == null || msg.isEmpty()) ? e.getClass().getSimpleName() : msg));
                }
            }
        });
    }

    @PermissionCallback
    private void printPermissionCallback(PluginCall call) {
        if (!hasBluetoothPermission()) {
            call.reject("Izin Bluetooth ditolak. Izinkan akses perangkat sekitar untuk aplikasi ini.");
            return;
        }
        print(call);
    }

    private void closeSocket() {
        try {
            if (socket != null) socket.close();
        } catch (Exception ignored) {
        }
        socket = null;
    }

    @Override
    protected void handleOnDestroy() {
        closeSocket();
        super.handleOnDestroy();
    }
}
