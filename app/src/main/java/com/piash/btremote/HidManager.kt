package com.piash.btremote

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

@SuppressLint("MissingPermission")
class HidManager(private val context: Context) {

    var onState: (String) -> Unit = {}

    @Volatile
    var host: BluetoothDevice? = null
        private set

    private var hid: BluetoothHidDevice? = null
    private var registered = false
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val prefs = context.getSharedPreferences("btremote", Context.MODE_PRIVATE)
    private val adapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private fun post(msg: String) = main.post { onState(msg) }

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            this@HidManager.registered = registered
            if (registered) {
                post("তৈরি ✔ ডিভাইস বেছে কানেক্ট কর")
                autoReconnect()
            } else {
                post("HID রেজিস্টার হয়নি")
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    host = device
                    prefs.edit().putString("last", device?.address).apply()
                    post("কানেক্টেড: " + (device?.name ?: device?.address))
                }
                BluetoothProfile.STATE_CONNECTING -> post("কানেক্ট হচ্ছে...")
                BluetoothProfile.STATE_DISCONNECTED -> {
                    host = null
                    post("কানেকশন নেই")
                }
            }
        }
    }

    private val listener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hid = proxy as BluetoothHidDevice
                register()
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hid = null
                registered = false
                host = null
                post("সার্ভিস বন্ধ হয়ে গেছে")
            }
        }
    }

    fun start() {
        if (hid != null) return
        val a = adapter
        if (a == null) {
            post("এই ফোনে Bluetooth নেই")
            return
        }
        if (!a.isEnabled) post("Bluetooth বন্ধ আছে, চালু কর")
        val ok = a.getProfileProxy(context, listener, BluetoothProfile.HID_DEVICE)
        if (!ok) post("❌ এই ফোন Bluetooth HID সাপোর্ট করে না")
    }

    private fun register() {
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "BT Remote",
            "Phone as mouse and keyboard",
            "Piash",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            HidDescriptor.DESC
        )
        val ok = hid?.registerApp(sdp, null, null, executor, callback) ?: false
        if (!ok) post("❌ এই ফোনে HID মোড কাজ করছে না")
    }

    private fun autoReconnect() {
        val addr = prefs.getString("last", null) ?: return
        val a = adapter ?: return
        try {
            val d = a.getRemoteDevice(addr)
            if (a.bondedDevices?.contains(d) == true) connect(d)
        } catch (_: Exception) {
        }
    }

    fun bonded(): List<BluetoothDevice> = adapter?.bondedDevices?.toList() ?: emptyList()

    fun connect(d: BluetoothDevice) {
        if (!registered) {
            post("HID এখনো তৈরি হয়নি, একটু অপেক্ষা কর")
            return
        }
        hid?.connect(d)
    }

    fun disconnect() {
        host?.let { hid?.disconnect(it) }
    }

    fun stop() {
        try {
            hid?.unregisterApp()
            adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid)
        } catch (_: Exception) {
        }
        hid = null
    }

    private fun send(id: Int, data: ByteArray) {
        val h = host ?: return
        hid?.sendReport(h, id, data)
    }

    // ---------------- Mouse ----------------
    private fun mouse(buttons: Int, x: Int, y: Int, wheel: Int) {
        send(2, byteArrayOf(buttons.toByte(), x.toByte(), y.toByte(), wheel.toByte()))
    }

    fun move(dx: Int, dy: Int) {
        var rx = dx
        var ry = dy
        while (rx != 0 || ry != 0) {
            val sx = rx.coerceIn(-127, 127)
            val sy = ry.coerceIn(-127, 127)
            mouse(0, sx, sy, 0)
            rx -= sx
            ry -= sy
        }
    }

    /** buttonMask: 1 = left, 2 = right, 4 = middle */
    fun click(buttonMask: Int) {
        mouse(buttonMask, 0, 0, 0)
        mouse(0, 0, 0, 0)
    }

    fun scroll(amount: Int) {
        mouse(0, 0, 0, amount.coerceIn(-127, 127))
    }

    // ---------------- Keyboard ----------------
    private fun kb(mod: Int, code: Int) {
        send(1, byteArrayOf(mod.toByte(), 0, code.toByte(), 0, 0, 0, 0, 0))
    }

    fun key(mod: Int, code: Int) {
        kb(mod, code)
        kb(0, 0)
    }

    fun typeText(s: String) {
        var delay = 0L
        for (c in s) {
            val p = Keys.fromChar(c) ?: continue
            main.postDelayed({ key(p.first, p.second) }, delay)
            delay += 25
        }
    }

    // ---------------- Consumer (media) ----------------
    fun consumer(usage: Int) {
        send(3, byteArrayOf((usage and 0xFF).toByte(), ((usage shr 8) and 0xFF).toByte()))
        send(3, byteArrayOf(0, 0))
    }
}
