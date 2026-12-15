package com.example.tvremote

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.hardware.ConsumerIrManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.Editable
import android.text.TextWatcher
import android.util.Base64
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import java.io.OutputStream
import java.net.*
import java.util.concurrent.Executors

class MainActivity : Activity() {

    enum class TvBrand(val label: String) {
        SAMSUNG("Samsung (Tizen)"),
        LG("LG (webOS)"),
        ANDROID_TV("Android / Google TV"),
        ROKU("Roku TV"),
        IR_UNIVERSAL("Infrared (All TVs)")
    }

    private val executor = Executors.newCachedThreadPool()
    private var rawSocket: Socket? = null
    private var wsOut: OutputStream? = null
    private var currentIp = ""
    private var currentBrand = TvBrand.SAMSUNG
    private var lgMsgId = 1
    private var prevTextLen = 0

    private lateinit var spinnerBrand: Spinner
    private lateinit var etTvIp: EditText
    private lateinit var viewStatusDot: View
    private lateinit var layoutKeyboardBar: LinearLayout
    private lateinit var etRemoteTyping: EditText
    private lateinit var layoutDpad: FrameLayout
    private lateinit var layoutNumpad: GridLayout
    private lateinit var btnTabDpad: Button
    private lateinit var btnTabNumpad: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        spinnerBrand = findViewById(R.id.spinnerTvBrand)
        etTvIp = findViewById(R.id.etTvIp)
        viewStatusDot = findViewById(R.id.viewStatusDot)
        layoutKeyboardBar = findViewById(R.id.layoutKeyboardBar)
        etRemoteTyping = findViewById(R.id.etRemoteTyping)
        layoutDpad = findViewById(R.id.layoutDpad)
        layoutNumpad = findViewById(R.id.layoutNumpad)
        btnTabDpad = findViewById(R.id.btnTabDpad)
        btnTabNumpad = findViewById(R.id.btnTabNumpad)

        setupBrandAndConnection()
        setupButtons()
        setupKeyboard()

