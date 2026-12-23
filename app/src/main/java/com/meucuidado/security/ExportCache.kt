package com.meucuidado.security

import android.content.Context
import java.io.File

// Backups e relatórios exportados ficam sem criptografia no cache: só o tempo de o outro app lê-los.
object ExportCache {
    private const val KEEP_MS = 60 * 60_000L

    fun clean(context: Context, olderThanMs: Long = KEEP_MS) {
        val limit = System.currentTimeMillis() - olderThanMs
        listOf("relatorios", "backups").forEach { dir ->
            File(context.cacheDir, dir).listFiles()
                ?.filter { it.lastModified() <= limit }
                ?.forEach { it.deleteRecursively() }
        }
    }
}
