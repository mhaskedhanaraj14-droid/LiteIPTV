package com.lite.iptv

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var playerView: PlayerView
    private lateinit var drawerContainer: LinearLayout
    private lateinit var rvChannels: RecyclerView
    private lateinit var btnLoadUrl: Button
    private lateinit var tvStatus: TextView

    private var player: ExoPlayer? = null
    private lateinit var adapter: ChannelAdapter
    private var channels: List<Channel> = emptyList()
    private var currentIndex: Int = -1

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webServer: LocalWebServer? = null

    private val defaultPlaylist = "https://github.io"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        playerView = findViewById(R.id.playerView)
        drawerContainer = findViewById(R.id.drawerContainer)
        rvChannels = findViewById(R.id.rvChannels)
        btnLoadUrl = findViewById(R.id.btnLoadUrl)
        tvStatus = findViewById(R.id.tvStatus)

        // PlayerView ko focus lene se rokein taaki remote ke buttons sahi se kaam karein
        playerView.isFocusable = false
        playerView.useController = false

        adapter = ChannelAdapter { index, _ ->
            playChannel(index)
            hideDrawer()
        }
        rvChannels.layoutManager = LinearLayoutManager(this)
        rvChannels.adapter = adapter

        btnLoadUrl.setOnClickListener { showUrlDialog() }

        initPlayer()

        val savedUrl = getPrefs().getString("m3u_url", defaultPlaylist) ?: defaultPlaylist
        loadPlaylist(savedUrl)
    }

    private fun initPlayer() {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(4000, 12000, 1500, 3000)
            .build()

        player = ExoPlayer.Builder(this)
            .setLoadControl(loadControl)
            .build().apply {
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        showStatus("Stream offline or unsupported")
                    }
                })
            }
        playerView.player = player
    }

    private fun loadPlaylist(url: String) {
        showStatus("Loading playlist...")
        executor.execute {
            try {
                val parsed = M3uParser.fetchAndParse(url)
                mainHandler.post {
                    if (parsed.isNotEmpty()) {
                        channels = parsed
                        adapter.submitList(channels)
                        getPrefs().edit().putString("m3u_url", url).apply()
                        showStatus("Loaded ${channels.size} channels")
                        playChannel(0)
                    } else {
                        showStatus("No channels found in M3U")
                    }
                }
            } catch (e: Exception) {
                mainHandler.post {
                    showStatus("Failed to load playlist")
                }
            }
        }
    }

    private fun playChannel(index: Int) {
        if (index !in channels.indices) return
        currentIndex = index
        val channel = channels[index]
        adapter.setPlayingIndex(index)
        showStatus("${index + 1}. ${channel.name}")

        player?.apply {
            stop()
            clearMediaItems()
            setMediaItem(MediaItem.fromUri(channel.url))
            prepare()
            playWhenReady = true
        }
    }

    private fun showUrlDialog() {
        val currentUrl = getPrefs().getString("m3u_url", defaultPlaylist) ?: defaultPlaylist
        val input = EditText(this).apply {
            setText(currentUrl)
            setSingleLine(true)
        }

        var dialog: AlertDialog? = null
        webServer = LocalWebServer { phoneUrl ->
            mainHandler.post {
                dialog?.dismiss()
                loadPlaylist(phoneUrl)
            }
        }
        val localAddress = webServer?.start(this)
        val message = if (localAddress != null) {
            "Enter M3U URL or open $localAddress on your phone browser:"
        } else {
            "Enter M3U or M3U8 playlist URL:"
        }

        dialog = AlertDialog.Builder(this)
            .setTitle("Load M3U Playlist")
            .setMessage(message)
            .setView(input)
            .setPositiveButton("Load") { _, _ ->
                val entered = input.text.toString().trim()
                if (entered.isNotEmpty()) loadPlaylist(entered)
            }
            .setNegativeButton("Cancel", null)
            .setOnDismissListener {
                webServer?.stop()
                webServer = null
            }
            .create()
        dialog.show()
    }

    private fun showDrawer() {
        drawerContainer.visibility = View.VISIBLE
        rvChannels.post {
            val target = if (currentIndex >= 0) currentIndex else 0
            rvChannels.scrollToPosition(target)
            rvChannels.findViewHolderForAdapterPosition(target)?.itemView?.requestFocus()
                ?: btnLoadUrl.requestFocus()
        }
    }

    private fun hideDrawer() {
        drawerContainer.visibility = View.GONE
    }

    private fun showStatus(text: String) {
        tvStatus.text = text
        tvStatus.visibility = View.VISIBLE
        mainHandler.removeCallbacks(hideStatusRunnable)
        mainHandler.postDelayed(hideStatusRunnable, 3500)
    }

    private val hideStatusRunnable = Runnable {
        tvStatus.visibility = View.GONE
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val isDrawerOpen = drawerContainer.visibility == View.VISIBLE

            when (event.keyCode) {
                KeyEvent.KEYCODE_BACK -> {
                    if (!isDrawerOpen) {
                        showDrawer()
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (!isDrawerOpen) {
                        showDrawer()
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> {
                    if (!isDrawerOpen && channels.isNotEmpty()) {
                        val prev = if (currentIndex - 1 < 0) channels.size - 1 else currentIndex - 1
                        playChannel(prev)
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                    if (!isDrawerOpen && channels.isNotEmpty()) {
                        val next = if (currentIndex + 1 >= channels.size) 0 else currentIndex + 1
                        playChannel(next)
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onStop() {
        super.onStop()
        player?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        webServer?.stop()
        player?.release()
        player = null
        executor.shutdownNow()
    }

    private fun getPrefs() = getSharedPreferences("lite_iptv_prefs", Context.MODE_PRIVATE)
}
