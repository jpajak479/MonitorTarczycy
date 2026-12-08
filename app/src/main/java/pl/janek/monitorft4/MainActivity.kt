package pl.janek.monitorft4

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val POLISH = Locale.forLanguageTag("pl")
private val MONTH = DateTimeFormatter.ofPattern("LLLL yyyy", POLISH)
private val ROW_DATE = DateTimeFormatter.ofPattern("EEE d MMM", POLISH)
private val WEEK_HEADER = listOf("P", "W", "Ś", "C", "P", "S", "N")

fun applySystemInsets(root: View) {
    root.setOnApplyWindowInsetsListener { view, insets ->
        // Starsze API celowo: nowsze getInsets() nie istnieje na Androidzie 10.
        @Suppress("DEPRECATION")
        view.setPadding(
            insets.systemWindowInsetLeft,
            insets.systemWindowInsetTop,
            insets.systemWindowInsetRight,
            insets.systemWindowInsetBottom,
        )
        insets
    }
}

class MainActivity : Activity() {

    private lateinit var store: Store
    private lateinit var prefs: Prefs
    private var month: YearMonth = YearMonth.now()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        applySystemInsets(findViewById(R.id.root))
        store = Store(this)
        prefs = Prefs(this)

        findViewById<ImageButton>(R.id.previous).setOnClickListener { month = month.minusMonths(1); draw() }
        findViewById<ImageButton>(R.id.next).setOnClickListener { month = month.plusMonths(1); draw() }
        findViewById<ImageButton>(R.id.settings).setOnClickListener {
            startActivity(Intent(this, SetupActivity::class.java))
        }
        findViewById<Button>(R.id.add).setOnClickListener { editDay(LocalDate.now()) }
        findViewById<Button>(R.id.report).setOnClickListener { askReportRange() }
    }

    override fun onResume() {
        super.onResume()
        if (!prefs.configured) {
            val next = if (prefs.tutorialSeen) SetupActivity::class.java else TutorialActivity::class.java
            startActivity(Intent(this, next))
            return
        }
        draw()
    }

    private fun trackedFrom(): LocalDate = listOfNotNull(store.firstDay(), prefs.startDay).min()

    private fun draw() {
        val today = LocalDate.now()
        val start = trackedFrom()
        val entries = store.entries(month.atDay(1), month.atEndOfMonth()).associateBy { it.day }

        findViewById<TextView>(R.id.month).text = month.format(MONTH).replaceFirstChar { it.titlecase(POLISH) }

        val tracked = (1..month.lengthOfMonth()).map(month::atDay).filter { !it.isBefore(start) && !it.isAfter(today) }
        findViewById<TextView>(R.id.summary).text = getString(
            R.string.summary,
            tracked.count { it in entries },
            tracked.size,
            prefs.drug,
            formatDose(prefs.doseMcg),
        )

        drawCalendar(entries.keys, start, today)
        drawList(tracked.reversed(), entries)
    }

    private fun drawCalendar(taken: Set<LocalDate>, start: LocalDate, today: LocalDate) {
        val grid = findViewById<LinearLayout>(R.id.calendar)
        grid.removeAllViews()
        grid.addView(row(WEEK_HEADER.map { label ->
            cell(TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(getColor(R.color.text_secondary))
                textSize = 12f
            })
        }))

        val leading = month.atDay(1).dayOfWeek.value - 1
        val cells = List<LocalDate?>(leading) { null } + (1..month.lengthOfMonth()).map(month::atDay)
        cells.chunked(7).forEach { week ->
            grid.addView(row((week + List(7 - week.size) { null }).map { day -> dayCell(day, taken, start, today) }))
        }
    }

    private fun row(cells: List<View>) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        cells.forEach { addView(it, LinearLayout.LayoutParams(0, dp(44), 1f)) }
    }

    private fun cell(child: View) = FrameLayout(this).apply {
        addView(child, FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER))
    }

    private fun dayCell(day: LocalDate?, taken: Set<LocalDate>, start: LocalDate, today: LocalDate): View {
        if (day == null) return FrameLayout(this)
        val label = TextView(this).apply {
            text = day.dayOfMonth.toString()
            gravity = Gravity.CENTER
            textSize = 14f
        }
        val isMissing = day !in taken && day.isBefore(today) && !day.isBefore(start)
        when {
            day in taken -> {
                label.setBackgroundResource(if (day == today) R.drawable.day_taken_today else R.drawable.day_taken)
                label.setTextColor(getColor(R.color.day_taken_text))
            }
            isMissing -> {
                label.setBackgroundResource(R.drawable.day_missing)
                label.setTextColor(getColor(R.color.day_missing_text))
            }
            day == today -> {
                label.setBackgroundResource(R.drawable.day_today)
                label.setTextColor(getColor(R.color.text_primary))
            }
            else -> label.setTextColor(getColor(R.color.text_secondary))
        }
        if (!day.isAfter(today)) label.setOnClickListener { editDay(day) }
        return cell(label)
    }

    private fun drawList(days: List<LocalDate>, entries: Map<LocalDate, Entry>) {
        val list = findViewById<LinearLayout>(R.id.list)
        list.removeAllViews()
        val inflater = layoutInflater
        days.forEach { day ->
            val entry = entries[day]
            val row = inflater.inflate(R.layout.row_entry, list, false)
            val date = row.findViewById<TextView>(R.id.date)
            val detail = row.findViewById<TextView>(R.id.detail)
            date.text = day.format(ROW_DATE).replaceFirstChar { it.titlecase(POLISH) }
            if (entry != null) {
                detail.text = "${entry.time.hhmm()}  ·  ${formatDose(entry.doseMcg)}"
            } else {
                detail.setText(R.string.no_entry)
                val color = getColor(R.color.day_missing_label)
                date.setTextColor(color)
                detail.setTextColor(color)
            }
            row.setOnClickListener { editDay(day) }
            list.addView(row)
        }
    }

    /** Dialog dopisania lub poprawy wpisu: godzina i dawka, opcjonalnie usunięcie. */
    private fun editDay(day: LocalDate) {
        val existing = store.entry(day)
        var time = existing?.time ?: LocalTime.now().withSecond(0).withNano(0)

        val pad = dp(20)
        val timeButton = Button(this).apply { text = time.hhmm() }
        val doseInput = EditText(this).apply {
            acceptDose()
            hint = getString(R.string.dose_hint)
            setText(formatDose(existing?.doseMcg ?: prefs.doseMcg).removeSuffix(" µg"))
        }
        timeButton.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                time = LocalTime.of(h, m)
                timeButton.text = time.hhmm()
            }, time.hour, time.minute, true).show()
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
            addView(timeButton, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(doseInput, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(day.format(ROW_DATE).replaceFirstChar { it.titlecase(POLISH) })
            .setView(content)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .apply {
                if (existing != null) {
                    setNeutralButton(R.string.delete) { _, _ ->
                        store.delete(day)
                        changed()
                    }
                }
            }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val dose = parseDose(doseInput.text.toString())
                if (dose == null) {
                    doseInput.error = getString(R.string.error_dose)
                } else {
                    store.put(Entry(day, time, existing?.drug ?: prefs.drug, dose))
                    changed()
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    private fun changed() {
        draw()
        DoseWidget.refresh(this)
    }

    private fun askReportRange() {
        val today = LocalDate.now()
        val first = trackedFrom()
        val options = arrayOf(
            month.format(MONTH),
            getString(R.string.report_three_months),
            getString(R.string.report_all),
        )
        AlertDialog.Builder(this)
            .setTitle(R.string.report_title)
            .setItems(options) { _, which ->
                val (from, to) = when (which) {
                    0 -> month.atDay(1) to minOf(month.atEndOfMonth(), today)
                    1 -> today.minusMonths(3).plusDays(1) to today
                    else -> first to today
                }
                saveReport(maxOf(from, first), to)
            }
            .show()
    }

    private fun saveReport(from: LocalDate, to: LocalDate) {
        if (from.isAfter(to)) {
            Toast.makeText(this, R.string.report_empty, Toast.LENGTH_LONG).show()
            return
        }
        val uri = runCatching { generateReport(this, from, to) }.getOrElse {
            Toast.makeText(this, R.string.report_failed, Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.report_saved)
            .setMessage(R.string.report_saved_where)
            .setPositiveButton(R.string.open) { _, _ -> openPdf(uri) }
            .setNeutralButton(R.string.share) { _, _ -> sharePdf(uri) }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun openPdf(uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, PDF_MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(this, R.string.no_pdf_app, Toast.LENGTH_LONG).show()
        }
    }

    private fun sharePdf(uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).setType(PDF_MIME)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(intent, getString(R.string.share)))
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
