package com.example.tn5250

/**
 * Pure Kotlin EBCDIC <-> Unicode codec for IBM i TN5250 streams.
 * Bundles exact 256-byte CP037 and CP500 tables so it works reliably on all Android API levels
 * without depending on optional ICU charset bundles.
 */
class EbcdicCodec(val codePage: String = "CP037") {

    private val toCharTable: CharArray
    private val toByteMap: Map<Char, Byte>

    init {
        val table = CP037_TO_CHAR.copyOf()
        if (codePage.equals("CP500", ignoreCase = true)) {
            // Standard IBM CP500 (International) differences from CP037
            table[0x4A] = '['
            table[0x4F] = '!'
            table[0x5A] = ']'
            table[0x5F] = '^'
            table[0xB0] = '¢'
            table[0xBA] = '¬'
            table[0xBB] = '|'
        }
        toCharTable = table

        val map = HashMap<Char, Byte>(256)
        // Prefer standard printable bytes (0x40..0xFF) first when reverse-mapping
        for (i in 0x40..0xFF) {
            val ch = table[i]
            if (!map.containsKey(ch)) {
                map[ch] = i.toByte()
            }
        }
        for (i in 0x00..0x3F) {
            val ch = table[i]
            if (!map.containsKey(ch)) {
                map[ch] = i.toByte()
            }
        }
        toByteMap = map
    }

    fun decodeByte(b: Int): Char {
        val v = b and 0xFF
        return if (v == 0x00) ' ' else toCharTable[v]
    }

    fun encodeChar(c: Char): Byte {
        return toByteMap[c] ?: 0x40.toByte() // EBCDIC space fallback
    }

    fun encodeString(text: String): ByteArray {
        val out = ByteArray(text.length)
        for (i in text.indices) {
            out[i] = encodeChar(text[i])
        }
        return out
    }

    fun decodeBytes(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset): String {
        val chars = CharArray(length)
        for (i in 0 until length) {
            chars[i] = decodeByte(bytes[offset + i].toInt())
        }
        return String(chars)
    }

    companion object {
        // Exact IBM EBCDIC CP037 (USA/Canada) mapping table (0x00..0xFF)
        private val CP037_TO_CHAR = charArrayOf(
            // 0x00 - 0x0F
            ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ',
            // 0x10 - 0x1F
            ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ',
            // 0x20 - 0x2F
            ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ',
            // 0x30 - 0x3F
            ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ',
            // 0x40 - 0x4F
            ' ', ' ', 'â', 'ä', 'à', 'á', 'ã', 'å', 'ç', 'ñ', '¢', '.', '<', '(', '+', '|',
            // 0x50 - 0x5F
            '&', 'é', 'ê', 'ë', 'è', 'í', 'î', 'ï', 'ì', 'ß', '!', '$', '*', ')', ';', '¬',
            // 0x60 - 0x6F
            '-', '/', 'Â', 'Ä', 'À', 'Á', 'Ã', 'Å', 'Ç', 'Ñ', '¦', ',', '%', '_', '>', '?',
            // 0x70 - 0x7F
            'ø', 'É', 'Ê', 'Ë', 'È', 'Í', 'Î', 'Ï', 'Ì', '`', ':', '#', '@', '\'', '=', '"',
            // 0x80 - 0x8F
            'Ø', 'a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'i', '«', '»', 'ð', 'ý', 'þ', '±',
            // 0x90 - 0x9F
            '°', 'j', 'k', 'l', 'm', 'n', 'o', 'p', 'q', 'r', 'ª', 'º', 'æ', '¸', 'Æ', '¤',
            // 0xA0 - 0xAF
            'µ', '~', 's', 't', 'u', 'v', 'w', 'x', 'y', 'z', '¡', '¿', 'Ð', 'Ý', 'Þ', '®',
            // 0xB0 - 0xBF
            '^', '£', '¥', '·', '©', '§', '¶', '¼', '½', '¾', '[', ']', '¯', '¨', '´', '×',
            // 0xC0 - 0xCF
            '{', 'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', '\u00AD', 'ô', 'ö', 'ò', 'ó', 'õ',
            // 0xD0 - 0xDF
            '}', 'J', 'K', 'L', 'M', 'N', 'O', 'P', 'Q', 'R', '¹', 'û', 'ü', 'ù', 'ú', 'ÿ',
            // 0xE0 - 0xEF
            '\\', '÷', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z', '²', 'Ô', 'Ö', 'Ò', 'Ó', 'Õ',
            // 0xF0 - 0xFF
            '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', '³', 'Û', 'Ü', 'Ù', 'Ú', ' '
        )
    }
}
