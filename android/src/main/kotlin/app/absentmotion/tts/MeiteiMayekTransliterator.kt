package app.absentmotion.tts

import java.util.Locale

internal object MeiteiMayekTransliterator {
    private const val STATE_NONE = 0
    private const val STATE_CONSONANT = 1
    private const val STATE_VOWEL = 2
    private const val STATE_NUNG = 3
    private const val MODE_VOWEL = 0
    private const val MODE_CONSONANT = 1
    private const val MODE_LONSUM = 2
    private const val ANAP = "\uABE5"
    private const val APUN = "\uABED"

    private fun isAsciiAlpha(ch: Char?): Boolean = ch != null && ch in 'a'..'z'
    private fun isAsciiDigit(ch: Char?): Boolean = ch != null && ch in '0'..'9'

    private class Phoneme(
        val phoneme: String,
        val isVowel: Boolean = false,
        val asVowel: String = "",
        val asConsonant: String = "",
        val canBeLonsum: Boolean = false,
        val asLonsum: String = "",
        val isNumeric: Boolean = false,
        forceUnknown: Boolean = false,
    ) {
        val isUnknown: Boolean = forceUnknown || phoneme.isEmpty() ||
            !(isAsciiAlpha(phoneme.getOrNull(0)) || isAsciiDigit(phoneme.getOrNull(0)))
    }

    private class Output(val phoneme: Phoneme, var mode: Int) {
        fun render(): String = when (mode) {
            MODE_VOWEL -> phoneme.asVowel
            MODE_LONSUM -> phoneme.asLonsum
            else -> phoneme.asConsonant
        }
    }

    private val PHONEMES: Map<String, Phoneme> = buildMap {
        put("a", Phoneme("a", isVowel = true, asConsonant = "ꯑ"))
        put("aa", Phoneme("aa", isVowel = true, asVowel = "ꯥ", asConsonant = "ꯑꯥ"))
        put("b", Phoneme("b", asConsonant = "ꯕ"))
        put("bh", Phoneme("bh", asConsonant = "ꯚ"))
        put("c", Phoneme("c", asConsonant = "ꯆ"))
        put("ch", Phoneme("ch", asConsonant = "ꯆ"))
        put("chh", Phoneme("chh", asConsonant = "ꯆ"))
        put("d", Phoneme("d", asConsonant = "ꯗ"))
        put("dh", Phoneme("dh", asConsonant = "ꯙ"))
        put("e", Phoneme("e", isVowel = true, asVowel = "ꯦ", asConsonant = "ꯑꯦ"))
        put("ee", Phoneme("ee", isVowel = true, asVowel = "ꯤ", asConsonant = "ꯏ"))
        put("ei", Phoneme("ei", isVowel = true, asVowel = "ꯩ", asConsonant = "ꯑꯩ"))
        put("f", Phoneme("f", asConsonant = "ꯐ"))
        put("g", Phoneme("g", asConsonant = "ꯒ"))
        put("gh", Phoneme("gh", asConsonant = "ꯘ"))
        put("h", Phoneme("h", asConsonant = "ꯍ"))
        put("i", Phoneme("i", isVowel = true, asVowel = "ꯤ", asConsonant = "ꯏ"))
        put("j", Phoneme("j", asConsonant = "ꯖ"))
        put("jh", Phoneme("jh", asConsonant = "ꯓ"))
        put("k", Phoneme("k", asConsonant = "ꯀ", canBeLonsum = true, asLonsum = "ꯛ"))
        put("kh", Phoneme("kh", asConsonant = "ꯈ"))
        put("l", Phoneme("l", asConsonant = "ꯂ", canBeLonsum = true, asLonsum = "ꯜ"))
        put("m", Phoneme("m", asConsonant = "ꯃ", canBeLonsum = true, asLonsum = "ꯝ"))
        put("n", Phoneme("n", asConsonant = "ꯅ", canBeLonsum = true, asLonsum = "ꯟ"))
        put("ng", Phoneme("ng", asVowel = "ꯪ", asConsonant = "ꯉ", canBeLonsum = true, asLonsum = "ꯡ"))
        put("o", Phoneme("o", isVowel = true, asVowel = "ꯣ", asConsonant = "ꯑꯣ"))
        put("oo", Phoneme("oo", isVowel = true, asVowel = "ꯨ", asConsonant = "ꯎ"))
        put("ou", Phoneme("ou", isVowel = true, asVowel = "ꯧ", asConsonant = "ꯑꯧ"))
        put("p", Phoneme("p", asConsonant = "ꯄ", canBeLonsum = true, asLonsum = "ꯞ"))
        put("ph", Phoneme("ph", asConsonant = "ꯐ"))
        put("r", Phoneme("r", asConsonant = "ꯔ"))
        put("s", Phoneme("s", asConsonant = "ꯁ"))
        put("sh", Phoneme("sh", asConsonant = "ꯁ"))
        put("t", Phoneme("t", asConsonant = "ꯇ", canBeLonsum = true, asLonsum = "ꯠ"))
        put("th", Phoneme("th", asConsonant = "ꯊ"))
        put("u", Phoneme("u", isVowel = true, asVowel = "ꯨ", asConsonant = "ꯎ"))
        put("v", Phoneme("v", asConsonant = "ꯚ"))
        put("w", Phoneme("w", asConsonant = "ꯋ"))
        put("y", Phoneme("y", asConsonant = "ꯌ"))
        put("z", Phoneme("z", asConsonant = "ꯖ"))
        put(".", Phoneme(".", asConsonant = "꯫"))
        put("q", Phoneme("q", asConsonant = "ꯀ\uABEDꯋ"))
        put("qu", Phoneme("qu", asConsonant = "ꯀ\uABEDꯋ"))
        put("x", Phoneme("x", asConsonant = "ꯀ\uABEDꯁ"))
        put("0", Phoneme("0", asConsonant = "꯰", isNumeric = true))
        put("1", Phoneme("1", asConsonant = "꯱", isNumeric = true))
        put("2", Phoneme("2", asConsonant = "꯲", isNumeric = true))
        put("3", Phoneme("3", asConsonant = "꯳", isNumeric = true))
        put("4", Phoneme("4", asConsonant = "꯴", isNumeric = true))
        put("5", Phoneme("5", asConsonant = "꯵", isNumeric = true))
        put("6", Phoneme("6", asConsonant = "꯶", isNumeric = true))
        put("7", Phoneme("7", asConsonant = "꯷", isNumeric = true))
        put("8", Phoneme("8", asConsonant = "꯸", isNumeric = true))
        put("9", Phoneme("9", asConsonant = "꯹", isNumeric = true))
    }

