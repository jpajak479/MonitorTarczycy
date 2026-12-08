package pl.janek.monitorft4

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val PAGE_W = 595
private const val PAGE_H = 842
private const val MARGIN = 48f
private const val ROW_H = 20f
private const val MIME_PDF = "application/pdf"

private val POLISH = Locale.forLanguageTag("pl")
private val DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", POLISH)
private val WEEKDAY = DateTimeFormatter.ofPattern("EEEE", POLISH)

private val COLUMNS = floatArrayOf(MARGIN, 190f, 290f, 350f, 490f)

/** Tworzy raport PDF dla podanego zakresu i zapisuje go w folderze Pobrane. */
fun generateReport(context: Context, from: LocalDate, to: LocalDate): Uri {
    val store = Store(context)
    val entries = store.entries(from, to).associateBy { it.day }
    val days = generateSequence(to) { it.minusDays(1) }.takeWhile { !it.isBefore(from) }.toList()

    val doses = entries.values.groupingBy { it.drug to it.doseMcg }.eachCount()
    val summary = doses.entries.sortedByDescending { it.value }
        .map { (key, count) -> "${key.first} ${formatDose(key.second)}, liczba dni: $count" }

    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
    val bold = Paint(text).apply { typeface = Typeface.DEFAULT_BOLD }
    val title = Paint(bold).apply { textSize = 20f }
    val missing = Paint(text).apply { color = Color.rgb(0x8E, 0x1C, 0x1C) }
    val muted = Paint(text).apply { textSize = 9f; color = Color.rgb(0x55, 0x5A, 0x55) }
    val line = Paint().apply { color = Color.rgb(0xD5, 0xD8, 0xD2); strokeWidth = 0.5f }

    val document = PdfDocument()
    var pageNumber = 0

    fun newPage(): PdfDocument.Page {
        pageNumber++
        return document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
    }

    var page = newPage()
    var canvas = page.canvas
    var y = MARGIN + 16f

    fun footer() {
        canvas.drawText("Wygenerowano ${LocalDate.now().format(DATE)}, strona $pageNumber", MARGIN, PAGE_H - 28f, muted)
    }

    fun tableHeader() {
        listOf("Data", "Dzień", "Godzina", "Lek", "Dawka").forEachIndexed { i, label ->
            canvas.drawText(label, COLUMNS[i], y, bold)
        }
        y += 6f
        canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, line)
        y += ROW_H - 6f
    }

    canvas.drawText("Monitor tarczycy: raport przyjmowania leku", MARGIN, y, title)
    y += 24f
    canvas.drawText("Okres: ${from.format(DATE)} - ${to.format(DATE)}", MARGIN, y, text)
    y += 16f
    canvas.drawText("Dni z wpisem: ${entries.size}, wszystkich dni w okresie: ${days.size}", MARGIN, y, text)
    summary.forEach {
        y += 16f
        canvas.drawText(it, MARGIN, y, text)
    }
    y += 30f
    tableHeader()

    for (day in days) {
        if (y > PAGE_H - MARGIN - ROW_H) {
            footer()
            document.finishPage(page)
            page = newPage()
            canvas = page.canvas
            y = MARGIN + 16f
            tableHeader()
        }
        val entry = entries[day]
        val paint = if (entry == null) missing else text
        canvas.drawText(day.format(DATE), COLUMNS[0], y, paint)
        canvas.drawText(day.format(WEEKDAY), COLUMNS[1], y, paint)
        if (entry == null) {
            canvas.drawText("brak wpisu", COLUMNS[2], y, paint)
        } else {
            canvas.drawText(entry.time.hhmm(), COLUMNS[2], y, paint)
            canvas.drawText(entry.drug.take(24), COLUMNS[3], y, paint)
            canvas.drawText(formatDose(entry.doseMcg), COLUMNS[4], y, paint)
        }
        y += ROW_H
    }
    footer()
    document.finishPage(page)

    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, "Monitor_tarczycy_raport_${from}_${to}.pdf")
        put(MediaStore.Downloads.MIME_TYPE, MIME_PDF)
        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        put(MediaStore.Downloads.IS_PENDING, 1)
    }
    val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
    checkNotNull(resolver.openOutputStream(uri)).use(document::writeTo)
    document.close()
    values.clear()
    values.put(MediaStore.Downloads.IS_PENDING, 0)
    resolver.update(uri, values, null, null)
    return uri
}

const val PDF_MIME = MIME_PDF
