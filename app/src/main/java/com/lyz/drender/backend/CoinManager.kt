package com.lyz.drender.backend

import android.content.Context
import org.json.JSONObject

/**
 * Mengelola kuota mingguan 10.000 Koin per perangkat:
 * - PS1 Photo-Bashed System Render: 0 Koin
 * - Semi-Realistis (PS3 Style):     150 Koin
 * - AI Audit + Fix Bug:             2.000 Koin
 */
class CoinManager(context: Context) {
    private val prefs = context.getSharedPreferences("drender_coins", Context.MODE_PRIVATE)

    companion object {
        const val WEEKLY_ALLOWANCE = 10_000
        const val SYSTEM_RENDER_COST = 0
        const val PS3_RENDER_COST = 150
        const val AI_AUDIT_COST = 2_000
        private const val WEEK_MS = 7L * 24L * 60L * 60L * 1000L
        private const val KEY_BALANCE = "balance"
        private const val KEY_RESET_AT = "reset_at"
    }

    private fun ensureWeeklyReset() {
        val now = System.currentTimeMillis()
        val resetAt = prefs.getLong(KEY_RESET_AT, 0L)
        if (resetAt == 0L || now >= resetAt) {
            prefs.edit()
                .putInt(KEY_BALANCE, WEEKLY_ALLOWANCE)
                .putLong(KEY_RESET_AT, now + WEEK_MS)
                .apply()
        }
    }

    fun getBalance(): Int {
        ensureWeeklyReset()
        return prefs.getInt(KEY_BALANCE, WEEKLY_ALLOWANCE)
    }

    fun spend(amount: Int): Boolean {
        ensureWeeklyReset()
        if (amount <= 0) return true
        val current = prefs.getInt(KEY_BALANCE, WEEKLY_ALLOWANCE)
        if (current < amount) return false
        prefs.edit().putInt(KEY_BALANCE, current - amount).apply()
        return true
    }

    fun getStatusJson(): String {
        ensureWeeklyReset()
        val now = System.currentTimeMillis()
        val resetAt = prefs.getLong(KEY_RESET_AT, now + WEEK_MS)
        val hoursLeft = ((resetAt - now).coerceAtLeast(0L) / 3_600_000L)
        return JSONObject()
            .put("balance", prefs.getInt(KEY_BALANCE, WEEKLY_ALLOWANCE))
            .put("weeklyAllowance", WEEKLY_ALLOWANCE)
            .put("systemRenderCost", SYSTEM_RENDER_COST)
            .put("ps3RenderCost", PS3_RENDER_COST)
            .put("aiAuditCost", AI_AUDIT_COST)
            .put("resetInHours", hoursLeft)
            .toString()
    }
}