    private val APUN_PAIRS: Set<String> = setOf(
        "b-r", "dh-r", "dh-y", "f-r", "g-r", "g-y", "j-r", "j-y", "k-w", "k-y", "kh-r", "kh-w",
        "n-y", "p-r", "p-y", "ph-r", "s-w", "s-y", "sh-w", "sh-y", "t-r", "th-r", "v-y",
    )
    private val ANAP_BEFORE_VOWELS: Set<String> = setOf("i", "ee", "o", "u", "oo")
    private val PHI = Phoneme("")
    private val ANAP_PHONEME = Phoneme(ANAP, asConsonant = ANAP)
    private val APUN_PHONEME = Phoneme(APUN, asConsonant = APUN)

    private fun passthrough(ch: Char): Phoneme = Phoneme(ch.toString(), asConsonant = ch.toString(), forceUnknown = true)

    private fun shouldConvertPeriod(text: String, index: Int): Boolean {
        val prev = text.getOrNull(index - 1)
        val next = text.getOrNull(index + 1)
        if (prev == '.' || next == '.') return false
        if (isAsciiAlpha(next) || isAsciiDigit(next)) return false
        return true
    }

    fun transliterate(text: String, convertDigits: Boolean = true, convertPeriod: Boolean = true): String {
        val normalized = text.lowercase(Locale.ROOT)
        val phonemes = ArrayList<Phoneme>()
        var prev = PHI
        for (i in normalized.indices) {
            val next = normalized[i]
            if (next == '.') {
                val phoneme = if (convertPeriod && shouldConvertPeriod(normalized, i)) {
                    PHONEMES["."] ?: passthrough('.')
                } else passthrough('.')
                phonemes.add(phoneme)
                prev = phoneme
                continue
            }
            if (isAsciiDigit(next)) {
                val phoneme = if (convertDigits) PHONEMES[next.toString()] ?: passthrough(next) else passthrough(next)
                phonemes.add(phoneme)
                prev = phoneme
                continue
            }
            if (!isAsciiAlpha(next)) {
                val phoneme = passthrough(next)
                phonemes.add(phoneme)
                prev = phoneme
                continue
            }
            val combined = if (prev.phoneme.isNotEmpty()) PHONEMES[prev.phoneme + next] else null
            if (combined == null) {
                val phoneme = PHONEMES[next.toString()] ?: passthrough(next)
                phonemes.add(phoneme)
                prev = phoneme
            } else {
                phonemes.removeAt(phonemes.size - 1)
                phonemes.add(combined)
                prev = combined
            }
        }
        return convertToMayek(phonemes)
    }

