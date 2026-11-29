package com.example.glasssms

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.PhoneLookup
import android.telephony.SmsManager
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject

/** status: 0 sending, 1 sent, 2 failed, 3 delivered */
data class Msg(val id: Long, val address: String, val body: String, val date: Long, val sent: Boolean, val status: Int = 1)

/** Same person regardless of +91 / spaces: compare the last 10 digits. */
fun key(a: String) = a.filter { it.isDigit() }.takeLast(10).ifEmpty { a }

object Store {
    var tick by mutableIntStateOf(0)
    private fun load(ctx: Context) = JSONArray(ctx.getSharedPreferences("sms", 0).getString("m", "[]"))

    fun all(ctx: Context): List<Msg> {
        val a = load(ctx)
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Msg(o.optLong("i", o.getLong("d")), o.getString("a"), o.getString("b"), o.getLong("d"), o.getBoolean("s"), o.optInt("t", 1))
        }
    }

    @Synchronized fun add(ctx: Context, m: Msg) {
        val a = load(ctx)
        a.put(JSONObject().put("i", m.id).put("a", m.address).put("b", m.body).put("d", m.date).put("s", m.sent).put("t", m.status))
        ctx.getSharedPreferences("sms", 0).edit().putString("m", a.toString()).apply()
        tick++
    }

    @Synchronized fun setStatus(ctx: Context, id: Long, st: Int) {
        val a = load(ctx)
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            if (o.optLong("i") == id) { val cur = o.optInt("t", 1); if (st == 2 || (cur != 2 && st > cur)) o.put("t", st) }
        }
        ctx.getSharedPreferences("sms", 0).edit().putString("m", a.toString()).apply()
        tick++
    }

    fun send(ctx: Context, to: String, body: String) {
        val num = to.filter { it.isDigit() || it == '+' }
        val id = System.currentTimeMillis()
        add(ctx, Msg(id, num, body, id, true, 0))
        try {
            val sm = ctx.getSystemService(SmsManager::class.java)
            val parts = sm.divideMessage(body)
            fun pi(kind: Int, i: Int) = PendingIntent.getBroadcast(
                ctx, (id % 100000).toInt() * 100 + kind * 10 + i % 10,
                Intent(ctx, SmsStatusReceiver::class.java).putExtra("id", id).putExtra("kind", kind),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            sm.sendMultipartTextMessage(num, null, parts,
                ArrayList(parts.indices.map { pi(0, it) }), ArrayList(parts.indices.map { pi(1, it) }))
        } catch (e: Exception) { setStatus(ctx, id, 2) }
    }
}

data class Contact(val name: String, val number: String)

object Contacts {
    private val cache = HashMap<String, String>()
    fun ok(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun name(ctx: Context, number: String): String? {
        if (!ok(ctx)) return null
        return cache.getOrPut(key(number)) {
            runCatching {
                ctx.contentResolver.query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
                    arrayOf(PhoneLookup.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
            }.getOrNull() ?: ""
        }.ifEmpty { null }
    }

    fun search(ctx: Context, q: String): List<Contact> {
        if (q.isEmpty() || !ok(ctx)) return emptyList()
        val like = "%$q%"
        return runCatching {
            ctx.contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
                "${Phone.DISPLAY_NAME} LIKE ? OR ${Phone.NUMBER} LIKE ?", arrayOf(like, like), "${Phone.DISPLAY_NAME} ASC")
                ?.use { c -> buildList { while (c.moveToNext() && size < 30) add(Contact(c.getString(0) ?: "", c.getString(1) ?: "")) } }
                ?.distinctBy { key(it.number) }?.take(5) ?: emptyList()
        }.getOrDefault(emptyList())
    }
}

object Prefs {
    var wall by mutableStateOf("Aurora")
    var rev by mutableIntStateOf(0)
    fun load(ctx: Context) { wall = ctx.getSharedPreferences("set", 0).getString("wall", "Aurora")!! }
    fun set(ctx: Context, w: String) { wall = w; ctx.getSharedPreferences("set", 0).edit().putString("wall", w).apply() }
}
