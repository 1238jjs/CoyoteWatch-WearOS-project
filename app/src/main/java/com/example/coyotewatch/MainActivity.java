package com.example.coyotewatch;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothStatusCodes;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;

public class MainActivity extends Activity {
    private static final UUID SERVICE = UUID.fromString("0000180c-0000-1000-8000-00805f9b34fb");
    private static final UUID WRITE = UUID.fromString("0000150a-0000-1000-8000-00805f9b34fb");
    private static final UUID NOTIFY = UUID.fromString("0000150b-0000-1000-8000-00805f9b34fb");
    private static final UUID BATTERY_SERVICE = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb");
    private static final UUID BATTERY = UUID.fromString("00001500-0000-1000-8000-00805f9b34fb");
    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    private BluetoothAdapter adapter;
    private BluetoothLeScanner scanner;
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic batteryChar;
    private BluetoothGattCharacteristic notifyChar;
    private TextView status, log, batteryText;
    private final ArrayList<BluetoothDevice> found = new ArrayList<>();
    private boolean scanning = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        BluetoothManager manager = (BluetoothManager)getSystemService(BLUETOOTH_SERVICE);
        adapter = manager.getAdapter();
        if (adapter == null) setStatus("此手表没有蓝牙适配器");
        else setStatus("就绪。先授权蓝牙权限，再扫描郊狼 V3。");
        requestNeededPermissions();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(18, 22, 18, 22);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(0xFF101418);
        scroll.addView(root);

        TextView title = text("Coyote Watch", 22, 0xFFFFFFFF);
        root.addView(title);
        status = text("初始化中…", 13, 0xFF80CBC4);
        root.addView(status);
        batteryText = text("电量：未读取", 15, 0xFFFFFFFF);
        root.addView(batteryText);

        Button scan = button("扫描郊狼设备");
        scan.setOnClickListener(v -> startScan());
        root.addView(scan);

        Button stopScan = button("停止扫描");
        stopScan.setOnClickListener(v -> stopScan());
        root.addView(stopScan);

        Button disconnect = button("断开连接");
        disconnect.setOnClickListener(v -> disconnect());
        root.addView(disconnect);

        TextView safety = text("当前版本：连接 / 服务发现 / 电量读取测试。刺激输出控制尚未启用。", 12, 0xFFFFCC80);
        safety.setPadding(0, 10, 0, 10);
        root.addView(safety);