    private fun convertToMayek(phonemes: List<Phoneme>): String {
        val output = ArrayList<Output>()
        var state = STATE_NONE
        var prev = Output(PHI, MODE_CONSONANT)
        for (curr in phonemes) {
            if (curr.isUnknown) {
                output.add(Output(curr, MODE_CONSONANT))
                state = STATE_NONE
                prev = Output(PHI, MODE_CONSONANT)
                continue
            }
            if (curr.isNumeric) {
                val nextOutput = Output(curr, MODE_CONSONANT)
                output.add(nextOutput)
                state = STATE_NONE
                prev = nextOutput
                continue
            }
            when (state) {
                STATE_NONE -> {
                    val nextOutput = Output(curr, MODE_CONSONANT)
                    output.add(nextOutput)
                    state = if (curr.isVowel) STATE_VOWEL else STATE_CONSONANT
                    prev = nextOutput
                }
                STATE_NUNG -> {
                    if (curr.isVowel) {
                        prev.mode = MODE_CONSONANT
                        val nextOutput = Output(curr, MODE_VOWEL)
                        output.add(nextOutput)
                        state = STATE_VOWEL
                        prev = nextOutput
                    } else {
                        val nextOutput = Output(curr, MODE_CONSONANT)
                        output.add(nextOutput)
                        state = STATE_CONSONANT
                        prev = nextOutput
                    }
                }
                STATE_CONSONANT -> {
                    if (curr.isVowel) {
                        val nextOutput = Output(curr, MODE_VOWEL)
                        output.add(nextOutput)
                        state = STATE_VOWEL
                        if (prev.mode == MODE_LONSUM) prev.mode = MODE_CONSONANT
                        prev = nextOutput
                    } else if (curr.phoneme == "ng") {
                        val nextOutput = Output(curr, MODE_VOWEL)
                        output.add(nextOutput)
                        state = STATE_NUNG
                        prev = nextOutput
                    } else if (APUN_PAIRS.contains(prev.phoneme.phoneme + "-" + curr.phoneme)) {
                        if (prev.mode == MODE_LONSUM) prev.mode = MODE_CONSONANT
                        output.add(Output(APUN_PHONEME, MODE_CONSONANT))
                        val nextOutput = Output(curr, MODE_CONSONANT)
                        output.add(nextOutput)
                        state = STATE_CONSONANT
                        prev = nextOutput
                    } else {
                        val mode = if (curr.canBeLonsum && prev.mode != MODE_LONSUM) MODE_LONSUM else MODE_CONSONANT
                        val nextOutput = Output(curr, mode)
                        output.add(nextOutput)
                        state = STATE_CONSONANT
                        prev = nextOutput
                    }
                }
                else -> {
                    if (curr.isVowel) {
                        if (prev.phoneme.phoneme == "a" && prev.mode == MODE_VOWEL && curr.phoneme in ANAP_BEFORE_VOWELS) {
                            output.add(Output(ANAP_PHONEME, MODE_CONSONANT))
                        }
                        val nextOutput = Output(curr, MODE_CONSONANT)
                        output.add(nextOutput)
                        state = STATE_CONSONANT
                        prev = nextOutput
                    } else if (curr.phoneme == "ng" && prev.phoneme.phoneme == "a") {
                        val nextOutput = Output(curr, MODE_VOWEL)
                        output.add(nextOutput)
                        state = STATE_NUNG
                        prev = nextOutput
                    } else {
                        val mode = if (curr.canBeLonsum) MODE_LONSUM else MODE_CONSONANT
                        val nextOutput = Output(curr, mode)
                        output.add(nextOutput)
                        state = STATE_CONSONANT
                        prev = nextOutput
                    }
                }
            }
        }
        return buildString { for (item in output) append(item.render()) }
    }
}
