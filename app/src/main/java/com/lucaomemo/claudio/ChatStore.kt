package com.lucaomemo.claudio

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Guarda as conversas no celular (arquivo chats.json). */
object ChatStore {
    class Chat(val id: String, var title: String, var updated: Long) {
        val msgs = ArrayList<Pair<String, String>>()
    }

    private fun file(ctx: Context) = File(ctx.filesDir, "chats.json")

    fun load(ctx: Context): MutableList<Chat> {
        val out = ArrayList<Chat>()
        try {
            val f = file(ctx)
            if (!f.exists()) return out
            val arr = JSONArray(f.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val c = Chat(o.getString("id"), o.optString("title", "Conversa"), o.optLong("updated", 0L))
                val ms = o.optJSONArray("msgs") ?: JSONArray()
                for (j in 0 until ms.length()) {
                    val m = ms.getJSONObject(j)
                    c.msgs.add(m.optString("role", "user") to m.optString("content", ""))
                }
                out.add(c)
            }
        } catch (e: Exception) {
            // arquivo estragado: comeca do zero
        }
        return out
    }

    fun save(ctx: Context, chats: List<Chat>) {
        try {
            val arr = JSONArray()
            for (c in chats) {
                val ms = JSONArray()
                for ((r, t) in c.msgs) ms.put(JSONObject().put("role", r).put("content", t))
                arr.put(JSONObject().put("id", c.id).put("title", c.title).put("updated", c.updated).put("msgs", ms))
            }
            val tmp = File(ctx.filesDir, "chats.json.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(file(ctx))
        } catch (e: Exception) {
            // sem espaco ou erro de disco: ignora
        }
    }
}
