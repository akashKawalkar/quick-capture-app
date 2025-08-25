package com.example.quicknoteoverlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlin.math.abs

class FloatingService : Service() {

    private lateinit var windowManager: WindowManager

    private var bubbleView: View? = null
    private var editorView: View? = null

    private val CHANNEL_ID = "quicknote_overlay_channel"
    private val NOTIF_ID = 1011

    // Bubble drag tracking
    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var isClick = false

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForeground(NOTIF_ID, buildNotification())
        addBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val showNow = intent?.getBooleanExtra("SHOW_EDITOR_NOW", false) == true
        if (showNow) {
            if (editorView == null) showEditor() else focusEditor()
        }
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Quick Note Overlay",
                NotificationManager.IMPORTANCE_MIN
            )
            nm.createNotificationChannel(ch)
        }

        val openIntent = Intent(this, FloatingService::class.java).apply {
            putExtra("SHOW_EDITOR_NOW", true)
        }
        val pendingFlags =
            if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            else PendingIntent.FLAG_UPDATE_CURRENT
        val openPending = PendingIntent.getService(this, 0, openIntent, pendingFlags)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle("Quick Note is running")
            .setContentText("Tap to open editor")
            .setOngoing(true)
            .addAction(0, "Open Notepad", openPending)
            .build()
    }

    private fun addBubble() {
        if (bubbleView != null) return

        bubbleView = LayoutInflater.from(this).inflate(R.layout.bubble, null)

        val params = WindowManager.LayoutParams(
            dpToPx(75),
            dpToPx(75),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 60
            y = 60
        }

        bubbleView!!.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isClick = true
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) isClick = false
                    params.x = initialX + dx
                    params.y = initialY + dy
                    windowManager.updateViewLayout(bubbleView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isClick) {
                        showEditor()
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(bubbleView, params)
    }

    private fun removeBubble() {
        bubbleView?.let {
            windowManager.removeView(it)
            bubbleView = null
        }
    }

    private fun showEditor() {
        if (editorView != null) {
            focusEditor()
            return
        }

        editorView = LayoutInflater.from(this).inflate(R.layout.overlay_note, null)

        // IMPORTANT: Do NOT set NOT_FOCUSABLE for the editor window
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP
            x = 0
            y = 0
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        windowManager.addView(editorView, params)

        val editText = editorView!!.findViewById<EditText>(R.id.editTextNote)
        val btnClose = editorView!!.findViewById<ImageView>(R.id.btn_close)
        val btnSave = editorView!!.findViewById<ImageView>(R.id.btn_save)

        // Restore only if you intentionally keep last text; otherwise leave blank
        val last = NoteStorageManager.getCurrentText(this)
        if (last.isNotEmpty()) {
            editText.setText(last)
            editText.setSelection(editText.text?.length ?: 0)
        }

        // Focus + IME show: posted + small fallback retries
        editText.isFocusable = true
        editText.isFocusableInTouchMode = true
        editText.requestFocus()

        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

        editText.post {
            imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
        }
        editText.postDelayed({
            if (!imm.isActive(editText)) {
                imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
            }
        }, 100)
        editText.postDelayed({
            if (!imm.isActive(editText)) {
                // Last-resort fallback for stubborn OEMs
                imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0)
            }
        }, 180)

        // Auto-save
        editText.addTextChangedListener(SimpleTextWatcher { text ->
            NoteStorageManager.saveLiveText(this, text)
        })

        btnSave.setOnClickListener {
            val text = editText.text?.toString().orEmpty()
            NoteStorageManager.saveLiveText(this, text)
            NoteStorageManager.appendSavedNote(this, text)
            editText.setText("")
            NoteStorageManager.clearLiveText(this)
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
            hideEditor()
        }

        btnClose.setOnClickListener {
            hideEditor()
        }
    }

    private fun focusEditor() {
        val editText = editorView?.findViewById<EditText>(R.id.editTextNote) ?: return
        editText.requestFocus()

        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

        editText.post {
            imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
        }
        editText.postDelayed({
            if (!imm.isActive(editText)) {
                imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
            }
        }, 100)
        editText.postDelayed({
            if (!imm.isActive(editText)) {
                imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0)
            }
        }, 180)
    }

    private fun hideEditor() {
        editorView?.let {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            val et = it.findViewById<EditText>(R.id.editTextNote)
            imm.hideSoftInputFromWindow(et.windowToken, 0)
            windowManager.removeView(it)
            editorView = null
        }
        if (bubbleView == null) addBubble()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (editorView?.parent != null) windowManager.removeView(editorView)
        if (bubbleView?.parent != null) windowManager.removeView(bubbleView)
        editorView = null
        bubbleView = null
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

/** Helper TextWatcher */
private class SimpleTextWatcher(
    private val onChange: (String) -> Unit
) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
    override fun afterTextChanged(s: android.text.Editable?) {
        onChange(s?.toString().orEmpty())
    }
}
