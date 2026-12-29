package app.absentmotion

import app.absentmotion.tts.MeiteiLonFrontend
import app.absentmotion.tts.MeiteiMayekTransliterator
import org.junit.Assert.assertEquals
import org.junit.Test

class MeiteiMayekTransliteratorTest {
    @Test fun goldenVectors() {
        val cases = listOf(
            "meiteilon" to "ꯃꯩꯇꯩꯂꯣꯟ",
            "meitei mayek" to "ꯃꯩꯇꯩ ꯃꯌꯦꯛ",
            "manipur" to "ꯃꯅꯤꯄꯨꯔ",
            "manipuri" to "ꯃꯅꯤꯄꯨꯔꯤ",
            "imphaal" to "ꯏꯝꯐꯥꯜ",
            "loktaak" to "ꯂꯣꯛꯇꯥꯛ",
            "kanglaa" to "ꯀꯪꯂꯥ",
            "kangleipaak" to "ꯀꯪꯂꯩꯄꯥꯛ",
            "angaangba machuse 1adum phajei" to "ꯑꯉꯥꯡꯕ ꯃꯆꯨꯁꯦ ꯱ꯑꯗꯨꯝ ꯐꯖꯩ",
            "aingbi" to "ꯑꯏꯪꯕꯤ",
            "eikhoigi" to "ꯑꯩꯈꯣꯏꯒꯤ",
            "khwaidagi" to "ꯈ꯭ꯋꯥꯏꯗꯒꯤ",
            "khwaaidagi" to "ꯈ꯭ꯋꯥꯏꯗꯒꯤ",
            "adubu" to "ꯑꯗꯨꯕꯨ",
            "akhaangba" to "ꯑꯈꯥꯡꯕ",
            "chao" to "ꯆꯥꯑꯣ",
            "chaao" to "ꯆꯥꯑꯣ",
            "chaoo" to "ꯆꯥꯎ",
            "chaaoo" to "ꯆꯥꯎ",
            "chau" to "ꯆꯥꯎ",
            "chaau" to "ꯆꯥꯎ",
            "chou" to "ꯆꯧ",
            "jou" to "ꯖꯧ",
            "jao" to "ꯖꯥꯑꯣ",
            "jaao" to "ꯖꯥꯑꯣ",
            "npsnb" to "ꯅꯞꯁꯟꯕ",
            "napiraa" to "ꯅꯄꯤꯔꯥ",
            "npiraa" to "ꯅꯄꯤꯔꯥ",
            "queen" to "ꯀ꯭ꯋꯤꯟ",
            "xmaas tree" to "ꯀ꯭ꯁꯃꯥꯁ ꯇ꯭ꯔꯤ",
            "apex" to "ꯑꯄꯦꯀ꯭ꯁ",
            "kung" to "ꯀꯨꯡ",
            "kaangi" to "ꯀꯥꯉꯤ",
            "kaanggi" to "ꯀꯥꯡꯒꯤ",
            "kaang gi" to "ꯀꯥꯡ ꯒꯤ",
            "kaang" to "ꯀꯥꯡ",
            "nang" to "ꯅꯪ",
            "nanggi" to "ꯅꯪꯒꯤ",
            "nangi" to "ꯅꯉꯤ",
            "nng" to "ꯅꯪ",
            "kng" to "ꯀꯪ",
            "kng gi" to "ꯀꯪ ꯒꯤ",
            "knga" to "ꯀꯉ",
            "kngaa" to "ꯀꯉꯥ",
            "ang" to "ꯑꯪ",
            "aam" to "ꯑꯥꯝ",
            "aang" to "ꯑꯥꯡ",
            "aangi" to "ꯑꯥꯉꯤ",
            "3218765425975" to "꯳꯲꯱꯸꯷꯶꯵꯴꯲꯵꯹꯷꯵",
            "se ei" to "ꯁꯦ ꯑꯩ",
            "chatlage ." to "ꯆꯠꯂꯒꯦ ꯫",
            "chatlge ." to "ꯆꯠꯂꯒꯦ ꯫",
            "sidi eisu meitei mayek eeba heirani bu ." to "ꯁꯤꯗꯤ ꯑꯩꯁꯨ ꯃꯩꯇꯩ ꯃꯌꯦꯛ ꯏꯕ ꯍꯩꯔꯅꯤ ꯕꯨ ꯫",
            "aavaa anaa yaudaba oirasanu" to "ꯑꯥꯚꯥ ꯑꯅꯥ ꯌꯥꯎꯗꯕ ꯑꯣꯏꯔꯁꯅꯨ",
            "zebraa se kari kouge" to "ꯖꯦꯕ꯭ꯔꯥ ꯁꯦ ꯀꯔꯤ ꯀꯧꯒꯦ",
            "kaagaz haibadi che ni" to "ꯀꯥꯒꯖ ꯍꯥꯏꯕꯗꯤ ꯆꯦ ꯅꯤ",
            "saandhyaa" to "ꯁꯥꯟꯙ꯭ꯌꯥ",
            "khwairamband" to "ꯈ꯭ꯋꯥꯏꯔꯝꯕꯟꯗ",
            "maangkhre" to "ꯃꯥꯡꯈ꯭ꯔꯦ",
            "kwaakeithel" to "ꯀ꯭ꯋꯥꯀꯩꯊꯦꯜ",
            "yaoshaang" to "ꯌꯥꯑꯣꯁꯥꯡ",
            "yaaoshaang" to "ꯌꯥꯑꯣꯁꯥꯡ",
            "punshi" to "ꯄꯨꯟꯁꯤ",
            "shillong" to "ꯁꯤꯜꯂꯣꯡ",
            "shyaam" to "ꯁ꯭ꯌꯥꯝ",
            "shwetaa" to "ꯁ꯭ꯋꯦꯇꯥ",
            "shing" to "ꯁꯤꯡ",
            "chhaa" to "ꯆꯥ",
            "paatra" to "ꯄꯥꯇ꯭ꯔ",
            "apraa" to "ꯑꯄ꯭ꯔꯥ",
            "baakya" to "ꯕꯥꯀ꯭ꯌ",
            "kanyaa" to "ꯀꯅ꯭ꯌꯥ",
            "sajibu" to "ꯁꯖꯤꯕꯨ",
            "khurumjari" to "ꯈꯨꯔꯨꯝꯖꯔꯤ",
            "chakkouba" to "ꯆꯛꯀꯧꯕ",
            "chaakkouba" to "ꯆꯥꯛꯀꯧꯕ",
            "cheiraoba" to "ꯆꯩꯔꯥꯑꯣꯕ",
            "cheiraaoba" to "ꯆꯩꯔꯥꯑꯣꯕ",
            "thawai" to "ꯊꯋꯥꯏ",
            "thawaai" to "ꯊꯋꯥꯏ",
            "lai" to "ꯂꯥꯏ",
            "mai" to "ꯃꯥꯏ",
            "waahei" to "ꯋꯥꯍꯩ",
            "3.14" to "꯳.꯱꯴",
            "meiteilon.org" to "ꯃꯩꯇꯩꯂꯣꯟ.ꯑꯣꯔꯒ",
            "wait..." to "ꯋꯥꯏꯠ...",
            "eikhoigi. nanggi." to "ꯑꯩꯈꯣꯏꯒꯤ꯫ ꯅꯪꯒꯤ꯫",
        )
        for ((input, expected) in cases) {
            assertEquals(input, expected, MeiteiMayekTransliterator.transliterate(input))
        }
    }

