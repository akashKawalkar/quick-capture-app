package com.example.quicknoteoverlay

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class NotesActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val textView = TextView(this)
        textView.text = NoteStorageManager.getCurrentText(this).ifBlank { "No notes yet." }
        textView.setPadding(16, 16, 16, 16)
        setContentView(textView)
    }
}
