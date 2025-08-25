package com.example.quicknoteoverlay

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class NoteListActivity : AppCompatActivity() {

    private lateinit var recycler: RecyclerView
    private lateinit var adapter: NoteListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_note_list)

        recycler = findViewById(R.id.recyclerNotes)
        recycler.layoutManager = LinearLayoutManager(this)

        adapter = NoteListAdapter { entry ->
            val i = Intent(this, NoteDetailActivity::class.java).apply {
                putExtra("ts", entry.timestampIso)
                putExtra("text", entry.text)
            }
            startActivity(i)
        }
        recycler.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        val items = NoteStorageManager.loadAllNotes(this)
        adapter.submit(items)
    }
}

private class NoteListAdapter(
    private val onClick: (NoteEntry) -> Unit
) : RecyclerView.Adapter<NoteVH>() {

    private val data = mutableListOf<NoteEntry>()

    fun submit(items: List<NoteEntry>) {
        data.clear()
        data.addAll(items)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): NoteVH {
        val v = android.view.LayoutInflater.from(parent.context)
            .inflate(R.layout.row_note, parent, false)
        return NoteVH(v, onClick)
    }

    override fun onBindViewHolder(holder: NoteVH, position: Int) {
        holder.bind(data[position])
    }

    override fun getItemCount(): Int = data.size
}

private class NoteVH(
    itemView: android.view.View,
    private val onClick: (NoteEntry) -> Unit
) : RecyclerView.ViewHolder(itemView) {

    private val title: android.widget.TextView = itemView.findViewById(R.id.txtTitle)
    private val subtitle: android.widget.TextView = itemView.findViewById(R.id.txtSubtitle)

    private var current: NoteEntry? = null

    init {
        itemView.setOnClickListener {
            current?.let(onClick)
        }
    }

    fun bind(item: NoteEntry) {
        current = item
        title.text = item.timestampIso
        val preview = item.text.replace("\n", " ").take(80)
        subtitle.text = preview
    }
}
