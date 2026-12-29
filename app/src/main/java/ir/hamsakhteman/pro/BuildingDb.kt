package ir.hamsakhteman.pro
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class UnitRecord(val id: Long, val number: String, val resident: String, val phone: String, val area: Int, val monthlyCharge: Long)

class BuildingDb(context: Context) : SQLiteOpenHelper(context, "hamsakhteman.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE units (id INTEGER PRIMARY KEY AUTOINCREMENT, number TEXT NOT NULL, resident TEXT NOT NULL, phone TEXT NOT NULL DEFAULT '', area INTEGER NOT NULL DEFAULT 0, monthly_charge INTEGER NOT NULL DEFAULT 0)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    fun allUnits(): List<UnitRecord> {
        val result = mutableListOf<UnitRecord>()
        readableDatabase.rawQuery("SELECT id,number,resident,phone,area,monthly_charge FROM units ORDER BY number", null).use { c ->
            while (c.moveToNext()) result.add(UnitRecord(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getInt(4), c.getLong(5)))
        }
        return result
    }
    fun saveUnit(number: String, resident: String, phone: String, area: Int, charge: Long) {
        val v = ContentValues().apply { put("number",number); put("resident",resident); put("phone",phone); put("area",area); put("monthly_charge",charge) }
        writableDatabase.insert("units", null, v)
    }
    fun deleteUnit(id: Long) { writableDatabase.delete("units", "id=?", arrayOf(id.toString())) }
}
