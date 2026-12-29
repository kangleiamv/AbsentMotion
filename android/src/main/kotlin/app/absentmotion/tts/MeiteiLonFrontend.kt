package app.absentmotion.tts

import java.text.Normalizer
import java.util.regex.Pattern


internal data class NormChunk(val kind: String, val text: String)

internal class NormalizedText(val chunks: List<NormChunk>, val unknown: Map<Char, Int> = emptyMap())

internal class SentencePart(val text: NormalizedText, val pause: Double)

internal class MeiteiSyllable(
    val onset: List<String>,
    val nucleus: String,
    val glide: String?,
    val coda: List<String>,
    val surface: String,
    val toneMark: Boolean,
)

internal class Tokenized(
    val sym: IntArray,
    val role: IntArray,
    val sylpos: IntArray,
    val toneMark: IntArray,
    val sylIdx: IntArray,
    val wordIdx: IntArray,
    val nSyllables: Int,
    val words: List<String>,
    val syllables: List<MeiteiSyllable>,
) {
    val length: Int get() = sym.size
}

internal object MeiteiLonFrontend {
    private val MAPUM = mapOf(
        'ꯀ' to "K", 'ꯁ' to "S", 'ꯂ' to "L", 'ꯃ' to "M", 'ꯄ' to "P", 'ꯅ' to "N", 'ꯆ' to "CH", 'ꯇ' to "T",
        'ꯈ' to "KH", 'ꯉ' to "NG", 'ꯊ' to "TH", 'ꯋ' to "W", 'ꯌ' to "Y", 'ꯍ' to "H", 'ꯐ' to "PH", 'ꯒ' to "G",
        'ꯓ' to "JH", 'ꯔ' to "R", 'ꯕ' to "B", 'ꯖ' to "J", 'ꯗ' to "D", 'ꯘ' to "GH", 'ꯙ' to "DH", 'ꯚ' to "BH",
    )
    private const val ATIYA = 'ꯑ'
    private const val LETTER_I = 'ꯏ'
    private const val LETTER_UN = 'ꯎ'
    private val LONSUM = mapOf('ꯛ' to "K", 'ꯜ' to "L", 'ꯝ' to "M", 'ꯞ' to "P", 'ꯟ' to "N", 'ꯠ' to "T", 'ꯡ' to "NG")
    private const val I_LONSUM = 'ꯢ'
    private val LONSUM_TO_MAPUM = mapOf('ꯛ' to 'ꯀ', 'ꯜ' to 'ꯂ', 'ꯝ' to 'ꯃ', 'ꯞ' to 'ꯄ', 'ꯟ' to 'ꯅ', 'ꯠ' to 'ꯇ', 'ꯡ' to 'ꯉ', 'ꯢ' to 'ꯏ')
    private val VOWEL_SIGNS = mapOf('ꯣ' to "O", 'ꯤ' to "I", 'ꯥ' to "AA", 'ꯦ' to "E", 'ꯧ' to "OU", 'ꯨ' to "U", 'ꯩ' to "EI")
    private const val NUNG = 'ꯪ'
    private const val LUM_IYEK = '꯬'
    private const val APUN_IYEK = '꯭'
    private const val INHERENT = "A"
    private val DIPHTHONG_NUCLEI = setOf("EI", "OU")
    private const val CHEIKHEI = '꯫'
    private const val CHEIKHAN = '꫰'
    private const val AHANG_KHUDAM = '꫱'
    private val EXTENSIONS_TO_CORE = mapOf(
        'ꫠ' to "ꯑꯦ", 'ꫡ' to "ꯑꯣ", 'ꫢ' to "ꯆ", 'ꫣ' to "ꯅ", 'ꫤ' to "ꯇ", 'ꫥ' to "ꯊ", 'ꫦ' to "ꯗ", 'ꫧ' to "ꯙ",
        'ꫨ' to "ꯅ", 'ꫩ' to "ꯁ", 'ꫪ' to "ꯁ", 'ꫫ' to "ꯤ", 'ꫬ' to "ꯨ", 'ꫭ' to "ꯥꯏ", 'ꫮ' to "ꯧ", 'ꫯ' to "ꯥꯎ",
        'ꫵ' to "ꯍ", '꫶' to APUN_IYEK.toString(), 'ꫲ' to "", 'ꫳ' to "", 'ꫴ' to "",
    )
    private val INVISIBLES = setOf('\u200b', '\u200c', '\u200d', '\u2060', '\ufeff', '\u00ad')
    private val STOPS = setOf("K", "KH", "G", "GH", "T", "TH", "D", "DH", "P", "PH", "B", "BH", "CH", "J", "JH")
    private val OBSTRUENTS = STOPS + setOf("S", "H")
    private val WORD_MARKS = setOf(ATIYA, LETTER_I, LETTER_UN, I_LONSUM, NUNG, LUM_IYEK, APUN_IYEK)

