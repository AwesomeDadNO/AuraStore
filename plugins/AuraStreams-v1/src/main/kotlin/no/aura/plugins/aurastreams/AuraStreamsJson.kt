package no.aura.plugins.aurastreams

/**
 * Enkel, frittstående JSON-parser for AuraStreams.
 * Bruker standard Android [org.json.JSONObject] og [org.json.JSONArray] dersom tilgjengelig på plattformen,
 * eller en rekursiv parser som ikke krever eksterne biblioteker.
 */
object AuraStreamsJson {

    @Suppress("UNCHECKED_CAST")
    fun parse(jsonString: String?): Map<String, Any?>? {
        if (jsonString.isNullOrBlank()) return null
        val trimmed = jsonString.trim()

        // 1. Prøv Android innebygde org.json hvis tilgjengelig i runtime
        try {
            val jsonObject = org.json.JSONObject(trimmed)
            return jsonObjectToMap(jsonObject)
        } catch (_: Throwable) {
            // Fallback til manuell lettvektstokener dersom org.json ikke er i classpath
        }

        return try {
            FallbackJsonParser(trimmed).parseObject()
        } catch (_: Exception) {
            null
        }
    }

    private fun jsonObjectToMap(obj: org.json.JSONObject): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = obj.opt(key)
            map[key] = wrapJsonValue(value)
        }
        return map
    }

    private fun jsonArrayToList(arr: org.json.JSONArray): List<Any?> {
        val list = mutableListOf<Any?>()
        for (i in 0 until arr.length()) {
            list.add(wrapJsonValue(arr.opt(i)))
        }
        return list
    }

    private fun wrapJsonValue(value: Any?): Any? = when (value) {
        null, org.json.JSONObject.NULL -> null
        is org.json.JSONObject -> jsonObjectToMap(value)
        is org.json.JSONArray -> jsonArrayToList(value)
        else -> value
    }

    /**
     * Enkel tokenizer-fallback for rene JSON-objekter.
     */
    private class FallbackJsonParser(private val src: String) {
        private var idx = 0

        fun parseObject(): Map<String, Any?>? {
            skipWhitespace()
            if (peek() != '{') return null
            idx++ // skip '{'
            val map = mutableMapOf<String, Any?>()

            while (idx < src.length) {
                skipWhitespace()
                if (peek() == '}') {
                    idx++
                    return map
                }
                if (peek() == ',') {
                    idx++
                    skipWhitespace()
                }
                if (peek() == '}') {
                    idx++
                    return map
                }

                val key = parseString() ?: break
                skipWhitespace()
                if (peek() == ':') idx++
                skipWhitespace()
                val value = parseValue()
                map[key] = value
            }
            return map
        }

        private fun parseArray(): List<Any?> {
            idx++ // skip '['
            val list = mutableListOf<Any?>()
            while (idx < src.length) {
                skipWhitespace()
                if (peek() == ']') {
                    idx++
                    return list
                }
                if (peek() == ',') {
                    idx++
                    skipWhitespace()
                }
                if (peek() == ']') {
                    idx++
                    return list
                }
                list.add(parseValue())
            }
            return list
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            return when (val c = peek()) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                else -> if (c == '-' || c in '0'..'9') parseNumber() else null
            }
        }

        private fun parseString(): String? {
            if (peek() != '"') return null
            idx++ // skip '"'
            val sb = java.lang.StringBuilder()
            while (idx < src.length) {
                val c = src[idx++]
                if (c == '"') return sb.toString()
                if (c == '\\' && idx < src.length) {
                    when (val esc = src[idx++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (idx + 4 <= src.length) {
                                val hex = src.substring(idx, idx + 4)
                                idx += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", idx)) {
                idx += 4
                true
            } else {
                idx += 5
                false
            }
        }

        private fun parseNull(): Any? {
            if (src.startsWith("null", idx)) idx += 4
            return null
        }

        private fun parseNumber(): Number {
            val start = idx
            if (src[idx] == '-') idx++
            while (idx < src.length && (src[idx] in '0'..'9' || src[idx] == '.' || src[idx] == 'e' || src[idx] == 'E' || src[idx] == '+' || src[idx] == '-')) {
                idx++
            }
            val numStr = src.substring(start, idx)
            return if (numStr.contains('.') || numStr.contains('e') || numStr.contains('E')) {
                numStr.toDoubleOrNull() ?: 0.0
            } else {
                numStr.toLongOrNull() ?: 0L
            }
        }

        private fun skipWhitespace() {
            while (idx < src.length && src[idx].isWhitespace()) idx++
        }

        private fun peek(): Char = if (idx < src.length) src[idx] else '\u0000'
    }
}
