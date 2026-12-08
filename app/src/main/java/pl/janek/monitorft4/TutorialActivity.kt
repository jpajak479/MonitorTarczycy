package pl.janek.monitorft4

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.webkit.WebView
import android.widget.Button

const val EXTRA_FROM_SETTINGS = "fromSettings"

/** Animowany poradnik z assets, działa bez internetu. Przy pierwszym uruchomieniu prowadzi do konfiguracji. */
class TutorialActivity : Activity() {

    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tutorial)
        applySystemInsets(findViewById(R.id.root))
        Prefs(this).tutorialSeen = true

        web = findViewById(R.id.web)
        web.settings.javaScriptEnabled = true
        web.loadUrl("file:///android_asset/poradnik/index.html#aplikacja")

        val fromSettings = intent.getBooleanExtra(EXTRA_FROM_SETTINGS, false)
        findViewById<Button>(R.id.next).apply {
            setText(if (fromSettings) R.string.close else R.string.tutorial_next)
            setOnClickListener { finish() }
        }
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }
}
