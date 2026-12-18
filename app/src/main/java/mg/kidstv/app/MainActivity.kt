package mg.kidstv.app

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import mg.kidstv.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private lateinit var prefs: Prefs
    private var player: ExoPlayer? = null
    private var pool = listOf<KidVideo>()              // ny video rehetra misy
    private val videos = mutableListOf<KidVideo>()    // filaharana aleatoire mitombo tsy tapaka
    private var adapter: VideoAdapter? = null
    private var current = 0

    private val handler = Handler(Looper.getMainLooper())
    private var usedMs = 0L
    private var resumedAt = 0L
    private var timeUp = false
    private val timeUpRunnable = Runnable { onTimeUp() }

    private val parentLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            if (r.resultCode == RESULT_OK) { // ray aman-dreny nitahiry => averina ny fotoana
                usedMs = 0; timeUp = false
                b.overlay.visibility = View.GONE
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        prefs = Prefs(this)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        hideSystemBars()

        // Tsy afaka mivoaka amin'ny bokotra "Back" ny zaza
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* tsy manao na inona na inona */ }
        })

        b.pager.orientation = ViewPager2.ORIENTATION_VERTICAL
        b.pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) { playAt(position) }
        })

        b.btnParent.setOnLongClickListener {
            ParentGate.ask(this) { parentLauncher.launch(Intent(this, ParentActivity::class.java)) }
            true
        }
        showGreeting()
    }

    private fun showGreeting() {
        val n = prefs.childName
        b.greeting.text = if (n.isEmpty()) "Salama! 🌈" else "Salama, $n! 🌈"
        b.greeting.alpha = 1f
        b.greeting.animate().alpha(0f).setStartDelay(3500).setDuration(800).start()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, b.root).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onStart() {
        super.onStart()
        player = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) {
                        if (pool.size > 1 && prefs.autoNext) goTo(current + 1)
                        else { seekTo(0); play() } // video tokana => averina
                    }
                }
            })
        }
        loadVideos()
    }

    private fun loadVideos() {
        val fresh = VideoRepository.load(this)
        val changed = adapter == null || fresh.map { it.id } != pool.map { it.id }
        pool = fresh
        b.emptyView.visibility = if (pool.isEmpty()) View.VISIBLE else View.GONE
        if (changed) {
            videos.clear()
            extendSeq(notify = false)
            adapter = VideoAdapter(videos) { togglePlay() }
            b.pager.adapter = adapter
            current = 0
        }
        b.pager.post { playAt(current.coerceAtMost((videos.size - 1).coerceAtLeast(0))) }
    }

    /**
     * Manampy video vaovao amin'ny faran'ny filaharana, amin'ny filaharana SOLOFO (aleatoire).
     * Ny video rehetra dia miseho indray mandeha isaky ny "boucle", ary tsy mitovy
     * amin'ny teo aloha ny voalohany amin'ny boucle vaovao.
     */
    private fun extendSeq(notify: Boolean) {
        if (pool.isEmpty()) return
        var batch = pool.shuffled()
        if (pool.size > 1 && videos.isNotEmpty() && batch.first().id == videos.last().id) {
            batch = batch.drop(1) + batch.first()
        }
        val start = videos.size
        videos.addAll(batch)
        if (notify) adapter?.notifyItemRangeInserted(start, batch.size)
    }

    private fun goTo(i: Int) { b.pager.setCurrentItem(i, true) }

    /** Tsindrio ny efijery: pause; tsindrio indray: play. */
    private fun togglePlay() {
        val p = player ?: return
        if (timeUp || videos.isEmpty()) return
        b.tapIcon.animate().cancel()
        if (p.isPlaying || (p.playWhenReady && p.playbackState == Player.STATE_BUFFERING)) {
            p.pause()
            b.tapIcon.text = "⏸️"
            b.tapIcon.alpha = 0.9f // mijanona hita mandra-pamerenana
        } else {
            if (p.playbackState == Player.STATE_ENDED) p.seekTo(0)
            p.play()
            b.tapIcon.text = "▶️"
            b.tapIcon.alpha = 0.9f
            b.tapIcon.animate().alpha(0f).setStartDelay(500).setDuration(400).start()
        }
    }

    private fun playAt(pos: Int) {
        val p = player ?: return
        if (videos.isEmpty() || pos !in videos.indices) return
        current = pos
        if (pos >= videos.size - 3) b.pager.post { extendSeq(notify = true) }
        attach(pos)
        b.tapIcon.animate().cancel()
        b.tapIcon.alpha = 0f
        if (timeUp) return
        p.setMediaItem(MediaItem.fromUri(videos[pos].uri))
        p.prepare()
        p.playWhenReady = true
    }

    private fun attach(pos: Int) {
        val rv = b.pager.getChildAt(0) as RecyclerView
        adapter?.attach(rv, pos, player)
    }

    // ---- Fetran'ny fotoana ----
    override fun onResume() {
        super.onResume()
        resumedAt = SystemClock.elapsedRealtime()
        val limit = prefs.limitMinutes * 60_000L
        if (limit > 0 && !timeUp) {
            val left = limit - usedMs
            if (left <= 0) onTimeUp() else handler.postDelayed(timeUpRunnable, left)
        }
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(timeUpRunnable)
        usedMs += SystemClock.elapsedRealtime() - resumedAt
    }

    private fun onTimeUp() {
        timeUp = true
        player?.pause()
        b.overlay.visibility = View.VISIBLE
    }

    override fun onStop() {
        super.onStop()
        adapter?.let { a ->
            a.player = null
            val rv = b.pager.getChildAt(0) as RecyclerView
            a.attach(rv, -1, null)
        }
        player?.release()
        player = null
    }
}
