package com.lucaomemo.claudio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.math.tanh

/** Motor de inferencia do CLAUDIO: le o claudio.bin e gera texto (byte a byte). */
class ClaudioModel(bytes: ByteArray) {

    private class Layer(
        val ln1w: FloatArray, val ln1b: FloatArray,
        val qkvW: FloatArray, val qkvB: FloatArray,
        val projW: FloatArray, val projB: FloatArray,
        val ln2w: FloatArray, val ln2b: FloatArray,
        val fcW: FloatArray, val fcB: FloatArray,
        val fc2W: FloatArray, val fc2B: FloatArray
    )

    val vocab: Int
    val block: Int
    val nLayer: Int
    val nHead: Int
    val nEmbd: Int
    private val wte: FloatArray
    private val wpe: FloatArray
    private val layers: List<Layer>
    private val lnfW: FloatArray
    private val lnfB: FloatArray

    init {
        val magic = String(bytes, 0, 4, Charsets.US_ASCII)
        require(magic == "CLDO") { "claudio.bin invalido" }
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        bb.position(4)
        val version = bb.int
        require(version == 1) { "versao nao suportada: $version" }
        vocab = bb.int
        block = bb.int
        nLayer = bb.int
        nHead = bb.int
        nEmbd = bb.int
        val fb = bb.asFloatBuffer()
        fun take(n: Int): FloatArray {
            val a = FloatArray(n)
            fb.get(a)
            return a
        }
        val e = nEmbd
        wte = take(vocab * e)
        wpe = take(block * e)
        layers = List(nLayer) {
            Layer(
                take(e), take(e),
                take(3 * e * e), take(3 * e),
                take(e * e), take(e),
                take(e), take(e),
                take(4 * e * e), take(4 * e),
                take(e * 4 * e), take(e)
            )
        }
        lnfW = take(e)
        lnfB = take(e)
    }

    private val kCache = Array(nLayer) { FloatArray(block * nEmbd) }
    private val vCache = Array(nLayer) { FloatArray(block * nEmbd) }
    private val x = FloatArray(nEmbd)
    private val xn = FloatArray(nEmbd)
    private val qkv = FloatArray(3 * nEmbd)
    private val y = FloatArray(nEmbd)
    private val tmp = FloatArray(nEmbd)
    private val hid = FloatArray(4 * nEmbd)
    private val att = FloatArray(block)
    private val logits = FloatArray(vocab)
    private val rnd = java.util.Random()
    private val cachedTok = IntArray(block)
    private var cachedLen = 0

    private fun layerNorm(inp: FloatArray, w: FloatArray, b: FloatArray, out: FloatArray) {
        val n = inp.size
        var mean = 0f
        for (i in 0 until n) mean += inp[i]
        mean /= n
        var v = 0f
        for (i in 0 until n) {
            val d = inp[i] - mean
            v += d * d
        }
        v /= n
        val inv = 1f / sqrt(v + 1e-5f)
        for (i in 0 until n) out[i] = (inp[i] - mean) * inv * w[i] + b[i]
    }

    private fun matvec(w: FloatArray, b: FloatArray, inp: FloatArray, out: FloatArray, rows: Int, cols: Int) {
        for (r in 0 until rows) {
            var s = b[r]
            val o = r * cols
            for (c in 0 until cols) s += w[o + c] * inp[c]
            out[r] = s
        }
    }

    private fun gelu(v: Float): Float {
        val c = 0.7978845608f
        return 0.5f * v * (1f + tanh(c * (v + 0.044715f * v * v * v)))
    }