        TextView logTitle = text("设备与通信日志", 15, 0xFFFFFFFF);
        root.addView(logTitle);
        log = text("尚无扫描结果。", 11, 0xFFCFD8DC);
        log.setPadding(0, 8, 0, 30);
        root.addView(log);
        setContentView(scroll);
    }

    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); t.setPadding(4, 8, 4, 8);
        return t;
    }

    private Button button(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        return b;
    }

    private void setStatus(String s) { runOnUiThread(() -> status.setText(s)); }
    private void append(String s) {
        runOnUiThread(() -> log.append("\n" + s));
    }

    private boolean hasPermissions() {
        if (Build.VERSION.SDK_INT < 31) return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
            && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestNeededPermissions() {
        if (Build.VERSION.SDK_INT >= 31) {
            ArrayList<String> p = new ArrayList<>();
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) p.add(Manifest.permission.BLUETOOTH_SCAN);
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) p.add(Manifest.permission.BLUETOOTH_CONNECT);
            if (!p.isEmpty()) requestPermissions(p.toArray(new String[0]), 7);
        } else if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 7);
        }
    }

    private void startScan() {
        if (!hasPermissions()) { requestNeededPermissions(); setStatus("请先授予附近设备权限"); return; }
        if (adapter == null || !adapter.isEnabled()) { setStatus("请先打开手表蓝牙"); return; }
        scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) { setStatus("BLE 扫描器不可用"); return; }
        found.clear(); log.setText("扫描中…");
        try {
            scanner.startScan(scanCallback);
            scanning = true;
            setStatus("正在扫描 BLE 设备…");
        } catch (SecurityException e) { setStatus("蓝牙权限不足：" + e.getMessage()); }
    }

    private void stopScan() {
        if (scanner != null && scanning && hasPermissions()) {
            try { scanner.stopScan(scanCallback); } catch (Exception ignored) {}
        }
        scanning = false;
        setStatus("扫描已停止");
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override public void onScanResult(int callbackType, ScanResult result) {
            BluetoothDevice d = result.getDevice();
            String name = null;
            try { name = d.getName(); } catch (SecurityException ignored) {}
            if (name == null || name.isEmpty()) name = result.getScanRecord() != null ? result.getScanRecord().getDeviceName() : "(无名称)";
            final String n = name;
            boolean duplicate = false;
            for (BluetoothDevice old : found) {
                try { if (old.getAddress().equals(d.getAddress())) duplicate = true; } catch (SecurityException ignored) {}
            }
            if (!duplicate) {
                found.add(d);
                String address = "未知";
                try { address = d.getAddress(); } catch (SecurityException ignored) {}
                append(n + " | RSSI " + result.getRssi() + " dBm | " + address);
                if ("47L121000".equals(n)) {
                    setStatus("发现郊狼 3.0，正在连接…");
                    stopScan();
                    connect(d);
                }
            }
        }
        @Override public void onScanFailed(int errorCode) { setStatus("扫描失败，错误码：" + errorCode); }
    };

    private void connect(BluetoothDevice device) {
        if (!hasPermissions()) return;
        try {
            gatt = device.connectGatt(this, false, gattCallback, BluetoothDevice.TRANSPORT_LE);
            setStatus("正在连接 " + safeName(device));
        } catch (SecurityException e) { setStatus("连接权限不足"); }
    }

    private String safeName(BluetoothDevice d) {
        try { String n = d.getName(); return n == null ? "BLE 设备" : n; }
        catch (SecurityException e) { return "BLE 设备"; }
    }

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt g, int statusCode, int newState) {
            if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                setStatus("GATT 连接错误：" + statusCode);
                return;
            }
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                setStatus("已连接，正在发现服务…");
                g.discoverServices();
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                setStatus("设备已断开");
                batteryText.setText("电量：未读取");
            }
        }

        @Override public void onServicesDiscovered(BluetoothGatt g, int statusCode) {
            if (statusCode != BluetoothGatt.GATT_SUCCESS) { setStatus("服务发现失败：" + statusCode); return; }
            boolean main = g.getService(SERVICE) != null;
            BluetoothGattService s = g.getService(SERVICE);
            if (s != null) {
                BluetoothGattCharacteristic w = s.getCharacteristic(WRITE);
                notifyChar = s.getCharacteristic(NOTIFY);
                append("发现 180C 服务；150A 写入特征：" + (w != null) + "；150B 通知特征：" + (notifyChar != null));
                if (notifyChar != null) enableNotify(g, notifyChar);
            } else append("未发现 180C 主服务");
            BluetoothGattService bs = g.getService(BATTERY_SERVICE);
            batteryChar = bs == null ? null : bs.getCharacteristic(BATTERY);
            if (batteryChar != null) {
                append("发现电量特征 1500，尝试读取");
                g.readCharacteristic(batteryChar);
            } else append("未发现电量特征 1500");
            setStatus(main ? "已连接郊狼服务" : "已连接，但未发现郊狼 V3 服务");
        }

        @Override public void onCharacteristicRead(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] value, int statusCode) {
            if (statusCode == BluetoothGatt.GATT_SUCCESS && BATTERY.equals(c.getUuid()) && value != null && value.length > 0) {
                int level = value[0] & 0xFF;
                runOnUiThread(() -> batteryText.setText("电量：" + level + "%"));
            }
        }

        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] value) {
            if (value != null) append("通知 " + c.getUuid() + "：" + hex(value));
        }
    };

    private void enableNotify(BluetoothGatt g, BluetoothGattCharacteristic c) {
        try {
            g.setCharacteristicNotification(c, true);
            BluetoothGattDescriptor d = c.getDescriptor(CCCD);
            if (d == null) { append("150B 没有 CCCD 描述符"); return; }
            if (Build.VERSION.SDK_INT >= 33) {
                g.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
            } else {
                d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                g.writeDescriptor(d);
            }
            append("已请求订阅 150B 通知");
        } catch (Exception e) { append("订阅通知失败：" + e.getMessage()); }
    }

    private String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format(Locale.US, "%02X ", x));
        return s.toString().trim();
    }

    private void disconnect() {
        stopScan();
        if (gatt != null) {
            try { gatt.disconnect(); gatt.close(); } catch (Exception ignored) {}
            gatt = null;
        }
        setStatus("已断开");
    }

    @Override protected void onDestroy() {
        disconnect();
        super.onDestroy();
    }
}
