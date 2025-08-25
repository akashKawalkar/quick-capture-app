package com.example.quicknoteoverlay

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val createDocLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            val ok = NoteStorageManager.exportToUri(this, uri)
            Toast.makeText(
                this,
                if (ok) "Exported to selected file" else "Export failed",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Overlay permission launcher: uses OpenDocumentTree isn’t appropriate; manage via Settings intent.
    // We’ll just launch the Settings screen and rely on onResume check instead of deprecated callbacks.
    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val btnLaunchOverlay = findViewById<Button>(R.id.btnLaunchOverlay)
        val btnExport = findViewById<Button>(R.id.btnExportNotes)
        val btnView = findViewById<Button>(R.id.btnViewNotes)
        btnView.setOnClickListener {
            startActivity(Intent(this, NoteListActivity::class.java))
        }

        btnLaunchOverlay.setOnClickListener {
            ensureOverlayThenShow()
        }

        btnExport.setOnClickListener {
            createDocLauncher.launch("quicknote.txt")
        }
    }

    override fun onResume() {
        super.onResume()
        // If user came back from Settings overlay screen, try starting overlay
        // Comment out if auto-start is not desired.
        // ensureOverlayThenShow()
    }

    private fun ensureOverlayThenShow() {
        val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
        if (!canOverlay) {
            requestOverlayPermission()
            Toast.makeText(this, "Please grant overlay permission, then come back.", Toast.LENGTH_SHORT).show()
        } else {
            startOverlayService()
        }
    }

    private fun startOverlayService() {
        val serviceIntent = Intent(this, FloatingService::class.java).apply {
            putExtra("SHOW_EDITOR_NOW", true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }
}