    private fun forward(tok: Int, pos: Int): FloatArray {
        val e = nEmbd
        val hd = e / nHead
        for (i in 0 until e) x[i] = wte[tok * e + i] + wpe[pos * e + i]
        val scale = 1f / sqrt(hd.toFloat())
        for (l in 0 until nLayer) {
            val ly = layers[l]
            val kc = kCache[l]
            val vc = vCache[l]
            layerNorm(x, ly.ln1w, ly.ln1b, xn)
            matvec(ly.qkvW, ly.qkvB, xn, qkv, 3 * e, e)
            System.arraycopy(qkv, e, kc, pos * e, e)
            System.arraycopy(qkv, 2 * e, vc, pos * e, e)
            for (h in 0 until nHead) {
                val qo = h * hd
                var maxS = -1e30f
                for (t in 0..pos) {
                    var s = 0f
                    val ko = t * e + qo
                    for (d in 0 until hd) s += qkv[qo + d] * kc[ko + d]
                    s *= scale
                    att[t] = s
                    if (s > maxS) maxS = s
                }
                var sum = 0f
                for (t in 0..pos) {
                    val ex = exp(att[t] - maxS)
                    att[t] = ex
                    sum += ex
                }
                for (d in 0 until hd) y[qo + d] = 0f
                for (t in 0..pos) {
                    val wgt = att[t] / sum
                    val vo = t * e + qo
                    for (d in 0 until hd) y[qo + d] += wgt * vc[vo + d]
                }
            }
            matvec(ly.projW, ly.projB, y, tmp, e, e)
            for (i in 0 until e) x[i] += tmp[i]
            layerNorm(x, ly.ln2w, ly.ln2b, xn)
            matvec(ly.fcW, ly.fcB, xn, hid, 4 * e, e)
            for (i in 0 until 4 * e) hid[i] = gelu(hid[i])
            matvec(ly.fc2W, ly.fc2B, hid, tmp, e, 4 * e)
            for (i in 0 until e) x[i] += tmp[i]
        }
        layerNorm(x, lnfW, lnfB, xn)
        for (v in 0 until vocab) {
            var s = 0f
            val o = v * e
            for (i in 0 until e) s += wte[o + i] * xn[i]
            logits[v] = s
        }
        return logits
    }

    private fun sample(lg: FloatArray, temp: Float, topK: Int): Int {
        val n = lg.size
        val sorted = lg.copyOf()
        sorted.sort()
        val thr = sorted[maxOf(0, n - topK)]
        var mx = -1e30f
        for (v in lg) if (v >= thr && v > mx) mx = v
        val p = FloatArray(n)
        var sum = 0f
        for (i in 0 until n) {
            if (lg[i] >= thr) {
                val ex = exp((lg[i] - mx) / temp)
                p[i] = ex
                sum += ex
            }
        }
        var r = rnd.nextFloat() * sum
        for (i in 0 until n) {
            if (p[i] > 0f) {
                r -= p[i]
                if (r <= 0f) return i
            }
        }
        var best = 0
        for (i in 1 until n) if (lg[i] > lg[best]) best = i
        return best
    }

    private fun indexOf(hay: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || hay.size < needle.size) return -1
        for (i in 0..hay.size - needle.size) {
            var ok = true
            for (j in needle.indices) {
                if (hay[i + j] != needle[j]) { ok = false; break }
            }
            if (ok) return i
        }
        return -1
    }

    /** Gera ate maxNew bytes depois do prompt; devolve so os bytes novos.
     *  Reaproveita o cache da parte do prompt que nao mudou desde a ultima chamada. */
    fun generate(prompt: ByteArray, maxNew: Int, temperature: Float, topK: Int, stop: ByteArray): ByteArray {
        val maxCtx = block - maxNew
        var p = if (prompt.size > maxCtx) prompt.copyOfRange(prompt.size - maxCtx, prompt.size) else prompt
        val start = indexOf(p, "Usuário:".toByteArray(Charsets.UTF_8))
        if (start > 0) p = p.copyOfRange(start, p.size)
        if (p.isEmpty()) return ByteArray(0)

        var lcp = 0
        val lim = minOf(cachedLen, p.size)
        while (lcp < lim && cachedTok[lcp] == (p[lcp].toInt() and 0xFF)) lcp++
        var pos = minOf(lcp, p.size - 1)
        cachedLen = pos
        var lg = logits
        for (i in pos until p.size) {
            val t = p[i].toInt() and 0xFF
            lg = forward(t, i)
            cachedTok[i] = t
        }
        pos = p.size
        cachedLen = pos

        val gen = ByteArray(maxNew)
        var n = 0
        while (n < maxNew) {
            val t = sample(lg, temperature, topK)
            gen[n++] = t.toByte()
            var done = n >= stop.size
            if (done) {
                for (j in stop.indices) {
                    if (gen[n - stop.size + j] != stop[j]) { done = false; break }
                }
            }
            if (done || pos >= block) break
            lg = forward(t, pos)
            cachedTok[pos] = t
            pos++
            cachedLen = pos
        }
        return gen.copyOf(n)
    }
}