    private val SPACE_CODES = intArrayOf(
        0x9, 0xa, 0xb, 0xc, 0xd, 0x1c, 0x1d, 0x1e, 0x1f, 0x20, 0x85, 0xa0, 0x1680, 0x2000, 0x2001,
        0x2002, 0x2003, 0x2004, 0x2005, 0x2006, 0x2007, 0x2008, 0x2009, 0x200a, 0x2028, 0x2029, 0x202f, 0x205f, 0x3000,
    )
    private val SPACES = SPACE_CODES.map { it.toChar() }.toSet()
    private val DIGIT_ZEROS = intArrayOf(
        0x30, 0x660, 0x6f0, 0x7c0, 0x966, 0x9e6, 0xa66, 0xae6, 0xb66, 0xbe6, 0xc66, 0xce6, 0xd66,
        0xde6, 0xe50, 0xed0, 0xf20, 0x1040, 0x1090, 0x17e0, 0x1810, 0x1946, 0x19d0, 0x1a80, 0x1a90, 0x1b50, 0x1bb0,
        0x1c40, 0x1c50, 0xa620, 0xa8d0, 0xa900, 0xa9d0, 0xa9f0, 0xaa50, 0xabf0, 0xff10, 0x104a0, 0x10d30, 0x11066,
        0x110f0, 0x11136, 0x111d0, 0x112f0, 0x11450, 0x114d0, 0x11650, 0x116c0, 0x11730, 0x118e0, 0x11950, 0x11c50,
        0x11d50, 0x11da0, 0x11f50, 0x16a60, 0x16ac0, 0x16b50, 0x1d7ce, 0x1d7d8, 0x1d7e2, 0x1d7ec, 0x1d7f6, 0x1e140,
        0x1e2f0, 0x1e4f0, 0x1e950, 0x1fbf0,
    )

    private fun digitValue(ch: Char): Int {
        val c = ch.code
        for (z in DIGIT_ZEROS) if (c in z..z + 9) return c - z
        return -1
    }

    private fun isDigit(ch: Char) = digitValue(ch) >= 0

    fun isWordChar(ch: Char): Boolean =
        ch in MAPUM || ch in LONSUM || ch in VOWEL_SIGNS || ch in WORD_MARKS

    private const val ZERO = "ꯖꯤꯔꯣ"
    private val UNITS = mapOf(1 to "ꯑꯃꯥ", 2 to "ꯑꯅꯤ", 3 to "ꯑꯍꯨꯝ", 4 to "ꯃꯔꯤ", 5 to "ꯃꯉꯥ", 6 to "ꯇꯔꯨꯛ", 7 to "ꯇꯔꯦꯠ", 8 to "ꯅꯤꯄꯥꯟ", 9 to "ꯃꯥꯄꯟ")
    private val UNITS_AFTER_TENS = mapOf(1 to "ꯃꯊꯣꯏ", 2 to "ꯅꯤꯊꯣꯏ", 3 to "ꯍꯨꯝꯗꯣꯏ", 4 to "ꯃꯔꯤ", 5 to "ꯃꯉꯥ", 6 to "ꯇꯔꯨꯛ", 7 to "ꯇꯔꯦꯠ", 8 to "ꯅꯤꯄꯥꯟ", 9 to "ꯃꯥꯄꯟ")
    private val UNITS_IN_COMPOUND = mapOf(1 to "ꯃꯥ", 2 to "ꯅꯤ", 3 to "ꯍꯨꯝ", 4 to "ꯃꯔꯤ", 5 to "ꯃꯉꯥ", 6 to "ꯇꯔꯨꯛ", 7 to "ꯇꯔꯦꯠ", 8 to "ꯅꯤꯄꯥꯟ", 9 to "ꯃꯥꯄꯟ")
    private val TENS = mapOf(1 to "ꯇꯔꯥ", 2 to "ꯀꯨꯟ", 3 to "ꯀꯨꯟꯊ꯭ꯔꯥ", 4 to "ꯅꯤꯐꯨ", 5 to "ꯌꯥꯡꯈꯩ", 6 to "ꯍꯨꯝꯐꯨ", 7 to "ꯍꯨꯝꯐꯨꯇꯔꯥ", 8 to "ꯃꯔꯤꯐꯨ", 9 to "ꯃꯔꯤꯐꯨꯇꯔꯥ")
    private const val HUNDRED = "ꯆꯥ"
    private const val THOUSAND = "ꯂꯤꯁꯤꯡ"
    private const val LAKH = "ꯂꯥꯈ"
    private const val CRORE = "ꯀꯔꯣꯔ"
    private const val POINT = "ꯄꯣꯏꯟꯇ"
    private const val MAX_CARDINAL = 999_999_999L

