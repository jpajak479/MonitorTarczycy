package pl.janek.monitorft4

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.widget.EditText
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class Entry(val day: LocalDate, val time: LocalTime, val drug: String, val doseMcg: Double)

private val HHMM = DateTimeFormatter.ofPattern("HH:mm")

fun LocalTime.hhmm(): String = format(HHMM)

fun formatDose(mcg: Double): String {
    val text = if (mcg % 1.0 == 0.0) mcg.toLong().toString() else mcg.toString().replace('.', ',')
    return "$text µg"
}

/** Domyślny filtr pola liczbowego zależy od języka i po cichu gubi przecinek albo kropkę: z 62,5 robiło się 625. */
fun EditText.acceptDose() {
    keyListener = DigitsKeyListener.getInstance("0123456789.,")
    setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
}

fun parseDose(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it <= 1000 }

/** Jeden wpis na dzień. Nazwa leku i dawka są zapisane przy wpisie, bo mogą się zmieniać w czasie. */
class Store(context: Context) : SQLiteOpenHelper(context.applicationContext, "monitor.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE entries (day TEXT PRIMARY KEY, time TEXT NOT NULL, drug TEXT NOT NULL, dose REAL NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun entry(day: LocalDate): Entry? = query("day = ?", arrayOf(day.toString())).firstOrNull()

    fun entries(from: LocalDate, to: LocalDate): List<Entry> =
        query("day BETWEEN ? AND ?", arrayOf(from.toString(), to.toString()))

    fun firstDay(): LocalDate? =
        readableDatabase.rawQuery("SELECT MIN(day) FROM entries", null).use { c ->
            if (c.moveToFirst() && !c.isNull(0)) LocalDate.parse(c.getString(0)) else null
        }

    fun put(entry: Entry) {
        val values = ContentValues().apply {
            put("day", entry.day.toString())
            put("time", entry.time.hhmm())
            put("drug", entry.drug)
            put("dose", entry.doseMcg)
        }
        writableDatabase.insertWithOnConflict("entries", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun delete(day: LocalDate) {
        writableDatabase.delete("entries", "day = ?", arrayOf(day.toString()))
    }

    private fun query(where: String, args: Array<String>): List<Entry> =
        readableDatabase.query("entries", null, where, args, null, null, "day").use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Entry(
                            LocalDate.parse(c.getString(0)),
                            LocalTime.parse(c.getString(1)),
                            c.getString(2),
                            c.getDouble(3),
                        )
                    )
                }
            }
        }
}

/** Ustawienia: aktualny lek i dawka oraz dzień, od którego liczymy braki. */
class Prefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val configured: Boolean get() = prefs.contains("drug")
    var tutorialSeen: Boolean
        get() = prefs.getBoolean("tutorialSeen", false)
        set(value) = prefs.edit().putBoolean("tutorialSeen", value).apply()
    val drug: String get() = prefs.getString("drug", "").orEmpty()
    val doseMcg: Double get() = prefs.getFloat("dose", 0f).toDouble()
    val startDay: LocalDate
        get() = prefs.getString("start", null)?.let(LocalDate::parse) ?: LocalDate.now()

    var undoUntil: Long
        get() = prefs.getLong("undoUntil", 0)
        set(value) = prefs.edit().putLong("undoUntil", value).apply()

    fun save(drug: String, doseMcg: Double) {
        prefs.edit()
            .putString("drug", drug)
            .putFloat("dose", doseMcg.toFloat())
            .putString("start", startDay.toString())
            .apply()
    }
}
