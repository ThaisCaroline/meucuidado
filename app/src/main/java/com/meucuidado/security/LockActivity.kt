package com.meucuidado.security

import android.app.KeyguardManager
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.meucuidado.R
import com.meucuidado.ui.theme.MeuCuidadoTheme

class LockActivity : ComponentActivity() {

    private val credential = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) unlock()
    }

    override fun attachBaseContext(newBase: Context) {
        val tag = newBase.getSharedPreferences("app_prefs", Context.MODE_PRIVATE).getString("language_tag", "") ?: ""
        if (tag.isEmpty()) { super.attachBaseContext(newBase); return }
        val config = android.content.res.Configuration(newBase.resources.configuration)
        config.setLocale(java.util.Locale.forLanguageTag(tag))
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        // Voltar sai do app; nunca revela a tela de trás
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { moveTaskToBack(true) }
        })
        setContent {
            MeuCuidadoTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.titleLarge)
                        Button(onClick = { askCredential() }) { Text(stringResource(R.string.lock_unlock)) }
                    }
                }
            }
        }
        if (savedInstanceState == null) askCredential()
    }

    @Suppress("DEPRECATION") // funciona do Android 8 em diante e já oferece a digital do aparelho
    private fun askCredential() {
        val intent = getSystemService(KeyguardManager::class.java)
            .createConfirmDeviceCredentialIntent(getString(R.string.lock_title), getString(R.string.lock_prompt))
        if (intent == null) unlock() else credential.launch(intent)
    }

    private fun unlock() {
        AppLock.onUnlocked()
        finish()
    }
}
