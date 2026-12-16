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
    private var videos = listOf<KidVideo>()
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
        hideSystemBars()

        // Tsy afaka mivoaka amin'ny bokotra "Back" ny zaza
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* tsy manao na inona na inona */ }
        })

        b.pager.orientation = ViewPager2.ORIENTATION_VERTICAL
        b.pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) { playAt(position) }
        })

        b.btnNext.setOnClickListener { goTo(if (current + 1 < videos.size) current + 1 else 0) }
        b.btnPrev.setOnClickListener { goTo(if (current > 0) current - 1 else videos.size - 1) }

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
                        if (videos.size > 1 && prefs.autoNext) goTo((current + 1) % videos.size)
                        else { seekTo(0); play() } // video tokana => averina
                    }
                }
            })
        }
        loadVideos()
    }

    private fun loadVideos() {
        val fresh = VideoRepository.load(this)
        val changed = adapter == null || fresh.map { it.id } != videos.map { it.id }
        videos = fresh
        b.emptyView.visibility = if (videos.isEmpty()) View.VISIBLE else View.GONE
        b.btnPrev.visibility = if (videos.size > 1) View.VISIBLE else View.GONE
        b.btnNext.visibility = if (videos.size > 1) View.VISIBLE else View.GONE
        if (changed) {
            adapter = VideoAdapter(videos)
            b.pager.adapter = adapter
            current = 0
        }
        b.pager.post { playAt(current.coerceAtMost((videos.size - 1).coerceAtLeast(0))) }
    }

    private fun goTo(i: Int) { b.pager.setCurrentItem(i, true) }

    private fun playAt(pos: Int) {
        val p = player ?: return
        if (videos.isEmpty() || pos !in videos.indices) return
        current = pos
        attach(pos)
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