    private fun below100(n: Int): String {
        if (n == 0) return ""
        if (n < 10) return UNITS.getValue(n)
        val tens = n / 10
        val unit = n % 10
        return TENS.getValue(tens) + if (unit != 0) UNITS_AFTER_TENS.getValue(unit) else ""
    }

    private fun below1000(n: Int): List<String> {
        val words = ArrayList<String>()
        val hundreds = n / 100
        val rest = n % 100
        if (hundreds != 0) words.add(HUNDRED + UNITS_IN_COMPOUND.getValue(hundreds))
        if (rest != 0) words.add(below100(rest))
        return words
    }

    private fun digits(s: String): String = s.filter(::isDigit).map { d ->
        val v = digitValue(d)
        if (v == 0) ZERO else UNITS.getValue(v)
    }.joinToString(" ")

    private fun cardinal(s: String): String {
        if (s == "0") return ZERO
        if (s.length > 9 || s.toLong() > MAX_CARDINAL) return digits(s)
        var n = s.toLong()
        val words = ArrayList<String>()
        val crore = (n / 10_000_000).toInt(); n %= 10_000_000
        val lakh = (n / 100_000).toInt(); n %= 100_000
        val thousand = (n / 1000).toInt(); n %= 1000
        for ((count, scale) in listOf(crore to CRORE, lakh to LAKH, thousand to THOUSAND)) {
            if (count != 0) {
                words.add(scale)
                if (count >= 100) words.addAll(below1000(count)) else words.add(below100(count))
            }
        }
        words.addAll(below1000(n.toInt()))
        return words.filter { it.isNotEmpty() }.joinToString(" ")
    }

    private fun asciiDigits(s: String): String = s.map { ch ->
        val v = digitValue(ch)
        if (v >= 0) ('0' + v) else ch
    }.joinToString("")

    private fun intString(s: String): String = asciiDigits(s).dropWhile { it == '0' }.ifEmpty { "0" }

    private val DIGIT_CLASS = DIGIT_ZEROS.joinToString("") { z -> "\\x{" + Integer.toHexString(z) + "}-\\x{" + Integer.toHexString(z + 9) + "}" }
    private val NUM_RE = Pattern.compile("[$DIGIT_CLASS]+(?:,[$DIGIT_CLASS]{2,3})*(?:\\.[$DIGIT_CLASS]+)?")

