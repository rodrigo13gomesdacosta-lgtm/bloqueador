package com.ze.bloqueador

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.Connection
import com.ze.bloqueador.core.Decision
import com.ze.bloqueador.core.Reason
import com.ze.bloqueador.core.RuleEngine
import com.ze.bloqueador.core.Verification

/**
 * O Android chama este serviço ANTES do telefone tocar.
 * Ele só traduz a chamada e passa para o [Screener].
 */
class CallBlockerService : CallScreeningService() {
    override fun onScreenCall(details: Call.Details) {
        val incoming = details.callDirection == Call.Details.DIRECTION_INCOMING
        val number = details.handle?.schemeSpecificPart
        val verification = if (Build.VERSION.SDK_INT >= 30)
            Screener.mapVerification(details.callerNumberVerificationStatus) else Verification.NOT_VERIFIED
        respondToCall(details, Screener(this).screen(incoming, number, verification))
    }
}

/** Decide e monta a resposta. Separado do serviço para poder ser testado. */
class Screener(
    private val ctx: Context,
    private val store: Store = Store(ctx),
    private val engine: RuleEngine = RuleEngine(),
    private val isContact: (String) -> Boolean = { Contacts.isContact(ctx, it) },
    private val now: () -> Long = System::currentTimeMillis,
) {
    companion object {
        fun mapVerification(status: Int) = when (status) {
            Connection.VERIFICATION_STATUS_PASSED -> Verification.PASSED
            Connection.VERIFICATION_STATUS_FAILED -> Verification.FAILED
            else -> Verification.NOT_VERIFIED
        }

        fun toResponse(d: Decision, silenceOnly: Boolean): CallScreeningService.CallResponse {
            val b = CallScreeningService.CallResponse.Builder()
            if (!d.allow) {
                if (silenceOnly) b.setSilenceCall(true)
                else b.setDisallowCall(true).setRejectCall(true).setSkipNotification(true)
            }
            return b.build()
        }
    }

    fun decide(incoming: Boolean, number: String?, verification: Verification): Decision? {
        if (!incoming) return null // ligações que VOCÊ faz nunca são mexidas
        val d = try {
            engine.decide(number, verification, store.settings(), isContact,
                number?.let { store.lastAttempt(it) })
        } catch (e: Exception) {
            return Decision(true, Reason.UNKNOWN, "erro: deixou passar")
        }
        val t = now()
        if (number != null && d.reason == Reason.UNKNOWN) store.recordAttempt(number, t)
        store.addLog(LogEntry(t, number ?: "", d.allow, d.reason, d.detail))
        return d
    }

    fun screen(incoming: Boolean, number: String?, verification: Verification): CallScreeningService.CallResponse {
        val d = decide(incoming, number, verification) ?: return CallScreeningService.CallResponse.Builder().build()
        return toResponse(d, store.silenceOnly)
    }
}

object Contacts {
    fun isContact(ctx: Context, number: String): Boolean {
        if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return false
        return try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            ctx.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
                ?.use { it.count > 0 } ?: false
        } catch (e: Exception) { false }
    }
}
