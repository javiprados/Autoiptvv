package com.example.autoiptv

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import androidx.media3.ui.PlayerView

class MainActivity : AppCompatActivity() {
    private lateinit var playerView: PlayerView
    private lateinit var search: EditText
    private lateinit var adapter: ArrayAdapter<String>
    private val shown = ArrayList<Channel>()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = dp(8)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        playerView = PlayerView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(220))
        }
        val urlBox = EditText(this).apply {
            hint = "Enlace M3U / M3U8 / Xtream (get.php)"
            setSingleLine()
            setText(Repo.savedUrl(this@MainActivity))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val load = Button(this).apply { text = "Cargar" }
        val row = LinearLayout(this).apply { addView(urlBox); addView(load) }
        search = EditText(this).apply { hint = "Buscar canal o grupo"; setSingleLine() }
        val list = ListView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, ArrayList<String>())
        list.adapter = adapter

        root.addView(playerView); root.addView(row); root.addView(search); root.addView(list)
        setContentView(root)

        list.setOnItemClickListener { _, _, pos, _ ->
            shown.getOrNull(pos)?.let { PlayerHolder.play(this, it) }
        }
        search.addTextChangedListener { refresh() }

        load.setOnClickListener {
            val u = urlBox.text.toString().trim()
            if (u.isEmpty()) return@setOnClickListener
            load.isEnabled = false
            Thread {
                val r = runCatching { Repo.fetch(applicationContext, u) }
                runOnUiThread {
                    load.isEnabled = true
                    r.onSuccess { refresh(); toast("${it.size} canales cargados") }
                        .onFailure { toast("Error: ${it.message}") }
                }
            }.start()
        }

        if (Repo.channels.isEmpty()) {
            Thread {
                Repo.ensureLoaded(applicationContext)
                runOnUiThread { refresh() }
            }.start()
        } else refresh()
    }

    override fun onStart() {
        super.onStart()
        playerView.player = PlayerHolder.get(this)
    }

    override fun onStop() {
        playerView.player = null
        super.onStop()
    }

    private fun refresh() {
        val q = search.text.toString().trim().lowercase()
        shown.clear()
        shown.addAll(
            Repo.channels.filter {
                q.isEmpty() || it.name.lowercase().contains(q) || it.group.lowercase().contains(q)
            }.take(2000)
        )
        adapter.clear()
        adapter.addAll(shown.map { it.name + "  ·  " + it.group })
        adapter.notifyDataSetChanged()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