    fun expandNumbers(text: String): String {
        val mapped = buildString(text.length) {
            for (ch in text) append(if (ch.code in 0xabf0..0xabf9) ('0' + (ch.code - 0xabf0)) else ch)
        }
        val matcher = NUM_RE.matcher(mapped)
        val out = StringBuffer()
        while (matcher.find()) {
            val token = matcher.group().replace(",", "")
            val replacement = if ('.' in token) {
                val i = token.indexOf('.')
                " ${cardinal(intString(token.substring(0, i)))} $POINT ${digits(token.substring(i + 1))} "
            } else if (token.length > 1 && token.startsWith("0")) {
                " ${digits(token)} "
            } else {
                " ${cardinal(intString(token))} "
            }
            matcher.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(replacement))
        }
        matcher.appendTail(out)
        return out.toString()
    }

    private val BREAK_STRENGTH = mapOf("minor" to 1, "major" to 2, "exclaim" to 3, "question" to 4)
    private val PUNCT_TO_BREAK = mapOf(
        CHEIKHEI to "major", '।' to "major", '॥' to "major", '.' to "major", '|' to "major",
        '?' to "question", AHANG_KHUDAM to "question", '!' to "exclaim",
        ',' to "minor", ';' to "minor", ':' to "minor", CHEIKHAN to "minor",
        '—' to "minor", '–' to "minor", '…' to "minor", '(' to "minor", ')' to "minor",
        '[' to "minor", ']' to "minor", '{' to "minor", '}' to "minor",
    )
    private val SILENT = "\"“”‘’'«»`*_#~^".toSet()
    private val SYMBOL_WORDS = mapOf("&" to " ꯑꯃꯁꯨꯡ ")
    private val LETTERS: Set<Char> = MAPUM.keys + LONSUM.keys + setOf(ATIYA, LETTER_I, LETTER_UN, I_LONSUM)
    private val SPACE_CLASS = SPACE_CODES.joinToString("") { "\\x{" + Integer.toHexString(it) + "}" }
    private val HYPHEN_RE = Pattern.compile("(?<=[^$SPACE_CLASS])-(?=[^$SPACE_CLASS])")

    fun cleanCharacters(text: String): String {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFC)
        return buildString(normalized.length) {
            for (ch in normalized) {
                if (ch in INVISIBLES) continue
                append(EXTENSIONS_TO_CORE[ch] ?: ch)
            }
        }
    }

    private fun splitSpaces(text: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        for (ch in text) {
            if (ch in SPACES) {
                if (cur.isNotEmpty()) { out.add(cur.toString()); cur.clear() }
            } else cur.append(ch)
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    fun normalizeText(text: String, finalBreak: Boolean = true): NormalizedText {
        val unknown = HashMap<Char, Int>()
        var t = MeiteiMayekTransliterator.transliterate(cleanCharacters(text))
        t = expandNumbers(t)
        for ((sym, words) in SYMBOL_WORDS) t = t.replace(sym, words)
        t = HYPHEN_RE.matcher(t).replaceAll(" ")
        t = t.replace("-", " , ")
        val pieces = StringBuilder()
        for (ch in t) {
            val level = PUNCT_TO_BREAK[ch]
            if (level != null) pieces.append(" \u0000").append(level).append("\u0000 ")
            else if (ch !in SILENT) pieces.append(ch)
        }
        val chunks = ArrayList<NormChunk>()
        for (tok in splitSpaces(pieces.toString())) {
            if (tok.length > 1 && tok.startsWith("\u0000") && tok.endsWith("\u0000")) {
                chunks.add(NormChunk("break", tok.trim('\u0000')))
                continue
            }
            val run = StringBuilder()
            for (ch in tok) {
                if (isWordChar(ch)) run.append(ch) else {
                    if (run.isNotEmpty()) { chunks.add(NormChunk("word", run.toString())); run.clear() }
                    unknown[ch] = (unknown[ch] ?: 0) + 1
                }
            }
            if (run.isNotEmpty()) chunks.add(NormChunk("word", run.toString()))
        }
        val kept = chunks.filter { c -> c.kind == "break" || c.text.any { it in LETTERS } }
        val merged = mergeBreaks(kept)
        if (finalBreak && merged.isNotEmpty() && merged.last().kind == "word") merged.add(NormChunk("break", "major"))
        return NormalizedText(merged, unknown)
    }

    private fun mergeBreaks(chunks: List<NormChunk>): ArrayList<NormChunk> {
        val out = ArrayList<NormChunk>()
        for (c in chunks) {
            if (c.kind == "break") {
                if (out.isEmpty()) continue
                val last = out.last()
                if (last.kind == "break") {
                    if ((BREAK_STRENGTH.getValue(c.text)) > BREAK_STRENGTH.getValue(last.text)) out[out.size - 1] = c
                    continue
                }
            }
            out.add(c)
        }
        return out
    }

    fun words(norm: NormalizedText): List<String> = norm.chunks.filter { it.kind == "word" }.map { it.text }

    private val SENTENCE_PAUSE = mapOf("major" to 0.30, "question" to 0.35, "exclaim" to 0.35)
    private const val MINOR_SPLIT_PAUSE = 0.15
    private const val MAX_WORDS = 30

    fun splitSentences(norm: NormalizedText, maxWords: Int = MAX_WORDS): List<SentencePart> {
        val sentences = ArrayList<List<NormChunk>>()
        var cur = ArrayList<NormChunk>()
        for (ch in norm.chunks) {
            cur.add(ch)
            if (ch.kind == "break" && ch.text in SENTENCE_PAUSE) { sentences.add(cur); cur = ArrayList() }
        }
        if (cur.any { it.kind == "word" }) sentences.add(cur + NormChunk("break", "major"))
        val out = ArrayList<SentencePart>()
        for (sent in sentences) {
            val last = sent.last()
            val pause = if (last.kind == "break") SENTENCE_PAUSE[last.text] ?: 0.3 else 0.3
            var parts = mutableListOf(mutableListOf<NormChunk>())
            var n = 0
            for (ch in sent) {
                parts.last().add(ch)
                if (ch.kind == "word") n++
                if (ch.kind == "break" && ch.text == "minor" && n >= maxWords) { parts.add(ArrayList()); n = 0 }
            }
            parts = parts.filter { p -> p.any { it.kind == "word" } }.toMutableList()
            parts.forEachIndexed { j, p ->
                out.add(SentencePart(NormalizedText(p, emptyMap()), if (j == parts.size - 1) pause else MINOR_SPLIT_PAUSE))
            }
        }
        return out
    }

    fun normalizeWord(word: String): String {
        val cs = word.toList()
        val out = ArrayList<Char>()
        for (i in cs.indices) {
            val ch = cs[i]
            val nxt = cs.getOrNull(i + 1)
            val prev = out.lastOrNull()
            if (ch in LONSUM_TO_MAPUM && nxt != null && nxt in VOWEL_SIGNS) { out.add(LONSUM_TO_MAPUM.getValue(ch)); continue }
            if (ch == APUN_IYEK && (prev == null || prev !in MAPUM || (nxt != null && nxt in VOWEL_SIGNS) || nxt == APUN_IYEK)) continue
            if (ch in VOWEL_SIGNS && prev == ch) continue
            if (ch == NUNG && prev == NUNG) continue
            if ((ch == LETTER_I || ch == I_LONSUM) && prev == 'ꯦ' && (nxt == null || nxt !in VOWEL_SIGNS)) {
                out[out.size - 1] = 'ꯩ'
                continue
            }
            out.add(ch)
        }
        return out.joinToString("")
    }

    private class Phone(
        val sym: String,
        val isVowel: Boolean,
        val start: Int,
        val end: Int,
        val dead: Boolean = false,
        val lonsum: Boolean = false,
        val glideCand: Boolean = false,
        val glideOnly: Boolean = false,
        var toneMark: Boolean = false,
    )

    private fun wordToPhones(word: String): List<Phone> {
        val phones = ArrayList<Phone>()
        var pendingLum = false
        val cs = word.toList()
        val n = cs.size
        fun addVowel(sym: String, start: Int, end: Int, toneMark: Boolean = false, glideCand: Boolean = false, glideOnly: Boolean = false) {
            val tm = pendingLum || toneMark
            phones.add(Phone(sym, true, start, end, glideCand = glideCand, glideOnly = glideOnly, toneMark = tm))
            pendingLum = false
        }
        fun addPhone(sym: String, isVowel: Boolean, start: Int, end: Int, dead: Boolean = false, lonsum: Boolean = false, glideCand: Boolean = false, glideOnly: Boolean = false, toneMark: Boolean = false) {
            phones.add(Phone(sym, isVowel, start, end, dead, lonsum, glideCand, glideOnly, toneMark))
        }
        var i = 0
        while (i < n) {
            val ch = cs[i]
            if (ch in MAPUM || ch == ATIYA) {
                val base = if (ch == ATIYA) null else MAPUM.getValue(ch)
                var j = i + 1
                var lum = false
                while (j < n && cs[j] == LUM_IYEK) { lum = true; j++ }
                val nxt = cs.getOrNull(j)
                if (nxt != null && nxt in VOWEL_SIGNS) {
                    if (base != null) addPhone(base, false, i, i + 1)
                    addVowel(VOWEL_SIGNS.getValue(nxt), j, j + 1, toneMark = lum)
                    i = j + 1
                    continue
                }
                if (nxt == APUN_IYEK && base != null) {
                    addPhone(base, false, i, j + 1, dead = true)
                    pendingLum = pendingLum || lum
                    i = j + 1
                    continue
                }
                if ((nxt == LETTER_I || nxt == LETTER_UN) && base != null) {
                    addPhone(base, false, i, j, dead = true)
                    pendingLum = pendingLum || lum
                    i = j
                    continue
                }
                if (base != null) addPhone(base, false, i, i + 1)
                addVowel(INHERENT, if (base == null) i else i + 1, j, toneMark = lum)
                i = j
                continue
            }
            if (ch in LONSUM) addPhone(LONSUM.getValue(ch), false, i, i + 1, dead = true, lonsum = true)
            else if (ch == NUNG) addPhone("NG", false, i, i + 1, dead = true, lonsum = true)
            else if (ch == LETTER_I) addVowel("I", i, i + 1, glideCand = true)
            else if (ch == LETTER_UN) addVowel("U", i, i + 1, glideCand = true)
            else if (ch == I_LONSUM) addVowel("I", i, i + 1, glideCand = true, glideOnly = true)
            else if (ch in VOWEL_SIGNS) addVowel(VOWEL_SIGNS.getValue(ch), i, i + 1)
            else if (ch == LUM_IYEK) {
                var lastV: Phone? = null
                for (k in phones.indices.reversed()) if (phones[k].isVowel) { lastV = phones[k]; break }
                if (lastV != null) lastV.toneMark = true else pendingLum = true
            }
            i++
        }
        return phones
    }

    private fun canTakeGlide(nucleus: String, glide: String) = nucleus !in DIPHTHONG_NUCLEI && nucleus != glide

    private fun validMedialOnset(c1: String, c2: String): Boolean {
        if (c1 == c2) return false
        if (c2 == "Y" || c2 == "W") return true
        return (c2 == "R" || c2 == "L") && c1 in OBSTRUENTS && c1 != "H"
    }

    private fun splitCluster(run: List<Phone>): Pair<List<Phone>, List<Phone>> {
        if (run.isEmpty()) return emptyList<Phone>() to emptyList()
        var take = 0
        if (!run.last().lonsum) {
            take = 1
            if (run.size >= 2 && !run[run.size - 2].lonsum && validMedialOnset(run[run.size - 2].sym, run.last().sym)) take = 2
        }
        return run.subList(0, run.size - take).toList() to run.subList(run.size - take, run.size).toList()
    }

    private class Group(val nucleus: Int) {
        var glide: Int? = null
        var onset: List<Phone> = emptyList()
        var coda: List<Phone> = emptyList()
    }

    private fun sylpos(index: Int, n: Int) = when {
        n == 1 -> 1
        index == 0 -> 2
        index == n - 1 -> 4
        else -> 3
    }

    private fun syllabifyPhones(phones: List<Phone>, word: String): List<MeiteiSyllable> {
        val groups = ArrayList<Group>()
        phones.forEachIndexed { k, p ->
            if (!p.isVowel) return@forEachIndexed
            val prev = phones.getOrNull(k - 1)
            val g = groups.lastOrNull()
            if (p.glideCand && prev != null && prev.isVowel && g != null && g.nucleus == k - 1 && g.glide == null && canTakeGlide(prev.sym, p.sym)) {
                g.glide = k
            } else groups.add(Group(k))
        }
        if (groups.isEmpty()) {
            if (phones.isEmpty()) return emptyList()
            val start = phones.first().start
            val end = phones.last().end
            return listOf(MeiteiSyllable(phones.map { it.sym }, INHERENT, null, emptyList(), word.substring(start, end), false))
        }
        groups[0].onset = phones.subList(0, groups[0].nucleus).toList()
        for (gi in 0 until groups.size - 1) {
            val g = groups[gi]
            val nxt = groups[gi + 1]
            val end = g.glide ?: g.nucleus
            val (coda, onset) = splitCluster(phones.subList(end + 1, nxt.nucleus))
            g.coda = coda
            nxt.onset = onset
        }
        val last = groups.last()
        last.coda = phones.subList((last.glide ?: last.nucleus) + 1, phones.size).toList()
        val starts = IntArray(groups.size) { gi ->
            val g = groups[gi]
            var minimum = phones[g.nucleus].start
            for (p in g.onset) minimum = minOf(minimum, p.start)
            g.glide?.let { p -> minimum = minOf(minimum, phones[p].start) }
            for (p in g.coda) minimum = minOf(minimum, p.start)
            minimum
        }
        starts[0] = 0
        val bounds = starts + word.length
        return groups.mapIndexed { gi, g ->
            val nuc = phones[g.nucleus]
            val gl = g.glide?.let { phones[it] }
            MeiteiSyllable(
                onset = g.onset.map { it.sym },
                nucleus = nuc.sym,
                glide = gl?.sym,
                coda = g.coda.map { it.sym },
                surface = word.substring(bounds[gi], bounds[gi + 1]),
                toneMark = nuc.toneMark || (gl?.toneMark == true),
            )
        }
    }

    fun syllabifyWord(word: String): List<MeiteiSyllable> {
        val normalized = normalizeWord(word)
        return syllabifyPhones(wordToPhones(normalized), normalized)
    }

    private const val UNK = 1
    private const val BOS = 2
    private const val EOS = 3
    private const val WB = 4
    private val BREAK_IDS = mapOf("minor" to 5, "major" to 6, "question" to 7, "exclaim" to 8)
    private const val R_SPECIAL = 1
    private const val R_BREAK = 2
    private const val R_ONSET = 3
    private const val R_ONSET_CL = 4
    private const val R_NUCLEUS = 5
    private const val R_GLIDE = 6
    private const val R_CODA = 7

    class Tokenizer(symbols: List<String>) {
        private val ids: Map<String, Int> = symbols.withIndex().associate { (i, s) -> s to i }

        private fun id(sym: String): Int = ids[sym] ?: UNK

        fun tokenize(norm: NormalizedText): Tokenized {
            val rows = ArrayList<IntArray>()
            rows.add(intArrayOf(BOS, R_SPECIAL, 0, 0, -1, -1))
            val syllables = ArrayList<MeiteiSyllable>()
            val ws = ArrayList<String>()
            norm.chunks.forEachIndexed { ci, chunk ->
                if (chunk.kind == "break") {
                    rows.add(intArrayOf(BREAK_IDS.getValue(chunk.text), R_BREAK, 0, 0, -1, -1))
                    return@forEachIndexed
                }
                val wi = ws.size
                val word = normalizeWord(chunk.text)
                ws.add(word)
                if (ci > 0 && norm.chunks[ci - 1].kind == "word") rows.add(intArrayOf(WB, R_SPECIAL, 0, 0, -1, -1))
                val syls = syllabifyWord(word)
                syls.forEachIndexed { si, s ->
                    val k = syllables.size
                    val pos = sylpos(si, syls.size)
                    val tm = if (s.toneMark) 1 else 0
                    s.onset.forEachIndexed { oi, c ->
                        rows.add(intArrayOf(id(c), if (oi == 0) R_ONSET else R_ONSET_CL, pos, tm, k, wi))
                    }
                    rows.add(intArrayOf(id(s.nucleus), R_NUCLEUS, pos, tm, k, wi))
                    s.glide?.let { rows.add(intArrayOf(id(it), R_GLIDE, pos, tm, k, wi)) }
                    s.coda.forEach { c -> rows.add(intArrayOf(id(c), R_CODA, pos, tm, k, wi)) }
                    syllables.add(MeiteiSyllable(s.onset, s.nucleus, s.glide, s.coda, s.surface, s.toneMark))
                }
            }
            rows.add(intArrayOf(EOS, R_SPECIAL, 0, 0, -1, -1))
            val n = rows.size
            return Tokenized(
                sym = IntArray(n) { rows[it][0] },
                role = IntArray(n) { rows[it][1] },
                sylpos = IntArray(n) { rows[it][2] },
                toneMark = IntArray(n) { rows[it][3] },
                sylIdx = IntArray(n) { rows[it][4] },
                wordIdx = IntArray(n) { rows[it][5] },
                nSyllables = syllables.size,
                words = ws,
                syllables = syllables,
            )
        }
    }
}
