package mg.kidstv.app

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.media3.exoplayer.ExoPlayer
import androidx.recyclerview.widget.RecyclerView
import mg.kidstv.app.databinding.ItemVideoBinding

/** Pejy iray isaky ny video (scroll mitsangana). Loko malefaka miovaova isaky ny pejy. */
class VideoAdapter(
    private val videos: List<KidVideo>,
    private val onTap: () -> Unit
) :
    RecyclerView.Adapter<VideoAdapter.VH>() {

    var player: ExoPlayer? = null
    var currentPos = -1

    class VH(val b: ItemVideoBinding) : RecyclerView.ViewHolder(b.root)

    private val palette = intArrayOf(
        Color.parseColor("#FFF3C4"), Color.parseColor("#C8F2D4"),
        Color.parseColor("#FFD6E0"), Color.parseColor("#CDE7FF"),
        Color.parseColor("#E8D9FF")
    )

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val vh = VH(ItemVideoBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        vh.b.playerView.setOnClickListener { onTap() } // tsindrio = pause / play
        return vh
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        h.b.root.setBackgroundColor(palette[position % palette.size])
    }

    override fun onViewAttachedToWindow(h: VH) {
        h.b.playerView.player = if (h.bindingAdapterPosition == currentPos) player else null
    }

    override fun onViewRecycled(h: VH) {
        h.b.playerView.player = null
    }

    override fun getItemCount() = videos.size

    /** Ampifandraiso amin'ny pejy ankehitriny ny player tokana. */
    fun attach(rv: RecyclerView, pos: Int, p: ExoPlayer?) {
        currentPos = pos
        player = p
        for (i in 0 until rv.childCount) {
            val h = rv.getChildViewHolder(rv.getChildAt(i)) as VH
            h.b.playerView.player = if (h.bindingAdapterPosition == pos) p else null
        }
    }
}
