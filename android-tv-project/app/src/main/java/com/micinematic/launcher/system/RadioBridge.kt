package com.micinematic.launcher.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

data class WifiNetwork(val ssid: String, val level: Int, val secured: Boolean, val security: String, val band: String)

data class BtDevice(val name: String, val address: String, val kind: String, val bonded: Boolean, val connected: Boolean)

data class DeviceInfo(
    val model: String,
    val android: String,
    val ramTotal: String,
    val storageFree: String,
    val storageTotal: String,
    val ip: String,
    val uptime: String
)

/**
 * Real Wi-Fi and Bluetooth control for Android 9/10 TVs.
 *
 * Wi-Fi on/off: WifiManager.setWifiEnabled works on Android 9. On Android 10+ Android refuses it
 * for apps built for Android 10 or newer (this launcher targets API 34), so the call returns false
 * and we open the TV's Wi-Fi screen instead and say so.
 * Bluetooth on/off: BluetoothAdapter.enable()/disable() work on Android 9-12 with BLUETOOTH_ADMIN.
 * Listing nearby Wi-Fi networks or Bluetooth devices needs the Location permission on Android 9/10.
 */
class RadioBridge(private val context: Context) {

    private val wifi: WifiManager? = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    @Suppress("DEPRECATION")
    private val bt: BluetoothAdapter? = runCatching { BluetoothAdapter.getDefaultAdapter() }.getOrNull()

    // ------------------------------------------------------------------ permissions

