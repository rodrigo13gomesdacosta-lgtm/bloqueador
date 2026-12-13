package com.ze.bloqueador.core

/** Utilidades de número de telefone (focadas no Brasil). Kotlin puro, sem Android. */
object PhoneNumbers {

    /** Só os dígitos, sem o código do país +55. */
    fun digits(n: String): String {
        var d = n.filter { it.isDigit() }
        if (d.startsWith("55") && d.length >= 12) d = d.substring(2)
        return d
    }

    /**
     * Chave de comparação: últimos 8 dígitos.
     * Assim "+55 11 98765-4321", "011 98765 4321" e "98765-4321" são o mesmo número.
     */
    fun key(n: String): String = digits(n).takeLast(8)

    fun same(a: String, b: String): Boolean {
        val ka = key(a)
        return ka.length >= 8 && ka == key(b)
    }

    fun startsWithPrefix(number: String, prefix: String): Boolean {
        val p = prefix.filter { it.isDigit() }
        if (p.isEmpty()) return false
        return digits(number).startsWith(p) || number.filter { it.isDigit() }.startsWith(p)
    }

    /** Formata para leitura: (11) 98765-4321, 0303 123 4567, etc. */
    fun pretty(n: String): String {
        var d = digits(n)
        if (d.length == 12 && d.startsWith("0")) d = d.substring(1)          // 0 + DDD + 9 dígitos
        if (d.length == 13 && d.startsWith("0")) d = d.substring(3)          // 0 + operadora + DDD + 8 dígitos
        return when {
            d.startsWith("0303") || d.startsWith("0800") || d.startsWith("0300") ->
                if (d.length == 11) "${d.substring(0, 4)} ${d.substring(4, 7)} ${d.substring(7)}" else d
            d.length == 11 -> "(${d.substring(0, 2)}) ${d.substring(2, 7)}-${d.substring(7)}"
            d.length == 10 -> "(${d.substring(0, 2)}) ${d.substring(2, 6)}-${d.substring(6)}"
            d.length == 9 -> "${d.substring(0, 5)}-${d.substring(5)}"
            d.length == 8 -> "${d.substring(0, 4)}-${d.substring(4)}"
            d.isEmpty() -> n
            else -> d
        }
    }
}