        findViewById<TextView>(R.id.tvRoryBrand).setOnClickListener {
            vibrateTick()
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/roryrockinland/")))
            } catch (_: Exception) {
                toast("https://www.instagram.com/roryrockinland/")
            }
        }
    }

    private fun setupBrandAndConnection() {
        val brands = TvBrand.values()
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, brands.map { it.label })
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerBrand.adapter = adapter

        val prefs = getSharedPreferences("tv_remote_prefs", Context.MODE_PRIVATE)
        etTvIp.setText(prefs.getString("last_ip", ""))
        spinnerBrand.setSelection(prefs.getInt("last_brand", 0).coerceIn(0, brands.lastIndex))

        findViewById<Button>(R.id.btnScanTv).setOnClickListener {
            vibrateTick()
            toast("Scanning Wi-Fi for Smart TVs...")
            scanWifiTvs { foundIp, foundBrand ->
                runOnUiThread {
                    if (foundIp != null && foundBrand != null) {
                        etTvIp.setText(foundIp)
                        spinnerBrand.setSelection(brands.indexOf(foundBrand))
                        toast("Found: ${foundBrand.label} ($foundIp)")
                    } else {
                        toast("No Smart TV detected. Enter IP manually or select Infrared.")
                    }
                }
            }
        }

        findViewById<Button>(R.id.btnConnect).setOnClickListener {
            vibrateTick()
            val ip = etTvIp.text.toString().trim()
            val brand = brands[spinnerBrand.selectedItemPosition]
            prefs.edit().putString("last_ip", ip).putInt("last_brand", spinnerBrand.selectedItemPosition).apply()
            connectToTv(ip, brand)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupButtons() {
        btnTabDpad.setOnClickListener {
            vibrateTick()
            layoutDpad.visibility = View.VISIBLE
            layoutNumpad.visibility = View.GONE
            btnTabDpad.setBackgroundResource(R.drawable.bg_btn_purple)
            btnTabDpad.setTextColor(0xFFFFFFFF.toInt())
            btnTabNumpad.setBackgroundColor(0x00000000)
            btnTabNumpad.setTextColor(0xFF8C80B0.toInt())
        }

        btnTabNumpad.setOnClickListener {
            vibrateTick()
            layoutDpad.visibility = View.GONE
            layoutNumpad.visibility = View.VISIBLE
            btnTabNumpad.setBackgroundResource(R.drawable.bg_btn_purple)
            btnTabNumpad.setTextColor(0xFFFFFFFF.toInt())
            btnTabDpad.setBackgroundColor(0x00000000)
            btnTabDpad.setTextColor(0xFF8C80B0.toInt())
        }

        // Stationary D-Pad directional buttons: glow bright purple without shifting position
        val dpadDirIds = listOf(R.id.btnUp, R.id.btnDown, R.id.btnLeft, R.id.btnRight)
        dpadDirIds.forEach { id ->
            findViewById<ImageButton>(id)?.setOnTouchListener { view, event ->
                val btn = view as ImageButton
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> btn.setColorFilter(0xFFE9D5FF.toInt())
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> btn.clearColorFilter()
                }
                false
            }
        }

        val controls = mapOf(
            R.id.btnPower to "KEY_POWER", R.id.btnMute to "KEY_MUTE",
            R.id.btnUp to "KEY_UP", R.id.btnDown to "KEY_DOWN",
            R.id.btnLeft to "KEY_LEFT", R.id.btnRight to "KEY_RIGHT",
            R.id.btnOk to "KEY_ENTER", R.id.btnBack to "KEY_BACK",
            R.id.btnHome to "KEY_HOME", R.id.btnMenu to "KEY_MENU",
            R.id.btnVolUp to "KEY_VOLUP", R.id.btnVolDown to "KEY_VOLDOWN",
            R.id.btnChUp to "KEY_CHUP", R.id.btnChDown to "KEY_CHDOWN",
            R.id.btnRewind to "KEY_REWIND", R.id.btnPlayPause to "KEY_PLAYPAUSE",
            R.id.btnForward to "KEY_FASTFORWARD", R.id.btnInfo to "KEY_INFO",
            R.id.btnSource to "KEY_SOURCE",
            R.id.btnNum0 to "KEY_0", R.id.btnNum1 to "KEY_1", R.id.btnNum2 to "KEY_2",
            R.id.btnNum3 to "KEY_3", R.id.btnNum4 to "KEY_4", R.id.btnNum5 to "KEY_5",
            R.id.btnNum6 to "KEY_6", R.id.btnNum7 to "KEY_7", R.id.btnNum8 to "KEY_8",
            R.id.btnNum9 to "KEY_9"
        )

        controls.forEach { (id, cmd) ->
            findViewById<View>(id)?.setOnClickListener {
                vibrateTick()
                sendKey(cmd)
            }
        }
    }

    private fun setupKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager

        findViewById<View>(R.id.btnToggleKeyboard).setOnClickListener {
            vibrateTick()
            if (layoutKeyboardBar.visibility == View.GONE) {
                layoutKeyboardBar.visibility = View.VISIBLE
                etRemoteTyping.requestFocus()
                imm?.showSoftInput(etRemoteTyping, InputMethodManager.SHOW_IMPLICIT)
            } else {
                imm?.hideSoftInputFromWindow(etRemoteTyping.windowToken, 0)
                layoutKeyboardBar.visibility = View.GONE
            }
        }

        findViewById<View>(R.id.btnHideKeyboard).setOnClickListener {
            vibrateTick()
            imm?.hideSoftInputFromWindow(etRemoteTyping.windowToken, 0)
            layoutKeyboardBar.visibility = View.GONE
        }

        etRemoteTyping.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                prevTextLen = s?.length ?: 0
            }
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val txt = s?.toString() ?: ""
                if (txt.length > prevTextLen && count > 0) {
                    sendText(txt.substring(start, start + count), false)
                } else if (txt.length < prevTextLen) {
                    sendKey("KEY_BACKSPACE")
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        etRemoteTyping.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                sendKey("KEY_ENTER")
                true
            } else false
        }

        findViewById<View>(R.id.btnKeyBackspace).setOnClickListener {
            vibrateTick()
            val t = etRemoteTyping.text
            if (t.isNotEmpty()) t.delete(t.length - 1, t.length) else sendKey("KEY_BACKSPACE")
        }
        findViewById<View>(R.id.btnKeySpace).setOnClickListener { vibrateTick(); etRemoteTyping.append(" ") }
        findViewById<View>(R.id.btnKeyClear).setOnClickListener { vibrateTick(); etRemoteTyping.setText("") }
        findViewById<View>(R.id.btnKeySend).setOnClickListener {
            vibrateTick()
            val full = etRemoteTyping.text.toString()
            if (full.isNotEmpty()) sendText(full, true)
            sendKey("KEY_ENTER")
        }
    }

    private fun connectToTv(ip: String, brand: TvBrand) {
        currentIp = ip
        currentBrand = brand
        closeSocket()

        if (brand == TvBrand.IR_UNIVERSAL) {
            val ir = getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
            val hasIr = try { ir?.hasIrEmitter() == true } catch (_: Exception) { false }
            setStatus(hasIr, if (hasIr) "Infrared Blaster Ready" else "No IR Hardware on this Phone")
            return
        }

        if (ip.isBlank()) {
            setStatus(false, "Please enter TV IP address")
            return
        }

        when (brand) {
            TvBrand.SAMSUNG -> {
                val app = Base64.encodeToString("UniversalRemote".toByteArray(), Base64.NO_WRAP)
                openNativeWebSocket(ip, 8001, "/api/v2/channels/samsung.remote.control?name=$app") { ok ->
                    setStatus(ok, if (ok) "Connected to Samsung TV" else "Failed to reach Samsung TV")
                }
            }
            TvBrand.LG -> {
                openNativeWebSocket(ip, 3000, "/") { ok ->
                    if (ok) {
                        sendWsFrame("""{"type":"register","id":"reg_0","payload":{"forcePairing":false,"pairingType":"PROMPT","manifest":{"manifestVersion":1,"permissions":["CONTROL_INPUT_TEXT","CONTROL_POWER","CONTROL_AUDIO","CONTROL_INPUT_MEDIA_PLAYBACK"]}}}""")
                    }
                    setStatus(ok, if (ok) "Connected to LG webOS" else "Failed to reach LG TV")
                }
            }
            TvBrand.ROKU -> setStatus(true, "Roku TV Ready ($ip)")
            TvBrand.ANDROID_TV -> setStatus(true, "Android TV Ready ($ip)")
            else -> {}
        }
    }

    private fun openNativeWebSocket(host: String, port: Int, path: String, cb: (Boolean) -> Unit) {
        executor.execute {
            try {
                val s = Socket()
                s.connect(InetSocketAddress(host, port), 3000)
                val out = s.getOutputStream()
                val req = "GET $path HTTP/1.1\r\n" +
                        "Host: $host:$port\r\n" +
                        "Upgrade: websocket\r\n" +
                        "Connection: Upgrade\r\n" +
                        "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n" +
                        "Sec-WebSocket-Version: 13\r\n\r\n"
                out.write(req.toByteArray(Charsets.UTF_8))
                out.flush()

                val inp = s.getInputStream()
                val headerBuf = ByteArray(1024)
                val read = inp.read(headerBuf)
                val resp = if (read > 0) String(headerBuf, 0, read) else ""
                if (resp.contains("101")) {
                    rawSocket = s
                    wsOut = out
                    runOnUiThread { cb(true) }
                } else {
                    s.close()
                    runOnUiThread { cb(false) }
                }
            } catch (_: Exception) {
                runOnUiThread { cb(false) }
            }
        }
    }

    private fun sendWsFrame(text: String) {
        executor.execute {
            try {
                val out = wsOut ?: return@execute
                val payload = text.toByteArray(Charsets.UTF_8)
                val mask = byteArrayOf(0x12, 0x34, 0x56, 0x78)
                out.write(0x81)
                if (payload.size <= 125) {
                    out.write(0x80 or payload.size)
                } else {
                    out.write(0x80 or 126)
                    out.write((payload.size shr 8) and 0xFF)
                    out.write(payload.size and 0xFF)
                }
                out.write(mask)
                val masked = ByteArray(payload.size) { i -> (payload[i].toInt() xor mask[i % 4].toInt()).toByte() }
                out.write(masked)
                out.flush()
            } catch (_: Exception) {}
        }
    }

    private fun sendKey(key: String) {
        when (currentBrand) {
            TvBrand.SAMSUNG -> sendWsFrame("""{"method":"ms.remote.control","params":{"Cmd":"Click","DataOfCmd":"$key","Option":"false","TypeOfRemote":"SendRemoteKey"}}""")
            TvBrand.LG -> {
                val uri = when (key) {
                    "KEY_POWER" -> "ssap://system/turnOff"
                    "KEY_VOLUP" -> "ssap://audio/volumeUp"
                    "KEY_VOLDOWN" -> "ssap://audio/volumeDown"
                    "KEY_MUTE" -> "ssap://audio/setMute"
                    "KEY_CHUP" -> "ssap://tv/channelUp"
                    "KEY_CHDOWN" -> "ssap://tv/channelDown"
                    "KEY_PLAYPAUSE" -> "ssap://media.controls/play"
                    "KEY_HOME" -> "ssap://system.launcher/launch"
                    else -> return
                }
                val extra = if (key == "KEY_MUTE") ""","payload":{"mute":true}""" else ""
                sendWsFrame("""{"id":"c_${lgMsgId++}","type":"request","uri":"$uri"$extra}""")
            }
            TvBrand.ROKU -> {
                val map = mapOf("KEY_POWER" to "Power", "KEY_HOME" to "Home", "KEY_BACK" to "Back", "KEY_UP" to "Up", "KEY_DOWN" to "Down", "KEY_LEFT" to "Left", "KEY_RIGHT" to "Right", "KEY_ENTER" to "Select", "KEY_VOLUP" to "VolumeUp", "KEY_VOLDOWN" to "VolumeDown", "KEY_MUTE" to "VolumeMute", "KEY_PLAYPAUSE" to "Play", "KEY_BACKSPACE" to "Backspace")
                map[key]?.let { postHttp("http://$currentIp:8060/keypress/$it") }
            }
            TvBrand.ANDROID_TV -> {
                val map = mapOf("KEY_POWER" to 26, "KEY_HOME" to 3, "KEY_BACK" to 4, "KEY_UP" to 19, "KEY_DOWN" to 20, "KEY_LEFT" to 21, "KEY_RIGHT" to 22, "KEY_ENTER" to 23, "KEY_VOLUP" to 24, "KEY_VOLDOWN" to 25, "KEY_MUTE" to 164, "KEY_PLAYPAUSE" to 85, "KEY_BACKSPACE" to 67)
                map[key]?.let { postHttp("http://$currentIp:8080/keyevent?code=$it") }
            }
            TvBrand.IR_UNIVERSAL -> {
                try {
                    val ir = getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
                    if (ir?.hasIrEmitter() == true) {
                        ir.transmit(38000, intArrayOf(9000, 4500, 560, 560, 560, 1690, 560, 560))
                    }
                } catch (_: Exception) {}
            }
        }
    }

    private fun sendText(text: String, full: Boolean) {
        when (currentBrand) {
            TvBrand.SAMSUNG -> {
                val b64 = Base64.encodeToString(text.toByteArray(), Base64.NO_WRAP)
                sendWsFrame("""{"method":"ms.remote.control","params":{"Cmd":"$b64","DataOfCmd":"base64","TypeOfRemote":"SendInputString"}}""")
            }
            TvBrand.LG -> {
                val esc = text.replace("\"", "\\\"")
                sendWsFrame("""{"id":"t_${lgMsgId++}","type":"request","uri":"ssap://com.webos.service.ime/insertText","payload":{"text":"$esc","replace":${if (full) 1 else 0}}}""")
            }
            TvBrand.ROKU -> executor.execute {
                for (c in text) postHttpSync("http://$currentIp:8060/keypress/Lit_${URLEncoder.encode(c.toString(), "UTF-8")}")
            }
            TvBrand.ANDROID_TV -> postHttp("http://$currentIp:8080/input?text=${URLEncoder.encode(text, "UTF-8")}")
            TvBrand.IR_UNIVERSAL -> {}
        }
    }

    private fun scanWifiTvs(onDone: (String?, TvBrand?) -> Unit) {
        executor.execute {
            val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val lock = try { wifi?.createMulticastLock("tv_ssdp")?.apply { acquire() } } catch (_: Exception) { null }
            var foundIp: String? = null
            var foundBrand: TvBrand? = null
            try {
                val query = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: ssdp:all\r\n\r\n".toByteArray()
                val sock = DatagramSocket().apply { soTimeout = 2200 }
                sock.send(DatagramPacket(query, query.size, InetAddress.getByName("239.255.255.250"), 1900))
                val buf = ByteArray(2048)
                val end = System.currentTimeMillis() + 2300
                while (System.currentTimeMillis() < end && foundIp == null) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        sock.receive(pkt)
                        val body = String(pkt.data, 0, pkt.length).lowercase()
                        foundBrand = when {
                            body.contains("samsung") -> TvBrand.SAMSUNG
                            body.contains("webos") || body.contains("lge") -> TvBrand.LG
                            body.contains("roku") -> TvBrand.ROKU
                            body.contains("android") || body.contains("google") || body.contains("bravia") -> TvBrand.ANDROID_TV
                            else -> null
                        }
                        if (foundBrand != null) foundIp = pkt.address.hostAddress
                    } catch (_: Exception) { break }
                }
                sock.close()
            } catch (_: Exception) {} finally {
                try { if (lock?.isHeld == true) lock.release() } catch (_: Exception) {}
            }
            onDone(foundIp, foundBrand)
        }
    }

    private fun postHttp(urlStr: String) = executor.execute { postHttpSync(urlStr) }

    private fun postHttpSync(urlStr: String) {
        try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2000
                readTimeout = 2000
                doOutput = true
            }
            conn.responseCode
            conn.disconnect()
        } catch (_: Exception) {}
    }

    private fun setStatus(ok: Boolean, msg: String) {
        viewStatusDot.setBackgroundColor(if (ok) 0xFF10B981.toInt() else 0xFFEF4444.toInt())
        toast(msg)
    }

    @Suppress("DEPRECATION")
    private fun vibrateTick() {
        try {
            val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                v.vibrate(18)
            }
        } catch (_: Exception) {}
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun closeSocket() {
        try { wsOut?.close() } catch (_: Exception) {}
        try { rawSocket?.close() } catch (_: Exception) {}
        wsOut = null
        rawSocket = null
    }

    override fun onDestroy() {
        closeSocket()
        super.onDestroy()
    }
}
