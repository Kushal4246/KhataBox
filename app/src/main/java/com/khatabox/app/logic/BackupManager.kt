package com.khatabox.app.logic

import com.khatabox.app.data.TransactionDbHelper
import com.khatabox.app.data.WalletStorage
import com.khatabox.app.model.Loan
import com.khatabox.app.model.PaymentMode
import com.khatabox.app.model.RecurringExpense
import com.khatabox.app.model.Transaction
import com.khatabox.app.model.TxType
import com.khatabox.app.model.Wallet
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupManager {

    fun toJson(storage: WalletStorage, db: TransactionDbHelper): String {
        val root = JSONObject()
        root.put("app", "KhataBox")
        root.put("version", 2)

        val w = storage.loadWallet()
        root.put(
            "wallet",
            JSONObject()
                .put("upi", w.upi)
                .put("cash", w.cash)
                .put("savings", w.savings)
                .put("floor", w.emergencyCashFloor)
                .put("goal", w.monthlySavingsGoal)
        )
        root.put(
            "settings",
            JSONObject()
                .put("darkMode", storage.darkMode)
                .put("monthPrompt", storage.monthPrompt)
                .put("lastMonth", storage.lastMonthKey)
        )
        root.put("categories", JSONArray(storage.loadCategories()))
        root.put("quickAdds", JSONArray(storage.loadQuickAddsJson()))

        val txArr = JSONArray()
        db.all().forEach { txArr.put(txToJson(it)) }
        root.put("transactions", txArr)

        val recArr = JSONArray()
        db.allRecurring().forEach { recArr.put(recToJson(it)) }
        root.put("recurring", recArr)

        val loanArr = JSONArray()
        db.allLoans().forEach { loanArr.put(loanToJson(it)) }
        root.put("loans", loanArr)

        return root.toString(2)
    }

    fun fromJson(text: String, storage: WalletStorage, db: TransactionDbHelper): Boolean {
        try {
            val root = JSONObject(text)
            if (root.optString("app") != "KhataBox") return false

            val w = root.getJSONObject("wallet")
            val wallet = Wallet(
                upi = w.getDouble("upi"),
                cash = w.getDouble("cash"),
                savings = w.getDouble("savings"),
                emergencyCashFloor = w.getDouble("floor"),
                monthlySavingsGoal = w.getDouble("goal")
            )

            val txArr = root.getJSONArray("transactions")
            val txs = (0 until txArr.length()).map { txFromJson(txArr.getJSONObject(it)) }

            val recArr = root.optJSONArray("recurring") ?: JSONArray()
            val recs = (0 until recArr.length()).map { recFromJson(recArr.getJSONObject(it)) }

            val loanArr = root.optJSONArray("loans") ?: JSONArray()
            val loans = (0 until loanArr.length()).map { loanFromJson(loanArr.getJSONObject(it)) }

            val catArr = root.getJSONArray("categories")
            val cats = (0 until catArr.length()).map { catArr.getString(it) }

            val quick = root.getJSONArray("quickAdds").toString()

            // Everything parsed fine, now write.
            db.replaceAll(txs, recs, loans)
            storage.saveWallet(wallet)
            storage.saveCategories(if (cats.isEmpty()) listOf("Other") else cats)
            storage.saveQuickAddsJson(quick)
            val s = root.optJSONObject("settings")
            storage.darkMode = s?.optBoolean("darkMode", false) ?: false
            storage.monthPrompt = s?.optBoolean("monthPrompt", true) ?: true
            storage.lastMonthKey = s?.optString("lastMonth", "") ?: ""
            storage.isSetupDone = true
            return true
        } catch (e: Exception) {
            return false
        }
    }

    fun toCsv(txs: List<Transaction>): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder("Date,Type,Amount,Wallet,To,Category,Note\n")
        txs.forEach { t ->
            sb.append(fmt.format(Date(t.timestamp))).append(',')
                .append(t.type.name).append(',')
                .append(t.amount).append(',')
                .append(t.mode.label).append(',')
                .append(t.target?.label ?: "").append(',')
                .append(csv(t.category)).append(',')
                .append(csv(t.note)).append('\n')
        }
        return sb.toString()
    }

    private fun csv(s: String): String = "\"" + s.replace("\"", "\"\"") + "\""

    private fun modeOf(s: String?): PaymentMode? = PaymentMode.values().firstOrNull { it.name == s }

    private fun txToJson(t: Transaction): JSONObject = JSONObject()
        .put("id", t.id)
        .put("type", t.type.name)
        .put("amount", t.amount)
        .put("note", t.note)
        .put("mode", t.mode.name)
        .put("target", t.target?.name ?: "")
        .put("category", t.category)
        .put("timestamp", t.timestamp)

    private fun txFromJson(o: JSONObject): Transaction = Transaction(
        id = o.getLong("id"),
        type = TxType.valueOf(o.getString("type")),
        amount = o.getDouble("amount"),
        note = o.getString("note"),
        mode = PaymentMode.valueOf(o.getString("mode")),
        target = modeOf(o.optString("target", "")),
        category = o.optString("category", "Other"),
        timestamp = o.getLong("timestamp")
    )

    private fun recToJson(r: RecurringExpense): JSONObject = JSONObject()
        .put("id", r.id)
        .put("label", r.label)
        .put("amount", r.amount)
        .put("mode", r.mode.name)
        .put("category", r.category)
        .put("day", r.dayOfMonth)
        .put("lastApplied", r.lastAppliedMonth)

    private fun recFromJson(o: JSONObject): RecurringExpense = RecurringExpense(
        id = o.getLong("id"),
        label = o.getString("label"),
        amount = o.getDouble("amount"),
        mode = PaymentMode.valueOf(o.getString("mode")),
        category = o.getString("category"),
        dayOfMonth = o.getInt("day"),
        lastAppliedMonth = o.optString("lastApplied", "")
    )

    private fun loanToJson(l: Loan): JSONObject = JSONObject()
        .put("id", l.id)
        .put("person", l.person)
        .put("amount", l.amount)
        .put("lent", l.lent)
        .put("note", l.note)
        .put("createdAt", l.createdAt)
        .put("settled", l.settled)

    private fun loanFromJson(o: JSONObject): Loan = Loan(
        id = o.getLong("id"),
        person = o.getString("person"),
        amount = o.getDouble("amount"),
        lent = o.getBoolean("lent"),
        note = o.optString("note", ""),
        createdAt = o.getLong("createdAt"),
        settled = o.getBoolean("settled")
    )
}