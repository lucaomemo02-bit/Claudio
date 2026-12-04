package com.lucaomemo.claudio

import java.util.Locale

/** Calculadora do app: contas simples saem sempre certas, sem passar pelo modelo. */
object Calc {
    private val prefixes = Regex("^(quanto\\s+(é|e|dá|da)|qnt\\s+(é|e|dá|da)|calcula|calcule|me\\s+diz|me\\s+diga|resultado\\s+de)\\s+")
    private val expr = Regex("^(-?\\d+(?:[.,]\\d+)?)([+\\-*/])(-?\\d+(?:[.,]\\d+)?)$")

    private fun num(s: String): Double = s.replace(',', '.').toDouble()

    private fun fmt(v: Double): String {
        if (v == Math.floor(v) && Math.abs(v) < 1e15) return v.toLong().toString()
        return String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.').replace('.', ',')
    }

    /** Devolve a resposta pronta, ou null se a mensagem nao for uma conta simples. */
    fun tryCalc(text: String): String? {
        var s = text.lowercase().trim()
        s = s.replace("dividido por", "/").replace("multiplicado por", "*").replace("vezes", "*")
            .replace("÷", "/").replace("×", "*").replace("mais", "+").replace("menos", "-")
        s = s.replace(Regex("(\\d)\\s*x\\s*(\\d)"), "$1*$2")
        s = s.replace("?", "").replace("!", "").replace("=", "").trim()
        s = prefixes.replace(s, "").trim()
        s = s.replace(" ", "")
        val m = expr.matchEntire(s) ?: return null
        val a = num(m.groupValues[1])
        val op = m.groupValues[2]
        val b = num(m.groupValues[3])
        if (op == "/" && b == 0.0) return "Não dá para dividir por zero."
        val r = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            else -> a / b
        }
        val sym = if (op == "*") "x" else op
        return fmt(a) + " " + sym + " " + fmt(b) + " = " + fmt(r) + "."
    }
}
