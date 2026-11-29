package com.example.glasssms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        parts.groupBy { it.originatingAddress ?: "Unknown" }.forEach { (addr, list) ->
            Store.add(ctx, Msg(addr, list.joinToString("") { it.messageBody ?: "" },
                System.currentTimeMillis(), false))
        }
    }
}
