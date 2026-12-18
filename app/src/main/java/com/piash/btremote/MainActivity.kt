package com.piash.btremote

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var hm: HidManager
    private lateinit var prefs: SharedPreferences
    private lateinit var statusView: TextView
    private var lastStatus = "শুরু হচ্ছে..."
    private var dark = true
    private var speedProgress = 10
    private var natural = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        prefs = getSharedPreferences("btremote", MODE_PRIVATE)
        dark = prefs.getBoolean("dark", true)
        speedProgress = prefs.getInt("speed", 10)
        natural = prefs.getBoolean("natural", true)

        hm = HidManager(this)
        hm.onState = { msg ->
            lastStatus = msg
            if (::statusView.isInitialized) statusView.text = msg
        }
        buildUi()

        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE),
                1
            )
        } else {
            hm.start()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            hm.start()
        } else {
            statusView.text = "Bluetooth পারমিশন দিতে হবে"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        hm.stop()
    }

    // ---------------- helpers ----------------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun needHost(action: () -> Unit) {
        if (hm.host == null) toast("আগে ট্যাবের সাথে কানেক্ট কর") else action()
    }

    private fun btn(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 13f
        minWidth = 0
        minimumWidth = 0
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            action()
        }
    }

    private fun row(vararg views: View): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        views.forEach {
            addView(it, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
    }

    // ---------------- UI ----------------
    private fun buildUi() {
        val bg = if (dark) 0xFF121212.toInt() else 0xFFF5F5F5.toInt()
        val fg = if (dark) 0xFFFFFFFF.toInt() else 0xFF111111.toInt()
        val sub = if (dark) 0xFF9E9E9E.toInt() else 0xFF555555.toInt()

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(bg)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(10), dp(10), dp(10), dp(20))
        scroll.addView(col)

        col.addView(TextView(this).apply {
            text = "BT Remote"
            textSize = 20f
            setTextColor(fg)
        })
        statusView = TextView(this).apply {
            text = lastStatus
            textSize = 13f
            setTextColor(sub)
        }
        col.addView(statusView)

        col.addView(row(
            btn("কানেক্ট") { showDevices() },
            btn("Discoverable") { makeDiscoverable() },
            btn(if (dark) "লাইট থিম" else "ডার্ক থিম") { toggleTheme() }
        ))

        val pad = TouchpadView(this, hm, { maxOf(1, speedProgress) / 6f }, { natural }, dark)
        col.addView(pad, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(280)).apply {
            topMargin = dp(8)
            bottomMargin = dp(8)
        })

        col.addView(row(
            btn("বাম ক্লিক") { needHost { hm.click(1) } },
            btn("ডান ক্লিক") { needHost { hm.click(2) } }
        ))

        // speed + natural scroll
        col.addView(TextView(this).apply {
            text = "কার্সর স্পিড"
            setTextColor(fg)
            setPadding(0, dp(8), 0, 0)
        })
        col.addView(SeekBar(this).apply {
            max = 30
            progress = speedProgress
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    speedProgress = p
                    prefs.edit().putInt("speed", p).apply()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
        col.addView(Switch(this).apply {
            text = "ন্যাচারাল স্ক্রল"
            setTextColor(fg)
            isChecked = natural
            setOnCheckedChangeListener { _, c ->
                natural = c
                prefs.edit().putBoolean("natural", c).apply()
            }
        })

        // text typing
        val input = EditText(this).apply {
            hint = "এখানে লিখে ট্যাবে পাঠা (ইংরেজি/সংখ্যা)"
            setTextColor(fg)
            setHintTextColor(sub)
        }
        col.addView(input)
        col.addView(row(
            btn("টেক্সট পাঠাও") {
                needHost {
                    hm.typeText(input.text.toString())
                    input.setText("")
                }
            },
            btn("পাঠিয়ে Enter") {
                needHost {
                    hm.typeText(input.text.toString() + "\n")
                    input.setText("")
                }
            }
        ))

        // special keys
        col.addView(row(
            btn("Esc") { needHost { hm.key(0, Keys.ESC) } },
            btn("Tab") { needHost { hm.key(0, Keys.TAB) } },
            btn("Enter") { needHost { hm.key(0, Keys.ENTER) } },
            btn("⌫") { needHost { hm.key(0, Keys.BACKSPACE) } },
            btn("Del") { needHost { hm.key(0, Keys.DELETE) } }
        ))
        col.addView(row(
            btn("←") { needHost { hm.key(0, Keys.LEFT) } },
            btn("↑") { needHost { hm.key(0, Keys.UP) } },
            btn("↓") { needHost { hm.key(0, Keys.DOWN) } },
            btn("→") { needHost { hm.key(0, Keys.RIGHT) } }
        ))
        col.addView(row(
            btn("Copy") { needHost { hm.key(Keys.CTRL, Keys.KEY_C) } },
            btn("Paste") { needHost { hm.key(Keys.CTRL, Keys.KEY_V) } },
            btn("Cut") { needHost { hm.key(Keys.CTRL, Keys.KEY_X) } }
        ))
        col.addView(row(
            btn("Select All") { needHost { hm.key(Keys.CTRL, Keys.KEY_A) } },
            btn("Undo") { needHost { hm.key(Keys.CTRL, Keys.KEY_Z) } },
            btn("Redo") { needHost { hm.key(Keys.CTRL, Keys.KEY_Y) } }
        ))

        // media
        col.addView(row(
            btn("Vol −") { needHost { hm.consumer(Keys.VOL_DOWN) } },
            btn("Mute") { needHost { hm.consumer(Keys.MUTE) } },
            btn("Vol +") { needHost { hm.consumer(Keys.VOL_UP) } }
        ))
        col.addView(row(
            btn("⏮") { needHost { hm.consumer(Keys.PREV) } },
            btn("⏯") { needHost { hm.consumer(Keys.PLAY_PAUSE) } },
            btn("⏭") { needHost { hm.consumer(Keys.NEXT) } }
        ))
        col.addView(row(
            btn("Back") { needHost { hm.consumer(Keys.AC_BACK) } },
            btn("Home") { needHost { hm.consumer(Keys.AC_HOME) } }
        ))
        col.addView(row(
            btn("ডিসকানেক্ট") { hm.disconnect() }
        ))

        setContentView(scroll)
    }

    private fun toggleTheme() {
        dark = !dark
        prefs.edit().putBoolean("dark", dark).apply()
        buildUi()
    }

    private fun showDevices() {
        val list = hm.bonded()
        if (list.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("কোনো পেয়ার করা ডিভাইস নেই")
                .setMessage("ফোনে 'Discoverable' চাপ। তারপর ট্যাবের Bluetooth সেটিংস থেকে এই ফোনটা খুঁজে পেয়ার কর। এরপর এখানে ফিরে কানেক্ট চাপ।")
                .setPositiveButton("ঠিক আছে", null)
                .show()
            return
        }
        val names = list.map { it.name ?: it.address }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("ডিভাইস বেছে নাও")
            .setItems(names) { _, i -> hm.connect(list[i]) }
            .setNegativeButton("বাতিল", null)
            .show()
    }

    private fun makeDiscoverable() {
        val i = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
        i.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
        startActivity(i)
    }
}
