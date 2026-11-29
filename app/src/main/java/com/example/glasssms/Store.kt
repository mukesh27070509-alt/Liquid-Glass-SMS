package com.example.glasssms

import android.content.Context
import android.telephony.SmsManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

data class Msg(val address: String, val body: String, val date: Long, val sent: Boolean)

/** Local message history (SharedPreferences). Sending/receiving uses the cellular SMS radio only. */
object Store {
    var tick by mutableIntStateOf(0)

    fun all(ctx: Context): List<Msg> {
        val raw = ctx.getSharedPreferences("sms", 0).getString("m", "[]")!!
        val a = JSONArray(raw)
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Msg(o.getString("a"), o.getString("b"), o.getLong("d"), o.getBoolean("s"))
        }
    }

    @Synchronized fun add(ctx: Context, m: Msg) {
        val p = ctx.getSharedPreferences("sms", 0)
        val a = JSONArray(p.getString("m", "[]"))
        a.put(JSONObject().put("a", m.address).put("b", m.body).put("d", m.date).put("s", m.sent))
        p.edit().putString("m", a.toString()).apply()
        tick++
    }

    fun send(ctx: Context, to: String, body: String) {
        val sm = ctx.getSystemService(SmsManager::class.java)
        sm.sendMultipartTextMessage(to, null, sm.divideMessage(body), null, null)
        add(ctx, Msg(to, body, System.currentTimeMillis(), true))
    }
}
