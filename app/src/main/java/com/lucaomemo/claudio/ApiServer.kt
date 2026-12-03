package com.lucaomemo.claudio

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.Executors

/** Servidor HTTP minimo: o CLAUDIO como API, protegida por chave. */
object ApiServer {
    const val PORT = 8080

    @Volatile var running = false
        private set
    private var server: ServerSocket? = null
    private val pool = Executors.newCachedThreadPool()

    fun start(keyProvider: () -> String) {
        if (running) return
        val ss = ServerSocket(PORT)
        server = ss
        running = true
        Thread {
            while (running) {
                try {
                    val s = ss.accept()
                    pool.execute { handle(s, keyProvider) }
                } catch (e: Exception) {
                    if (!running) break
                }
            }
        }.start()
    }

    fun stop() {
        running = false
        try { server?.close() } catch (e: Exception) { }
        server = null
    }

    fun localIps(): List<String> {
        return try {
            val res = ArrayList<String>()
            val ifs = NetworkInterface.getNetworkInterfaces()
            while (ifs != null && ifs.hasMoreElements()) {
                val addrs = ifs.nextElement().inetAddresses
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (!a.isLoopbackAddress && a is Inet4Address) {
                        a.hostAddress?.let { res.add(it) }
                    }
                }
            }
            res
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun readLine(i: InputStream): String? {
        val b = ByteArrayOutputStream()
        while (true) {
            val c = i.read()
            if (c < 0) return if (b.size() == 0) null else b.toString("UTF-8")
            if (c == '\n'.code) break
            if (c != '\r'.code) b.write(c)
            if (b.size() > 16384) break
        }
        return b.toString("UTF-8")
    }

    private fun send(out: OutputStream, code: Int, json: JSONObject?) {
        val status = when (code) {
            200 -> "OK"
            204 -> "No Content"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            404 -> "Not Found"
            413 -> "Payload Too Large"
            503 -> "Service Unavailable"
            else -> "Error"
        }
        val body = (json?.toString() ?: "").toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $code $status\r\n" +
            "Content-Type: application/json; charset=utf-8\r\n" +
            "Content-Length: ${body.size}\r\n" +
            "Access-Control-Allow-Origin: *\r\n" +
            "Access-Control-Allow-Headers: Authorization, Content-Type, X-API-Key\r\n" +
            "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n" +
            "Connection: close\r\n\r\n"
        out.write(head.toByteArray(Charsets.UTF_8))
        out.write(body)
        out.flush()
    }

    private fun err(msg: String): JSONObject = JSONObject().put("error", msg)

    private fun handle(s: Socket, keyProvider: () -> String) {
        try {
            s.soTimeout = 20000
            val input = s.getInputStream()
            val out = s.getOutputStream()
            val reqLine = readLine(input) ?: return
            val parts = reqLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0]
            val path = parts[1].substringBefore("?")

            val headers = HashMap<String, String>()
            while (true) {
                val l = readLine(input) ?: break
                if (l.isEmpty()) break
                val idx = l.indexOf(':')
                if (idx > 0) headers[l.substring(0, idx).trim().lowercase()] = l.substring(idx + 1).trim()
            }
            val len = (headers["content-length"] ?: "0").toIntOrNull() ?: 0
            if (len > 1_000_000) { send(out, 413, err("corpo grande demais")); return }
            val body = ByteArray(len)
            var off = 0
            while (off < len) {
                val n = input.read(body, off, len - off)
                if (n < 0) break
                off += n
            }

            if (method == "OPTIONS") { send(out, 204, null); return }

            if (method == "GET" && (path == "/" || path == "/health")) {
                send(out, 200, JSONObject().put("status", "ok").put("model", "claudio").put("ready", ClaudioEngine.ready))
                return
            }

            if (method == "POST" && (path == "/v1/chat" || path == "/v1/chat/completions")) {
                val token = headers["authorization"]?.removePrefix("Bearer ")?.trim()
                    ?: headers["x-api-key"]?.trim()
                    ?: ""
                if (!MessageDigest.isEqual(token.toByteArray(Charsets.UTF_8), keyProvider().toByteArray(Charsets.UTF_8))) {
                    send(out, 401, err("chave de API invalida"))
                    return
                }
                val msgs = ArrayList<Pair<String, String>>()
                try {
                    val j = JSONObject(String(body, Charsets.UTF_8))
                    val arr: JSONArray? = j.optJSONArray("messages")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val m = arr.getJSONObject(i)
                            val role = m.optString("role", "user")
                            if (role == "system") continue
                            msgs.add((if (role == "assistant") "assistant" else "user") to m.optString("content", ""))
                        }
                    } else {
                        val m = j.optString("message", "")
                        if (m.isNotBlank()) msgs.add("user" to m)
                    }
                } catch (e: Exception) {
                    send(out, 400, err("JSON invalido"))
                    return
                }
                if (msgs.isEmpty() || msgs.last().first != "user") {
                    send(out, 400, err("envie 'message' ou 'messages' terminando com role user"))
                    return
                }
                val reply = try {
                    ClaudioEngine.chat(msgs)
                } catch (e: Exception) {
                    send(out, 503, err(e.message ?: "erro"))
                    return
                }
                val resp = JSONObject()
                    .put("reply", reply)
                    .put("model", "claudio")
                    .put(
                        "choices",
                        JSONArray().put(
                            JSONObject()
                                .put("index", 0)
                                .put("message", JSONObject().put("role", "assistant").put("content", reply))
                                .put("finish_reason", "stop")
                        )
                    )
                send(out, 200, resp)
                return
            }

            send(out, 404, err("rota nao encontrada"))
        } catch (e: Exception) {
            // conexao fechada ou timeout: ignora
        } finally {
            try { s.close() } catch (e: Exception) { }
        }
    }
}
