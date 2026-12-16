package mg.kidstv.app

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import mg.kidstv.app.databinding.ActivityParentBinding

class ParentActivity : AppCompatActivity() {

    private lateinit var b: ActivityParentBinding
    private lateinit var prefs: Prefs
    private val limits = intArrayOf(0, 10, 15, 20, 30, 45)
    private val labels = arrayOf("Tsy misy fetra", "10 minitra", "15 minitra", "20 minitra", "30 minitra", "45 minitra")
    private var items = listOf<KidVideo>()

    private val picker =
        registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
            if (uris.isNotEmpty()) importAll(uris)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityParentBinding.inflate(layoutInflater)
        setContentView(b.root)
        prefs = Prefs(this)

        b.etName.setText(prefs.childName)
        b.spLimit.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        b.spLimit.setSelection(limits.indexOf(prefs.limitMinutes).coerceAtLeast(0))
        b.swAuto.isChecked = prefs.autoNext

        b.btnAdd.setOnClickListener { picker.launch("video/*") }
        b.btnSave.setOnClickListener {
            prefs.childName = b.etName.text.toString()
            prefs.limitMinutes = limits[b.spLimit.selectedItemPosition]
            prefs.autoNext = b.swAuto.isChecked
            setResult(RESULT_OK)
            finish()
        }
        b.listVideos.setOnItemClickListener { _, _, pos, _ ->
            val v = items[pos]
            AlertDialog.Builder(this)
                .setMessage("Hamafa ny \"${v.title}\" ?")
                .setPositiveButton("Fafao") { _, _ -> VideoRepository.delete(this, v); refresh() }
                .setNegativeButton("Tsia", null)
                .show()
        }
        refresh()
    }

    private fun refresh() {
        items = VideoRepository.load(this).filter { it.deletable }
        b.listVideos.adapter = ArrayAdapter(
            this, android.R.layout.simple_list_item_1, items.map { "🗑  ${it.title}" }
        )
    }

    private fun importAll(uris: List<android.net.Uri>) {
        b.progress.visibility = android.view.View.VISIBLE
        Thread {
            val ok = uris.count { VideoRepository.import(this, it) }
            runOnUiThread {
                b.progress.visibility = android.view.View.GONE
                Toast.makeText(this, "Voampy: $ok/${uris.size}", Toast.LENGTH_SHORT).show()
                refresh()
            }
        }.start()
    }
}