    @Test fun caseAndPassthrough() {
        assertEquals("ꯃꯩꯇꯩꯂꯣꯟ", MeiteiMayekTransliterator.transliterate("MEITEILON"))
        assertEquals("ꯀ꯭ꯋꯥꯀꯩꯊꯦꯜ", MeiteiMayekTransliterator.transliterate("KwaaKeiThel"))
        assertEquals("ꯑꯩꯈꯣꯏꯒꯤ, ꯅꯪꯒꯤ! (ꯃꯅꯤꯄꯨꯔ)?", MeiteiMayekTransliterator.transliterate("eikhoigi, nanggi! (manipur)?"))
        assertEquals("ꯃꯩꯇꯩꯂꯣꯟ\nꯃꯅꯤꯄꯨꯔ", MeiteiMayekTransliterator.transliterate("meiteilon\nmanipur"))
        assertEquals("ꯃꯩꯇꯩꯂꯣꯟ", MeiteiMayekTransliterator.transliterate("ꯃꯩꯇꯩꯂꯣꯟ"))
        assertEquals("ꯆꯐé", MeiteiMayekTransliterator.transliterate("café"))
    }

    @Test fun options() {
        assertEquals("ꯃꯅꯤꯄꯨꯔ 1992.", MeiteiMayekTransliterator.transliterate("manipur 1992.", convertDigits = false, convertPeriod = false))
        assertEquals("ꯃꯅꯤꯄꯨꯔ ꯱꯹꯹꯲.", MeiteiMayekTransliterator.transliterate("manipur 1992.", convertPeriod = false))
        assertEquals("ꯃꯅꯤꯄꯨꯔ 1992꯫", MeiteiMayekTransliterator.transliterate("manipur 1992.", convertDigits = false))
        assertEquals("ꯀ1ꯑ", MeiteiMayekTransliterator.transliterate("k1a", convertDigits = false))
    }

    @Test fun frontendAcceptsRomanMeitei() {
        val normalized = MeiteiLonFrontend.normalizeText("manipur")
        assertEquals(listOf("ꯃꯅꯤꯄꯨꯔ"), MeiteiLonFrontend.words(normalized))
    }

    @Test fun frontendKeepsMayekInput() {
        val normalized = MeiteiLonFrontend.normalizeText("ꯃꯅꯤꯄꯨꯔ")
        assertEquals(listOf("ꯃꯅꯤꯄꯨꯔ"), MeiteiLonFrontend.words(normalized))
    }
}
