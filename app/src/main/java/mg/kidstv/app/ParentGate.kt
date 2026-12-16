package mg.kidstv.app

import android.content.Context
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import kotlin.random.Random

/** Fanontaniana (fampitomboana) tsy azon'ny zazakely vahana: ho an'ny olon-dehibe ihany. */
object ParentGate {
    fun ask(ctx: Context, onOk: () -> Unit) {
        val a = Random.nextInt(6, 10)
        val c = Random.nextInt(6, 10)
        val input = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "?"
        }
        AlertDialog.Builder(ctx)
            .setTitle("Ho an'ny olon-dehibe 🔒")
            .setMessage("$a × $c = ?")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                if (input.text.toString().trim() == "${a * c}") onOk()
                else Toast.makeText(ctx, "Diso 🙂", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Hiverina", null)
            .show()
    }
}