    fun hasLocationPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun locationServicesOn(): Boolean = runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (Build.VERSION.SDK_INT >= 28) lm.isLocationEnabled else true
    }.getOrDefault(true)

    private fun hasBtConnect(): Boolean = Build.VERSION.SDK_INT < 31 ||
        context.checkSelfPermission("android.permission.BLUETOOTH_CONNECT") == PackageManager.PERMISSION_GRANTED

    // ------------------------------------------------------------------ Wi-Fi

    val hasWifi: Boolean get() = wifi != null

    fun isWifiOn(): Boolean = runCatching { wifi?.isWifiEnabled == true }.getOrDefault(false)

    /** Returns true if Android accepted the change, false if this TV doesn't allow it. */
    @Suppress("DEPRECATION")
    fun setWifiOn(on: Boolean): Boolean = runCatching { wifi?.setWifiEnabled(on) == true }.getOrDefault(false)

    /** Android 10+ with a modern target can't switch Wi-Fi from an app. */
    val wifiToggleAllowed: Boolean get() = Build.VERSION.SDK_INT < 29

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun connectedSsid(): String? {
        val info = runCatching { wifi?.connectionInfo }.getOrNull() ?: return null
        if (info.networkId == -1 && info.supplicantState?.name != "COMPLETED") return null
        return info.ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" && it != "0x" }
    }

    @Suppress("DEPRECATION")
    fun signalLevel(): Int = runCatching {
        WifiManager.calculateSignalLevel(wifi?.connectionInfo?.rssi ?: -100, 5)
    }.getOrDefault(0)

    @Suppress("DEPRECATION")
    fun startWifiScan(): Boolean = runCatching { wifi?.startScan() == true }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun scanResults(): List<WifiNetwork> {
        if (!hasLocationPermission()) return emptyList()
        val list: List<ScanResult> = runCatching { wifi?.scanResults.orEmpty() }.getOrDefault(emptyList())
        return list
            .filter { !it.SSID.isNullOrBlank() }
            .groupBy { it.SSID }
            .map { (ssid, items) ->
                val best = items.maxByOrNull { it.level }!!
                val caps = best.capabilities.orEmpty()
                val sec = when {
                    "SAE" in caps -> "WPA3"
                    "WPA2" in caps || "RSN" in caps -> "WPA2"
                    "WPA" in caps -> "WPA"
                    "WEP" in caps -> "WEP"
                    else -> "Open"
                }
                @Suppress("DEPRECATION")
                WifiNetwork(
                    ssid = ssid,
                    level = WifiManager.calculateSignalLevel(best.level, 5),
                    secured = sec != "Open",
                    security = sec,
                    band = if (best.frequency > 4900) "5 GHz" else "2.4 GHz"
                )
            }
            .sortedByDescending { it.level }
    }

    /**
     * Joins a network. Works on Android 9. On Android 10+ Android ignores network configs from
     * apps built for newer Android, so this returns false and the caller opens Wi-Fi settings.
     */
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun connect(net: WifiNetwork, password: String): Boolean {
        val wm = wifi ?: return false
        return runCatching {
        val conf = WifiConfiguration().apply {
            SSID = "\"" + net.ssid + "\""
            when (net.security) {
                "Open" -> allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                "WEP" -> {
                    allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                    wepKeys[0] = "\"" + password + "\""
                    wepTxKeyIndex = 0
                }
                else -> preSharedKey = "\"" + password + "\""
            }
        }
        val existing = runCatching { wm.configuredNetworks }.getOrNull()?.firstOrNull { it.SSID == conf.SSID }
        val id = existing?.networkId?.takeIf { password.isEmpty() } ?: wm.addNetwork(conf)
        if (id == -1) {
            false
        } else {
            wm.disconnect()
            val ok = wm.enableNetwork(id, true)
            wm.reconnect()
            ok
        }
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun isSaved(ssid: String): Boolean = runCatching {
        wifi?.configuredNetworks?.any { it.SSID == "\"" + ssid + "\"" } == true
    }.getOrDefault(false)

    // ------------------------------------------------------------------ Bluetooth

    val hasBluetooth: Boolean get() = bt != null

    fun isBtOn(): Boolean = runCatching { bt?.isEnabled == true }.getOrDefault(false)

    /** Returns true if Android accepted the request. */
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun setBtOn(on: Boolean): Boolean {
        if (!hasBtConnect()) return false
        val a = bt ?: return false
        return runCatching { if (on) a.enable() else a.disable() }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun bondedDevices(): List<BtDevice> {
        if (!hasBtConnect()) return emptyList()
        return runCatching {
            bt?.bondedDevices.orEmpty().map { d -> d.toBtDevice(bonded = true) }.sortedByDescending { it.connected }
        }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    fun connectedDeviceName(): String? = bondedDevices().firstOrNull { it.connected }?.name

    @SuppressLint("MissingPermission")
    fun startDiscovery(): Boolean {
        val a = bt ?: return false
        return runCatching {
            if (a.isDiscovering) a.cancelDiscovery()
            a.startDiscovery()
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery() { runCatching { bt?.cancelDiscovery() } }

    @SuppressLint("MissingPermission")
    fun pair(address: String): Boolean = runCatching {
        bt?.cancelDiscovery()
        bt?.getRemoteDevice(address)?.createBond() == true
    }.getOrDefault(false)

    /** Unpairing uses a hidden Android call; if the TV blocks it we open Bluetooth settings. */
    fun unpair(address: String): Boolean = runCatching {
        val d = bt?.getRemoteDevice(address)
        d != null && d.javaClass.getMethod("removeBond").invoke(d) as? Boolean == true
    }.getOrDefault(false)

    /** Listens for devices found by discovery. Call the returned function to stop listening. */
    fun listenForDevices(onFound: (BtDevice) -> Unit, onFinished: () -> Unit): () -> Unit {
        val receiver = object : BroadcastReceiver() {
            @SuppressLint("MissingPermission")
            override fun onReceive(c: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        @Suppress("DEPRECATION")
                        val d: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        if (d != null) runCatching { onFound(d.toBtDevice(bonded = d.bondState == BluetoothDevice.BOND_BONDED)) }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> onFinished()
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        context.registerReceiver(receiver, filter)
        return { runCatching { context.unregisterReceiver(receiver) } }
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toBtDevice(bonded: Boolean): BtDevice {
        val connected = runCatching { javaClass.getMethod("isConnected").invoke(this) as? Boolean == true }.getOrDefault(false)
        val kind = when (runCatching { bluetoothClass?.majorDeviceClass }.getOrNull()) {
            BluetoothClass.Device.Major.AUDIO_VIDEO -> "Audio"
            BluetoothClass.Device.Major.PERIPHERAL -> "Remote / keyboard"
            BluetoothClass.Device.Major.PHONE -> "Phone"
            BluetoothClass.Device.Major.COMPUTER -> "Computer"
            BluetoothClass.Device.Major.WEARABLE -> "Wearable"
            else -> "Device"
        }
        return BtDevice(name = runCatching { name }.getOrNull()?.takeIf { it.isNotBlank() } ?: address, address = address, kind = kind, bonded = bonded, connected = connected)
    }

    // ------------------------------------------------------------------ memory clean-up & device info

    /**
     * Frees background memory of every installed, non-system app (what a launcher is allowed to
     * do; it can't force-stop apps). Returns bytes freed as Android reports it.
     */
    fun cleanMemory(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val apps = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
        for (ai in apps) {
            if (ai.packageName == context.packageName) continue
            if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 && (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0) continue
            runCatching { am.killBackgroundProcesses(ai.packageName) }
        }
        Runtime.getRuntime().gc()
        val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
        return (after - before).coerceAtLeast(0L)
    }

    fun deviceInfo(): DeviceInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val ip = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address }?.hostAddress
        }.getOrNull() ?: "—"
        val up = SystemClock.elapsedRealtime() / 1000
        return DeviceInfo(
            model = "${Build.MANUFACTURER.replaceFirstChar { it.titlecase(Locale.US) }} ${Build.MODEL}",
            android = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            ramTotal = gb(mi.totalMem),
            storageFree = stat?.let { gb(it.availableBytes) } ?: "—",
            storageTotal = stat?.let { gb(it.totalBytes) } ?: "—",
            ip = ip,
            uptime = "${up / 3600} h ${(up % 3600) / 60} min"
        )
    }

    companion object {
        fun gb(b: Long): String = String.format(Locale.US, "%.1f GB", b / (1024.0 * 1024.0 * 1024.0))
        fun mb(b: Long): String = String.format(Locale.US, "%d MB", b / (1024 * 1024))
    }
}
