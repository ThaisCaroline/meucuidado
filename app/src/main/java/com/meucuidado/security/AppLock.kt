package com.meucuidado.security

import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock

// Bloqueio opcional do app, com a senha ou digital do próprio aparelho.
object AppLock {
    private const val PREF = "app_lock"
    private const val GRACE_MS = 60_000L   // ir ao compartilhamento ou à câmera e voltar não pede de novo

    private var authenticated = false
    private var leftAt = 0L

    private fun prefs(context: Context) = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    fun isAvailable(context: Context): Boolean =
        context.getSystemService(KeyguardManager::class.java).isDeviceSecure

    // Sem senha no aparelho não há o que pedir: o bloqueio fica inativo, para ninguém ficar trancado fora
    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(PREF, false) && isAvailable(context)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(PREF, enabled).apply()
        if (enabled) onUnlocked()   // quem acabou de ligar já está dentro
    }

    fun needsUnlock(context: Context): Boolean {
        if (!isEnabled(context)) return false
        if (leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > GRACE_MS) authenticated = false
        return !authenticated
    }

    fun onLeft() { if (authenticated) leftAt = SystemClock.elapsedRealtime() }

    fun onUnlocked() { authenticated = true; leftAt = 0L }
}
