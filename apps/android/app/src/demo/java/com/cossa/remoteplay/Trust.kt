@file:Suppress("DEPRECATION")

package com.cossa.remoteplay

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.security.KeyPairGeneratorSpec
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.util.Calendar
import javax.crypto.Cipher
import javax.security.auth.x500.X500Principal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One last host in the internal build. Private material stays in AndroidKeyStore. */
internal class TicketStore(private val context: Context) {
    private val alias = "RemotePlay.dev.ticket"
    private val prefs = context.getSharedPreferences("admission", Context.MODE_PRIVATE)
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    val saved get() = prefs.contains("ticket")
    val guarded get() = prefs.getBoolean("guard", false)
    fun guard(value: Boolean) { prefs.edit().putBoolean("guard", value).apply() }

    fun remember() {
        val data = ByteArray(68)
        try {
            check(WifiNative.step(-2, 0, data) == 1L)
            val vault = store()
            if (!vault.containsAlias(alias)) {
                val start = Calendar.getInstance()
                val end = Calendar.getInstance().apply { add(Calendar.YEAR, 30) }
                val spec = KeyPairGeneratorSpec.Builder(context).setAlias(alias)
                    .setSubject(X500Principal("CN=RemotePlay")).setSerialNumber(BigInteger.ONE)
                    .setStartDate(start.time).setEndDate(end.time).setKeySize(2048).build()
                KeyPairGenerator.getInstance("RSA", "AndroidKeyStore").apply {
                    initialize(spec)
                    generateKeyPair()
                }
            }
            val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
            cipher.init(Cipher.ENCRYPT_MODE, vault.getCertificate(alias).publicKey)
            val wrapped = Base64.encodeToString(cipher.doFinal(data), Base64.NO_WRAP)
            check(prefs.edit().putString("ticket", wrapped).commit())
        } finally { data.fill(0) }
    }

    fun restore() {
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.DECRYPT_MODE, store().getKey(alias, null))
        val data = cipher.doFinal(Base64.decode(prefs.getString("ticket", ""), Base64.NO_WRAP))
        try { check(WifiNative.step(-3, 0, data) == 1L) } finally { data.fill(0) }
    }

    fun forget() {
        store().deleteEntry(alias)
        check(prefs.edit().remove("ticket").commit())
    }
}

@Composable
internal fun TrustEffects(session: DemoSession, tickets: TicketStore) {
    val context = LocalContext.current
    val op = session.ui.operation
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val next = if (it.resultCode != Activity.RESULT_OK) null else when (session.ui.operation) {
            Action.MODE -> Action.SAVE
            Action.RESUME -> Action.START
            else -> null
        }
        session.update(session.ui.copy(operation = next))
    }
    LaunchedEffect(op) {
        fun fail() = session.update(session.ui.copy(page = Page.ERROR, operation = null))
        when (op) {
            Action.PAIR -> {
                val pin = session.ui.pin.toByteArray(Charsets.US_ASCII)
                session.update(session.ui.copy(pin = ""))
                val result = try {
                    withContext(Dispatchers.IO) {
                        val known = !tickets.guarded && tickets.saved && runCatching { tickets.restore() }.isSuccess
                        WifiNative.step(-10, if (known) 1 else 0, pin).toInt()
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                        WifiNative.step(-1, 0, ByteArray(0))
                    }
                    throw e
                } finally { pin.fill(0) }
                val page = when (result) {
                    2 -> Page.CONNECT
                    3 -> Page.BUSY
                    4 -> Page.EXPIRED
                    else -> Page.ERROR
                }
                session.update(session.ui.copy(operation = null, page = page, permissions = 0))
            }
            Action.MODE, Action.RESUME -> {
                val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                val intent = keyguard.createConfirmDeviceCredentialIntent("RemotePlay-RS", null)
                if (intent == null) fail() else launcher.launch(intent)
            }
            Action.SAVE -> {
                tickets.guard(!tickets.guarded)
                session.update(session.ui.copy(guarded = tickets.guarded, operation = null))
            }
            Action.START, Action.FORGET -> {
                val ok = withContext(Dispatchers.IO) {
                    runCatching { if (op == Action.START) tickets.restore() else tickets.forget() }.isSuccess
                }
                if (!ok) fail() else session.update(session.ui.copy(operation = null,
                    remembered = tickets.saved, usb = false, page = if (op == Action.START) Page.CONNECT else Page.HOME))
            }
            else -> Unit
        }
    }
}
