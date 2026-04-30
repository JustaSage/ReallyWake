package com.justasage.reallywake.alarm

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.Tag
import com.justasage.reallywake.core.condition.NfcTagCondition
import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.CompositeCondition
import com.justasage.reallywake.core.rule.NotCondition

/**
 * Helpers for plugging NFC foreground dispatch into the ringing activity.
 * The activity owns the lifecycle hooks; this file just shapes the data.
 */
object NfcDispatch {

    fun adapter(activity: Activity): NfcAdapter? =
        runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull()

    fun pendingIntent(activity: Activity): PendingIntent {
        val i = Intent(activity, activity.javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            activity, 0, i,
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    fun intentFilters(): Array<IntentFilter> = arrayOf(
        IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED),
        IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED),
        IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED),
    )

    /** Walks the live tree under [root] and feeds [uidHex] to every NFC leaf. */
    fun dispatchToNfcLeaves(root: Condition, uidHex: String) {
        forEach(root) { c ->
            if (c is NfcTagCondition) c.reportTag(uidHex)
        }
    }

    private fun forEach(condition: Condition, block: (Condition) -> Unit) {
        block(condition)
        when (condition) {
            is CompositeCondition -> condition.children.forEach { forEach(it, block) }
            is NotCondition -> forEach(condition.child, block)
            else -> Unit
        }
    }

    fun extractTagUidHex(intent: Intent): String? {
        val tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
            ?: return null
        return tag.id?.joinToString("") { "%02x".format(it) }
    }
}
