package pl.janek.monitorft4

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView

/** Pierwsza konfiguracja i późniejsza zmiana leku lub dawki. */
class SetupActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)
        applySystemInsets(findViewById(R.id.root))

        val prefs = Prefs(this)
        val drug = findViewById<EditText>(R.id.drug)
        val dose = findViewById<EditText>(R.id.dose)
        val error = findViewById<TextView>(R.id.error)
        dose.acceptDose()

        if (prefs.configured) {
            drug.setText(prefs.drug)
            dose.setText(formatDose(prefs.doseMcg).removeSuffix(" µg"))
            findViewById<TextView>(R.id.title).setText(R.string.settings_title)
            findViewById<TextView>(R.id.hint).setText(R.string.settings_hint)
            findViewById<Button>(R.id.tutorial).apply {
                visibility = View.VISIBLE
                setOnClickListener {
                    startActivity(Intent(this@SetupActivity, TutorialActivity::class.java).putExtra(EXTRA_FROM_SETTINGS, true))
                }
            }
        }

        findViewById<Button>(R.id.save).setOnClickListener {
            val name = drug.text.toString().trim()
            val mcg = parseDose(dose.text.toString())
            when {
                name.isEmpty() -> showError(error, R.string.error_drug)
                mcg == null -> showError(error, R.string.error_dose)
                else -> {
                    prefs.save(name, mcg)
                    DoseWidget.refresh(this)
                    finish()
                }
            }
        }
    }

    private fun showError(view: TextView, text: Int) {
        view.setText(text)
        view.visibility = View.VISIBLE
    }
}
