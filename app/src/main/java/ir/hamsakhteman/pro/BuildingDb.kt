package ir.hamsakhteman.pro

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class UnitRecord(
    val id: Long,
    val number: String,
    val resident: String,
    val phone: String,
    val area: Int,
    val monthlyCharge: Long
)

data class ChargeRecord(
    val id: Long,
    val unitId: Long?,
    val unitNumber: String,
    val resident: String,
    val period: String,
    val amount: Long,
    val paid: Long
) {
    val remaining: Long get() = (amount - paid).coerceAtLeast(0L)
}

data class ExpenseRecord(
    val id: Long,
    val title: String,
    val category: String,
    val amount: Long,
    val spentAt: String,
    val note: String
)

data class FinancialSummary(
    val totalCharges: Long,
    val totalPayments: Long,
    val totalExpenses: Long
) {
    val outstanding: Long get() = (totalCharges - totalPayments).coerceAtLeast(0L)
    val cashBalance: Long get() = totalPayments - totalExpenses
}

class BuildingDb(context: Context) : SQLiteOpenHelper(context, "hamsakhteman.db", null, 2) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        createUnitsTable(db)
        createFinanceTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createFinanceTables(db)
    }

    private fun createUnitsTable(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE units (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "number TEXT NOT NULL, resident TEXT NOT NULL, " +
                "phone TEXT NOT NULL DEFAULT '', area INTEGER NOT NULL DEFAULT 0, " +
                "monthly_charge INTEGER NOT NULL DEFAULT 0)"
        )
    }

    private fun createFinanceTables(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS charges (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "unit_id INTEGER, unit_number TEXT NOT NULL, resident_name TEXT NOT NULL, " +
                "period_key TEXT NOT NULL, amount INTEGER NOT NULL CHECK(amount > 0), " +
                "due_date TEXT NOT NULL DEFAULT '', created_at INTEGER NOT NULL, " +
                "FOREIGN KEY(unit_id) REFERENCES units(id) ON DELETE SET NULL, " +
                "UNIQUE(unit_id, period_key))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS payments (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "charge_id INTEGER NOT NULL, amount INTEGER NOT NULL CHECK(amount > 0), " +
                "paid_at TEXT NOT NULL, method TEXT NOT NULL DEFAULT 'نقدی', note TEXT NOT NULL DEFAULT '', " +
                "FOREIGN KEY(charge_id) REFERENCES charges(id) ON DELETE CASCADE)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS expenses (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, " +
                "category TEXT NOT NULL DEFAULT 'سایر', amount INTEGER NOT NULL CHECK(amount > 0), " +
                "spent_at TEXT NOT NULL, note TEXT NOT NULL DEFAULT '')"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_charges_period ON charges(period_key)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_payments_charge ON payments(charge_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_expenses_date ON expenses(spent_at)")
    }

    fun allUnits(): List<UnitRecord> {
        val result = mutableListOf<UnitRecord>()
        readableDatabase.rawQuery(
            "SELECT id,number,resident,phone,area,monthly_charge FROM units ORDER BY number",
            null
        ).use { c ->
            while (c.moveToNext()) {
                result.add(
                    UnitRecord(
                        c.getLong(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getInt(4), c.getLong(5)
                    )
                )
            }
        }
        return result
    }

    fun saveUnit(number: String, resident: String, phone: String, area: Int, charge: Long) {
        val values = ContentValues().apply {
            put("number", number)
            put("resident", resident)
            put("phone", phone)
            put("area", area)
            put("monthly_charge", charge)
        }
        writableDatabase.insertOrThrow("units", null, values)
    }

    fun deleteUnit(id: Long) {
        writableDatabase.delete("units", "id=?", arrayOf(id.toString()))
    }

    fun createMonthlyCharge(unitId: Long, periodKey: String, amount: Long, dueDate: String = ""): Long {
        require(periodKey.isNotBlank()) { "دوره شارژ الزامی است." }
        require(amount > 0L) { "مبلغ شارژ باید بیشتر از صفر باشد." }
        val db = writableDatabase
        val unit = db.rawQuery(
            "SELECT number,resident FROM units WHERE id=?",
            arrayOf(unitId.toString())
        ).use { c ->
            if (!c.moveToFirst()) throw IllegalArgumentException("واحد پیدا نشد.")
            c.getString(0) to c.getString(1)
        }
        val values = ContentValues().apply {
            put("unit_id", unitId)
            put("unit_number", unit.first)
            put("resident_name", unit.second)
            put("period_key", periodKey.trim())
            put("amount", amount)
            put("due_date", dueDate)
            put("created_at", System.currentTimeMillis())
        }
        return db.insertOrThrow("charges", null, values)
    }

    fun allCharges(periodKey: String? = null): List<ChargeRecord> {
        val result = mutableListOf<ChargeRecord>()
        val sql = "SELECT c.id,c.unit_id,c.unit_number,c.resident_name,c.period_key,c.amount," +
            "COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.charge_id=c.id),0) " +
            "FROM charges c" +
            if (periodKey.isNullOrBlank()) " ORDER BY c.period_key DESC,c.unit_number" else
                " WHERE c.period_key=? ORDER BY c.unit_number"
        readableDatabase.rawQuery(
            sql,
            if (periodKey.isNullOrBlank()) null else arrayOf(periodKey)
        ).use { c ->
            while (c.moveToNext()) {
                result.add(
                    ChargeRecord(
                        c.getLong(0),
                        if (c.isNull(1)) null else c.getLong(1),
                        c.getString(2), c.getString(3), c.getString(4),
                        c.getLong(5), c.getLong(6)
                    )
                )
            }
        }
        return result
    }

    fun recordPayment(
        chargeId: Long,
        amount: Long,
        paidAt: String,
        method: String = "نقدی",
        note: String = ""
    ): Long {
        require(amount > 0L) { "مبلغ پرداخت باید بیشتر از صفر باشد." }
        require(paidAt.isNotBlank()) { "تاریخ پرداخت الزامی است." }
        val db = writableDatabase
        db.beginTransaction()
        try {
            val totals = db.rawQuery(
                "SELECT c.amount,COALESCE(SUM(p.amount),0) FROM charges c " +
                    "LEFT JOIN payments p ON p.charge_id=c.id WHERE c.id=? GROUP BY c.id,c.amount",
                arrayOf(chargeId.toString())
            ).use { c ->
                if (!c.moveToFirst()) throw IllegalArgumentException("بدهی موردنظر پیدا نشد.")
                c.getLong(0) to c.getLong(1)
            }
            val remaining = totals.first - totals.second
            require(remaining > 0L) { "این شارژ قبلاً تسویه شده است." }
            require(amount <= remaining) { "مبلغ پرداخت از مانده بدهی بیشتر است." }
            val values = ContentValues().apply {
                put("charge_id", chargeId)
                put("amount", amount)
                put("paid_at", paidAt)
                put("method", method)
                put("note", note)
            }
            val id = db.insertOrThrow("payments", null, values)
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    fun addExpense(
        title: String,
        category: String,
        amount: Long,
        spentAt: String,
        note: String = ""
    ): Long {
        require(title.isNotBlank()) { "عنوان هزینه الزامی است." }
        require(amount > 0L) { "مبلغ هزینه باید بیشتر از صفر باشد." }
        require(spentAt.isNotBlank()) { "تاریخ هزینه الزامی است." }
        val values = ContentValues().apply {
            put("title", title.trim())
            put("category", category.ifBlank { "سایر" })
            put("amount", amount)
            put("spent_at", spentAt)
            put("note", note)
        }
        return writableDatabase.insertOrThrow("expenses", null, values)
    }

    fun allExpenses(): List<ExpenseRecord> {
        val result = mutableListOf<ExpenseRecord>()
        readableDatabase.rawQuery(
            "SELECT id,title,category,amount,spent_at,note FROM expenses ORDER BY spent_at DESC,id DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                result.add(
                    ExpenseRecord(
                        c.getLong(0), c.getString(1), c.getString(2),
                        c.getLong(3), c.getString(4), c.getString(5)
                    )
                )
            }
        }
        return result
    }

    fun financialSummary(): FinancialSummary {
        val db = readableDatabase
        val charges = db.rawQuery("SELECT COALESCE(SUM(amount),0) FROM charges", null)
            .use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
        val payments = db.rawQuery("SELECT COALESCE(SUM(amount),0) FROM payments", null)
            .use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
        val expenses = db.rawQuery("SELECT COALESCE(SUM(amount),0) FROM expenses", null)
            .use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
        return FinancialSummary(charges, payments, expenses)
    }
}
