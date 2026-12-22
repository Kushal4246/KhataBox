package com.khatabox.app.data

import android.content.Context
import com.khatabox.app.model.PaymentMode
import com.khatabox.app.model.QuickAdd
import com.khatabox.app.model.Wallet
import org.json.JSONArray
import org.json.JSONObject

class WalletStorage(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences("khatabox_prefs", Context.MODE_PRIVATE)

    var isSetupDone: Boolean
        get() = prefs.getBoolean(KEY_SETUP_DONE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SETUP_DONE, value).apply()
        }

    var darkMode: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()
        }

    var monthPrompt: Boolean
        get() = prefs.getBoolean(KEY_MONTH_PROMPT, true)
        set(value) {
            prefs.edit().putBoolean(KEY_MONTH_PROMPT, value).apply()
        }

    var fingerprint: Boolean
        get() = prefs.getBoolean(KEY_FINGERPRINT, false)
        set(value) {
            prefs.edit().putBoolean(KEY_FINGERPRINT, value).apply()
        }

    var lastMonthKey: String
        get() = prefs.getString(KEY_LAST_MONTH, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_LAST_MONTH, value).apply()
        }

    var pinHash: String?
        get() = prefs.getString(KEY_PIN, null)
        set(value) {
            val editor = prefs.edit()
            if (value == null) editor.remove(KEY_PIN) else editor.putString(KEY_PIN, value)
            editor.apply()
        }

    /** How many wrong PINs in a row so far. */
    var failedAttempts: Int
        get() = prefs.getInt(KEY_FAILED, 0)
        set(value) {
            prefs.edit().putInt(KEY_FAILED, value).apply()
        }

    /** Time (in milliseconds) until which PIN entry is blocked. 0 means not blocked. */
    var lockedUntil: Long
        get() = prefs.getLong(KEY_LOCKED_UNTIL, 0L)
        set(value) {
            prefs.edit().putLong(KEY_LOCKED_UNTIL, value).apply()
        }

    /** What happens after too many wrong PINs: 0 = lock for a few hours, 1 = erase all data. */
    var wrongPinAction: Int
        get() = prefs.getInt(KEY_WRONG_ACTION, 0)
        set(value) {
            prefs.edit().putInt(KEY_WRONG_ACTION, value).apply()
        }

    fun loadWallet(): Wallet = Wallet(
        upi = readDouble(KEY_UPI),
        cash = readDouble(KEY_CASH),
        savings = readDouble(KEY_SAVINGS),
        emergencyCashFloor = readDouble(KEY_FLOOR),
        monthlySavingsGoal = readDouble(KEY_GOAL)
    )

    fun saveWallet(wallet: Wallet) {
        prefs.edit()
            .putString(KEY_UPI, wallet.upi.toString())
            .putString(KEY_CASH, wallet.cash.toString())
            .putString(KEY_SAVINGS, wallet.savings.toString())
            .putString(KEY_FLOOR, wallet.emergencyCashFloor.toString())
            .putString(KEY_GOAL, wallet.monthlySavingsGoal.toString())
            .apply()
    }

    // ----- Categories -----

    fun loadCategories(): List<String> {
        val raw = prefs.getString(KEY_CATEGORIES, null) ?: return DEFAULT_CATEGORIES
        return try {
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).map { arr.getString(it) }
            if (list.isEmpty()) DEFAULT_CATEGORIES else list
        } catch (e: Exception) {
            DEFAULT_CATEGORIES
        }
    }

    fun saveCategories(list: List<String>) {
        prefs.edit().putString(KEY_CATEGORIES, JSONArray(list).toString()).apply()
    }

    // ----- Quick-add shortcuts -----

    fun loadQuickAddsJson(): String = prefs.getString(KEY_QUICK, null) ?: defaultQuickAddsJson()

    fun saveQuickAddsJson(json: String) {
        prefs.edit().putString(KEY_QUICK, json).apply()
    }

    fun loadQuickAdds(): List<QuickAdd> = decodeQuickAdds(loadQuickAddsJson())

    fun saveQuickAdds(list: List<QuickAdd>) {
        saveQuickAddsJson(encodeQuickAdds(list))
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun encodeQuickAdds(list: List<QuickAdd>): String {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("label", it.label)
                    .put("amount", it.amount)
                    .put("mode", it.mode.name)
                    .put("category", it.category)
                    .put("income", it.isIncome)
            )
        }
        return arr.toString()
    }

    private fun decodeQuickAdds(json: String): List<QuickAdd> {
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                QuickAdd(
                    label = o.getString("label"),
                    amount = o.getDouble("amount"),
                    mode = PaymentMode.valueOf(o.getString("mode")),
                    category = o.optString("category", "Other"),
                    isIncome = o.optBoolean("income", false)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun defaultQuickAddsJson(): String = encodeQuickAdds(
        listOf(
            QuickAdd("Chai", 20.0, PaymentMode.CASH, "Food"),
            QuickAdd("Auto", 30.0, PaymentMode.CASH, "Travel"),
            QuickAdd("Canteen", 60.0, PaymentMode.UPI, "Food")
        )
    )

    private fun readDouble(key: String): Double =
        prefs.getString(key, null)?.toDoubleOrNull() ?: 0.0

    private companion object {
        const val KEY_SETUP_DONE = "setup_done"
        const val KEY_DARK_MODE = "dark_mode"
        const val KEY_MONTH_PROMPT = "month_prompt"
        const val KEY_FINGERPRINT = "fingerprint"
        const val KEY_LAST_MONTH = "last_month"
        const val KEY_PIN = "pin_hash"
        const val KEY_FAILED = "failed_attempts"
        const val KEY_LOCKED_UNTIL = "locked_until"
        const val KEY_WRONG_ACTION = "wrong_pin_action"
        const val KEY_CATEGORIES = "categories"
        const val KEY_QUICK = "quick_adds"
        const val KEY_UPI = "wallet_upi"
        const val KEY_CASH = "wallet_cash"
        const val KEY_SAVINGS = "wallet_savings"
        const val KEY_FLOOR = "cash_floor"
        const val KEY_GOAL = "savings_goal"
        val DEFAULT_CATEGORIES = listOf("Food", "Travel", "Books", "Fun", "Shopping", "Other")
    }
}