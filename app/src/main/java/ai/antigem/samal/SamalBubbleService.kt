package ai.antigem.samal

import ai.antigem.MainActivity
import ai.antigem.R
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Buddy-Merged Floating SAMAL Gold Overlay Bubble inside AntiGem.
 * Floats over any app, snaps to screen edges, reads live Android screen via Accessibility,
 * and chats directly with your Unrestricted GitHub Codespaces GGUF / OpenRouter / GitHub Models!
 */
class SamalBubbleService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private lateinit var bubbleLp: WindowManager.LayoutParams
    private val main = Handler(Looper.getMainLooper())

    private fun dp(v: Int): Int = Math.round(v * resources.displayMetrics.density)
    private fun boxBg(fill: Int, stroke: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radiusDp).toFloat()
        setStroke(dp(1), stroke)
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (bubble == null) showBubble()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showBubble() {
        if (!Settings.canDrawOverlays(this) || bubble != null) return
        val size = dp(56)
        val iv = ImageView(this).apply {
            setImageResource(R.drawable.samal_brand)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = boxBg(0xFF1B130E.toInt(), 0xFFE4A235.toInt(), 28)
            clipToOutline = true
            elevation = dp(12).toFloat()
        }
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        bubbleLp = WindowManager.LayoutParams(
            size, size, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(240)
        }
        val screenW = resources.displayMetrics.widthPixels
        iv.setOnTouchListener(object : View.OnTouchListener {
            var ix = 0; var iy = 0; var tx = 0f; var ty = 0f; var down = 0L; var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { ix = bubbleLp.x; iy = bubbleLp.y; tx = e.rawX; ty = e.rawY; down = System.currentTimeMillis(); moved = false; return true }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - tx).toInt(); val dy = (e.rawY - ty).toInt()
                        if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) moved = true
                        bubbleLp.x = ix + dx; bubbleLp.y = iy + dy
                        wm.updateViewLayout(iv, bubbleLp); return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved && System.currentTimeMillis() - down < 420) togglePanel()
                        else {
                            val m = dp(10)
                            bubbleLp.x = if (bubbleLp.x + size / 2 < screenW / 2) m else (screenW - size - m)
                            wm.updateViewLayout(iv, bubbleLp)
                        }
                        return true
                    }
                }
                return false
            }
        })
        bubble = iv
        wm.addView(iv, bubbleLp)
    }

    private fun togglePanel() {
        if (panel != null) hidePanel() else showPanel()
    }

    private fun showPanel() {
        if (panel != null) return
        val bg = 0xFF1B130E.toInt()
        val gold = 0xFFE4A235.toInt()
        val ivory = 0xFFF6ECD9.toInt()
        val dim = 0xFFB5A38A.toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = boxBg(bg, 0x66E4A235, 22)
            elevation = dp(16).toFloat()
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "SAMAL Cortex • Buddy"
            setTextColor(gold)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val btnStudio = Button(this).apply {
            isAllCaps = false; text = "Studio"; textSize = 11.5f; setTextColor(ivory)
            background = boxBg(0xFF2B1A10.toInt(), 0x33F6ECD9, 10)
            setPadding(dp(10), 0, dp(10), 0)
            layoutParams = LinearLayout.LayoutParams(-2, dp(32)).apply { marginEnd = dp(6) }
            setOnClickListener {
                startActivity(Intent(this@SamalBubbleService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                })
                hidePanel()
            }
        }
        val close = TextView(this).apply {
            text = "✕"; setTextColor(ivory); textSize = 18f; setPadding(dp(8), 0, dp(4), 0)
            setOnClickListener { hidePanel() }
        }
        header.addView(title); header.addView(btnStudio); header.addView(close)
        root.addView(header)

        val chatScroll = ScrollView(this).apply {
            background = boxBg(0xFF110C09.toInt(), 0x1AF6ECD9, 14)
            layoutParams = LinearLayout.LayoutParams(-1, dp(220)).apply { topMargin = dp(8); bottomMargin = dp(8) }
        }
        val chat = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        chatScroll.addView(chat)
        root.addView(chatScroll)

        fun append(who: String, text: String, isUser: Boolean) {
            val tv = TextView(this).apply {
                this.text = "$who: $text"
                setTextColor(if (isUser) gold else ivory)
                textSize = 13f
                setPadding(0, dp(4), 0, dp(4))
            }
            chat.addView(tv)
            chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }
        }

        val input = EditText(this).apply {
            hint = "Ask SAMAL (Unrestricted / Screen)..."
            setHintTextColor(dim); setTextColor(ivory); textSize = 13.5f
            background = boxBg(0xFF261B13.toInt(), 0x22F6ECD9, 14)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        root.addView(input)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
        }
        val btnScreen = Button(this).apply {
            isAllCaps = false; text = "Read Screen"; textSize = 12f; setTextColor(gold)
            background = boxBg(0xFF261B13.toInt(), 0x44E4A235, 12)
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(8) }
            setOnClickListener {
                val acc = SamalAccessibilityService.get()
                val tree = acc?.readScreenTree() ?: "Accessibility OFF — enable in SAMAL Hub."
                append("Screen", tree.take(450), false)
                input.setText("Analyze screen:\n${tree.take(450)}")
            }
        }
        val btnSend = Button(this).apply {
            isAllCaps = false; text = "Send"; textSize = 12.5f; setTextColor(Color.parseColor("#110C09"))
            setTypeface(null, Typeface.BOLD)
            background = boxBg(gold, gold, 12)
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f)
            setOnClickListener {
                val q = input.text.toString().trim()
                if (q.isEmpty()) return@setOnClickListener
                input.setText("")
                append("You", q, true)
                Thread {
                    val (_, reply) = SamalUnrestrictedHub.quickChat(this@SamalBubbleService, q)
                    main.post { append("SAMAL", reply, false) }
                }.start()
            }
        }
        row.addView(btnScreen); row.addView(btnSend)
        root.addView(row)

        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(
            dp(334), WindowManager.LayoutParams.WRAP_CONTENT, type,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(90) }
        panel = root
        wm.addView(root, lp)
    }

    private fun hidePanel() {
        panel?.let { runCatching { wm.removeView(it) } }
        panel = null
    }

    override fun onDestroy() {
        hidePanel()
        bubble?.let { runCatching { wm.removeView(it) } }
        bubble = null
        super.onDestroy()
    }
}
