package com.example.quicknoteoverlay

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class NoteDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_note_detail)

        val ts = intent.getStringExtra("ts").orEmpty()
        val text = intent.getStringExtra("text").orEmpty()

        val title = findViewById<TextView>(R.id.txtTitle)
        val body = findViewById<TextView>(R.id.txtBody)
        val btnShare = findViewById<Button>(R.id.btnShare)

        title.text = ts
        body.text = text

        btnShare.setOnClickListener {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            startActivity(Intent.createChooser(share, "Share note"))
        }
    }
}
