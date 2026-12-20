package com.khatabox.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.khatabox.app.model.Loan
import com.khatabox.app.model.PaymentMode
import com.khatabox.app.model.RecurringExpense
import com.khatabox.app.model.Transaction
import com.khatabox.app.model.TxType
import java.time.LocalDate
import java.time.ZoneId

class TransactionDbHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $TX (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "type TEXT NOT NULL, " +
                    "amount REAL NOT NULL, " +
                    "note TEXT NOT NULL, " +
                    "mode TEXT NOT NULL, " +
                    "target TEXT NOT NULL DEFAULT '', " +
                    "category TEXT NOT NULL DEFAULT 'Other', " +
                    "timestamp INTEGER NOT NULL)"
        )
        createRecurringTable(db)
        createLoanTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE $TX ADD COLUMN target TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE $TX ADD COLUMN category TEXT NOT NULL DEFAULT 'Other'")
            db.execSQL(
                "UPDATE $TX SET type = 'TRANSFER', " +
                        "target = CASE mode WHEN 'CASH' THEN 'UPI' ELSE 'CASH' END " +
                        "WHERE type = 'EXCHANGE'"
            )
            createRecurringTable(db)
            createLoanTable(db)
        }
    }

    private fun createRecurringTable(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $REC (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "label TEXT NOT NULL, " +
                    "amount REAL NOT NULL, " +
                    "mode TEXT NOT NULL, " +
                    "category TEXT NOT NULL, " +
                    "day INTEGER NOT NULL, " +
                    "last_applied TEXT NOT NULL DEFAULT '')"
        )
    }

    private fun createLoanTable(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $LOAN (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "person TEXT NOT NULL, " +
                    "amount REAL NOT NULL, " +
                    "lent INTEGER NOT NULL, " +
                    "note TEXT NOT NULL, " +
                    "created_at INTEGER NOT NULL, " +
                    "settled INTEGER NOT NULL DEFAULT 0)"
        )
    }

    // ---------- Transactions ----------

    private fun txValues(tx: Transaction) = ContentValues().apply {
        if (tx.id != 0L) put("id", tx.id)
        put("type", tx.type.name)
        put("amount", tx.amount)
        put("note", tx.note)
        put("mode", tx.mode.name)
        put("target", tx.target?.name ?: "")
        put("category", tx.category)
        put("timestamp", tx.timestamp)
    }

    fun insert(tx: Transaction): Long = writableDatabase.insert(TX, null, txValues(tx))

    fun update(tx: Transaction) {
        writableDatabase.update(TX, txValues(tx), "id = ?", arrayOf(tx.id.toString()))
    }

    fun delete(id: Long) {
        writableDatabase.delete(TX, "id = ?", arrayOf(id.toString()))
    }

    fun all(): List<Transaction> {
        val list = mutableListOf<Transaction>()
        readableDatabase.rawQuery(
            "SELECT id, type, amount, note, mode, target, category, timestamp FROM $TX " +
                    "ORDER BY timestamp DESC, id DESC",
            null
        ).use { c ->
            while (c.moveToNext()) list.add(c.toTransaction())
        }
        return list
    }

    private fun Cursor.toTransaction() = Transaction(
        id = getLong(0),
        type = parseType(getString(1)),
        amount = getDouble(2),
        note = getString(3),
        mode = parseMode(getString(4)) ?: PaymentMode.UPI,
        target = parseMode(getString(5)),
        category = getString(6),
        timestamp = getLong(7)
    )

    private fun parseMode(s: String?): PaymentMode? = PaymentMode.values().firstOrNull { it.name == s }

    private fun parseType(s: String?): TxType =
        TxType.values().firstOrNull { it.name == s } ?: TxType.TRANSFER

    /** Sum of EXPENSE transactions since midnight today. */
    fun totalSpentToday(): Double {
        val startOfDay = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(amount), 0) FROM $TX WHERE type = ? AND timestamp >= ?",
            arrayOf(TxType.EXPENSE.name, startOfDay.toString())
        ).use { c ->
            return if (c.moveToFirst()) c.getDouble(0) else 0.0
        }
    }

    // ---------- Recurring ----------

    private fun recValues(r: RecurringExpense) = ContentValues().apply {
        if (r.id != 0L) put("id", r.id)
        put("label", r.label)
        put("amount", r.amount)
        put("mode", r.mode.name)
        put("category", r.category)
        put("day", r.dayOfMonth)
        put("last_applied", r.lastAppliedMonth)
    }

    fun insertRecurring(r: RecurringExpense): Long = writableDatabase.insert(REC, null, recValues(r))

    fun deleteRecurring(id: Long) {
        writableDatabase.delete(REC, "id = ?", arrayOf(id.toString()))
    }

    fun markRecurringApplied(id: Long, monthKey: String) {
        val v = ContentValues().apply { put("last_applied", monthKey) }
        writableDatabase.update(REC, v, "id = ?", arrayOf(id.toString()))
    }

    fun allRecurring(): List<RecurringExpense> {
        val list = mutableListOf<RecurringExpense>()
        readableDatabase.rawQuery(
            "SELECT id, label, amount, mode, category, day, last_applied FROM $REC ORDER BY day ASC, id ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    RecurringExpense(
                        id = c.getLong(0),
                        label = c.getString(1),
                        amount = c.getDouble(2),
                        mode = parseMode(c.getString(3)) ?: PaymentMode.UPI,
                        category = c.getString(4),
                        dayOfMonth = c.getInt(5),
                        lastAppliedMonth = c.getString(6)
                    )
                )
            }
        }
        return list
    }

    // ---------- Loans ----------

    private fun loanValues(l: Loan) = ContentValues().apply {
        if (l.id != 0L) put("id", l.id)
        put("person", l.person)
        put("amount", l.amount)
        put("lent", if (l.lent) 1 else 0)
        put("note", l.note)
        put("created_at", l.createdAt)
        put("settled", if (l.settled) 1 else 0)
    }

    fun insertLoan(l: Loan): Long = writableDatabase.insert(LOAN, null, loanValues(l))

    fun setLoanSettled(id: Long, settled: Boolean) {
        val v = ContentValues().apply { put("settled", if (settled) 1 else 0) }
        writableDatabase.update(LOAN, v, "id = ?", arrayOf(id.toString()))
    }

    fun deleteLoan(id: Long) {
        writableDatabase.delete(LOAN, "id = ?", arrayOf(id.toString()))
    }

    fun allLoans(): List<Loan> {
        val list = mutableListOf<Loan>()
        readableDatabase.rawQuery(
            "SELECT id, person, amount, lent, note, created_at, settled FROM $LOAN " +
                    "ORDER BY settled ASC, created_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    Loan(
                        id = c.getLong(0),
                        person = c.getString(1),
                        amount = c.getDouble(2),
                        lent = c.getInt(3) == 1,
                        note = c.getString(4),
                        createdAt = c.getLong(5),
                        settled = c.getInt(6) == 1
                    )
                )
            }
        }
        return list
    }

    // ---------- Bulk ----------

    fun replaceAll(txs: List<Transaction>, rec: List<RecurringExpense>, loans: List<Loan>) {
        val d = writableDatabase
        d.beginTransaction()
        try {
            d.delete(TX, null, null)
            d.delete(REC, null, null)
            d.delete(LOAN, null, null)
            txs.forEach { d.insert(TX, null, txValues(it)) }
            rec.forEach { d.insert(REC, null, recValues(it)) }
            loans.forEach { d.insert(LOAN, null, loanValues(it)) }
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
    }

    fun clearAll() {
        val d = writableDatabase
        d.delete(TX, null, null)
        d.delete(REC, null, null)
        d.delete(LOAN, null, null)
    }

    private companion object {
        const val DB_NAME = "khatabox.db"
        const val DB_VERSION = 2
        const val TX = "transactions"
        const val REC = "recurring"
        const val LOAN = "loans"
    }
}