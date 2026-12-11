package io.github.khaerldev.lyricradar.lyrics

import net.sourceforge.pinyin4j.PinyinHelper
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType
import java.text.Normalizer

/**
 * Offline romanisation of lyric lines.
 *
 *  - Japanese kana  -> romaji (kanji is left as-is: no offline dictionary)
 *  - Korean         -> Revised Romanization (jamo decomposition)
 *  - Devanagari     -> Latin (Hindi, Bollywood-style spelling)
 *  - Chinese        -> Hanyu Pinyin (pinyin4j, bundled dictionary)
 *  - Arabic / Urdu  -> Latin (consonant skeleton + written short vowels)
 *  - Greek          -> Latin (modern, with digraphs)
 *  - anything else  -> platform ICU (Thai, Hebrew, …) or accent stripping
 */
object Romanizer {

    private val kanaRegex = Regex("[\\u3040-\\u30ff]")
    private val hangulRegex = Regex("[\\uac00-\\ud7af\\u1100-\\u11ff\\u3130-\\u318f]")
    private val hanRegex = Regex("[\\u3400-\\u4dbf\\u4e00-\\u9fff\\uf900-\\ufaff]")
    private val devanagariRegex = Regex("[\\u0900-\\u097F]")
    private val arabicRegex = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\uFB50-\\uFDFF\\uFE70-\\uFEFF]")
    private val greekRegex = Regex("[\\u0370-\\u03FF\\u1F00-\\u1FFF]")
    private val nonLatinRegex = Regex("[^\\u0000-\\u024f\\u1e00-\\u1eff]")

    fun romanizeLine(text: String?): String {
        val source = text ?: return ""
        if (source.isBlank()) return source

        var out = source
        when {
            kanaRegex.containsMatchIn(out) -> out = romanizeKana(out)
            hangulRegex.containsMatchIn(out) -> out = romanizeHangul(out)
            devanagariRegex.containsMatchIn(out) -> out = romanizeDevanagari(out)
            hanRegex.containsMatchIn(out) -> out = romanizeHan(out)
            arabicRegex.containsMatchIn(out) -> out = romanizeArabic(out)
            greekRegex.containsMatchIn(out) -> out = romanizeGreek(out)
        }

        if (nonLatinRegex.containsMatchIn(out)) {
            out = universalTransliterate(out) ?: stripAccents(out)
        }

        return out.replace(Regex("[ \\t]{2,}"), " ").trim()
    }

    fun romanizeLines(lines: List<String>): List<String> = lines.map { romanizeLine(it) }

    /* ------------------------------------------------------------------ */
    /* Japanese                                                           */
    /* ------------------------------------------------------------------ */

    fun romanizeKana(text: String): String {
        val hiragana = StringBuilder(text.length)
        for (ch in text) {
            hiragana.append(
                if (ch in '\u30a1'..'\u30f6') (ch.code - 0x60).toChar() else ch
            )
        }

        val out = StringBuilder()
        val src = hiragana.toString()
        var i = 0
        while (i < src.length) {
            val ch = src[i]

            // っ doubles the next consonant; ー extends the previous vowel.
            if (ch == 'っ') {
                val next = src.getOrNull(i + 1)
                val pair = next?.let { kanaMap[it.toString() + (src.getOrNull(i + 2) ?: "")] }
                val nextConsonant = (pair ?: next?.toString()?.let { kanaMap[it] } ?: "")?.firstOrNull()
                if (nextConsonant != null && nextConsonant.isLetter()) out.append(nextConsonant)
                i++
                continue
            }
            if (ch == 'ー') {
                val last = out.lastOrNull()
                if (last != null && "aeiou".contains(last)) out.append(last)
                i++
                continue
            }
            if (ch == 'ん') {
                out.append('n')
                i++
                continue
            }

            val two = buildString {
                append(ch)
                src.getOrNull(i + 1)?.let { append(it) }
            }
            val digraph = kanaMap[two]
            if (digraph != null) {
                out.append(digraph)
                i += 2
                continue
            }

            val single = kanaMap[ch.toString()]
            if (single != null) {
                out.append(single)
            } else {
                out.append(ch)
            }
            i++
        }
        return out.toString()
    }

    private val kanaMap: Map<String, String> = buildMap {
        val rows = listOf(
            "あ" to "a", "い" to "i", "う" to "u", "え" to "e", "お" to "o",
            "か" to "ka", "き" to "ki", "く" to "ku", "け" to "ke", "こ" to "ko",
            "さ" to "sa", "し" to "shi", "す" to "su", "せ" to "se", "そ" to "so",
            "た" to "ta", "ち" to "chi", "つ" to "tsu", "て" to "te", "と" to "to",
            "な" to "na", "に" to "ni", "ぬ" to "nu", "ね" to "ne", "の" to "no",
            "は" to "ha", "ひ" to "hi", "ふ" to "fu", "へ" to "he", "ほ" to "ho",
            "ま" to "ma", "み" to "mi", "む" to "mu", "め" to "me", "も" to "mo",
            "や" to "ya", "ゆ" to "yu", "よ" to "yo",
            "ら" to "ra", "り" to "ri", "る" to "ru", "れ" to "re", "ろ" to "ro",
            "わ" to "wa", "を" to "wo", "ゐ" to "wi", "ゑ" to "we",
            "が" to "ga", "ぎ" to "gi", "ぐ" to "gu", "げ" to "ge", "ご" to "go",
            "ざ" to "za", "じ" to "ji", "ず" to "zu", "ぜ" to "ze", "ぞ" to "zo",
            "だ" to "da", "ぢ" to "ji", "づ" to "zu", "で" to "de", "ど" to "do",
            "ば" to "ba", "び" to "bi", "ぶ" to "bu", "べ" to "be", "ぼ" to "bo",
            "ぱ" to "pa", "ぴ" to "pi", "ぷ" to "pu", "ぺ" to "pe", "ぽ" to "po",
            "ゔ" to "vu",
            "ぁ" to "a", "ぃ" to "i", "ぅ" to "u", "ぇ" to "e", "ぉ" to "o",
            "ゃ" to "ya", "ゅ" to "yu", "ょ" to "yo", "ゎ" to "wa",
        )
        for ((kana, romaji) in rows) put(kana, romaji)

        val digraphs = listOf(
            "きゃ" to "kya", "きゅ" to "kyu", "きょ" to "kyo",
            "しゃ" to "sha", "しゅ" to "shu", "しょ" to "sho",
            "ちゃ" to "cha", "ちゅ" to "chu", "ちょ" to "cho",
            "にゃ" to "nya", "にゅ" to "nyu", "にょ" to "nyo",
            "ひゃ" to "hya", "ひゅ" to "hyu", "ひょ" to "hyo",
            "みゃ" to "mya", "みゅ" to "myu", "みょ" to "myo",
            "りゃ" to "rya", "りゅ" to "ryu", "りょ" to "ryo",
            "ぎゃ" to "gya", "ぎゅ" to "gyu", "ぎょ" to "gyo",
            "じゃ" to "ja", "じゅ" to "ju", "じょ" to "jo",
            "びゃ" to "bya", "びゅ" to "byu", "びょ" to "byo",
            "ぴゃ" to "pya", "ぴゅ" to "pyu", "ぴょ" to "pyo",
            "ぢゃ" to "ja", "ぢゅ" to "ju", "ぢょ" to "jo",
            "しぇ" to "she", "ちぇ" to "che", "じぇ" to "je",
            "ふぁ" to "fa", "ふぃ" to "fi", "ふぇ" to "fe", "ふぉ" to "fo",
            "ゔぁ" to "va", "ゔぃ" to "vi", "ゔぇ" to "ve", "ゔぉ" to "vo",
            "てぃ" to "ti", "でぃ" to "di", "とぅ" to "tu", "どぅ" to "du",
            "うぃ" to "wi", "うぇ" to "we", "うぉ" to "wo",
        )
        for ((kana, romaji) in digraphs) put(kana, romaji)
    }

    /* ------------------------------------------------------------------ */
    /* Korean                                                             */
    /* ------------------------------------------------------------------ */

    private val hangulInitials = arrayOf(
        "g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h",
    )
    private val hangulVowels = arrayOf(
        "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo",
        "u", "wo", "we", "wi", "yu", "eu", "ui", "i",
    )
    private val hangulFinals = arrayOf(
        "", "k", "k", "ks", "n", "nj", "nh", "t", "l", "lk", "lm", "lb", "ls", "lt",
        "lp", "lh", "m", "p", "ps", "t", "t", "ng", "t", "t", "k", "t", "p", "h",
    )

    fun romanizeHangul(text: String): String {
        val out = StringBuilder(text.length * 2)
        for (ch in text) {
            val code = ch.code
            if (code in 0xAC00..0xD7A3) {
                val syllable = code - 0xAC00
                val initial = syllable / 588
                val vowel = (syllable % 588) / 28
                val final = syllable % 28
                out.append(hangulInitials[initial])
                out.append(hangulVowels[vowel])
                out.append(hangulFinals[final])
            } else {
                out.append(ch)
            }
        }
        return out.toString()
    }

    /* ------------------------------------------------------------------ */
    /* Chinese                                                            */
    /* ------------------------------------------------------------------ */

    private val pinyinFormat = HanyuPinyinOutputFormat().apply {
        caseType = HanyuPinyinCaseType.LOWERCASE
        toneType = HanyuPinyinToneType.WITHOUT_TONE
        vCharType = HanyuPinyinVCharType.WITH_V
    }

    fun romanizeHan(text: String): String {
        val out = StringBuilder()
        for (ch in text) {
            val syllables = try {
                PinyinHelper.toHanyuPinyinStringArray(ch, pinyinFormat)
            } catch (_: Exception) {
                null
            }
            if (!syllables.isNullOrEmpty()) {
                if (out.isNotEmpty() && !out.last().isWhitespace()) out.append(' ')
                out.append(syllables[0])
            } else {
                out.append(ch)
            }
        }
        return out.toString()
    }

    /* ------------------------------------------------------------------ */
    /* Devanagari (Hindi)                                                 */
    /* ------------------------------------------------------------------ */

    private const val VIRAMA = '\u094D'
    private const val NUKTA = '\u093C'

    /** प ब भ म - anusvara becomes m before these. */
    private val NASAL_M = charArrayOf('\u092A', '\u092C', '\u092D', '\u092E')

    private val DEVANAGARI_VOWELS: Map<Char, String> = mapOf(
        '\u0905' to "a", '\u0906' to "aa", '\u0907' to "i", '\u0908' to "ee",
        '\u0909' to "u", '\u090A' to "oo", '\u090B' to "ri", '\u0960' to "ree",
        '\u090C' to "li", '\u090F' to "e", '\u0910' to "ai", '\u0913' to "o",
        '\u0914' to "au", '\u0911' to "o", '\u090D' to "e", '\u090E' to "e",
        '\u0912' to "o",
    )

    private val DEVANAGARI_MATRAS: Map<Char, String> = mapOf(
        '\u093E' to "aa", '\u093F' to "i", '\u0940' to "ee", '\u0941' to "u",
        '\u0942' to "oo", '\u0943' to "ri", '\u0944' to "ree", '\u0962' to "li",
        '\u0947' to "e", '\u0948' to "ai", '\u094B' to "o", '\u094C' to "au",
        '\u0949' to "o", '\u0945' to "e", '\u0946' to "e", '\u094A' to "o",
    )

    private val DEVANAGARI_CONSONANTS: Map<Char, String> = mapOf(
        '\u0915' to "k", '\u0916' to "kh", '\u0917' to "g", '\u0918' to "gh",
        '\u0919' to "ng", '\u091A' to "ch", '\u091B' to "chh", '\u091C' to "j",
        '\u091D' to "jh", '\u091E' to "ny", '\u091F' to "t", '\u0920' to "th",
        '\u0921' to "d", '\u0922' to "dh", '\u0923' to "n", '\u0924' to "t",
        '\u0925' to "th", '\u0926' to "d", '\u0927' to "dh", '\u0928' to "n",
        '\u092A' to "p", '\u092B' to "ph", '\u092C' to "b", '\u092D' to "bh",
        '\u092E' to "m", '\u092F' to "y", '\u0930' to "r", '\u0932' to "l",
        '\u0933' to "l", '\u0935' to "v", '\u0936' to "sh", '\u0937' to "sh",
        '\u0938' to "s", '\u0939' to "h",
        // precomposed nukta letters
        '\u0958' to "q", '\u0959' to "kh", '\u095A' to "g", '\u095B' to "z",
        '\u095C' to "r", '\u095D' to "rh", '\u095E' to "f", '\u095F' to "y",
    )

    /** base letter + U+093C nukta -> Latin */
    private val DEVANAGARI_NUKTA: Map<Char, String> = mapOf(
        '\u0915' to "q", '\u0916' to "kh", '\u0917' to "g", '\u091C' to "z",
        '\u0921' to "r", '\u0922' to "rh", '\u092B' to "f", '\u092F' to "y",
        '\u0928' to "n", '\u0930' to "r", '\u0932' to "l",
    )

    /** conjuncts spelled the way lyric sites spell them */
    private val DEVANAGARI_CONJUNCTS: Map<String, String> = mapOf(
        "\u0915\u094D\u0937" to "ksh",
        "\u091C\u094D\u091E" to "gy",
        "\u0936\u094D\u0930" to "shr",
    )

    /**
     * Devanagari -> Latin with a lazy inherent vowel.
     *
     * Every consonant owes an "a" until the next character proves otherwise:
     * a matra replaces it, a virama (्) suppresses it, another consonant consumes
     * it. A word-final schwa is dropped the way Hindi speech does, except in
     * one-letter words - so दिल becomes "dil" and राम becomes "raam".
     */
    fun romanizeDevanagari(text: String): String {
        val out = StringBuilder(text.length * 2)
        val word = StringBuilder()
        var pendingSchwa = false

        fun keepSchwa() {
            if (pendingSchwa) {
                word.append('a')
                pendingSchwa = false
            }
        }

        fun flushWord() {
            if (pendingSchwa && word.length < 2) word.append('a')
            pendingSchwa = false
            if (word.isNotEmpty()) {
                out.append(word)
                word.setLength(0)
            }
        }

        var i = 0
        while (i < text.length) {
            val ch = text[i]
            val next = text.getOrNull(i + 1)

            if (next == NUKTA) {
                val replacement = DEVANAGARI_NUKTA[ch]
                if (replacement != null) {
                    keepSchwa()
                    word.append(replacement)
                    pendingSchwa = true
                    i += 2
                    continue
                }
            }

            if (i + 2 < text.length) {
                val conjunct = DEVANAGARI_CONJUNCTS[text.substring(i, i + 3)]
                if (conjunct != null) {
                    keepSchwa()
                    word.append(conjunct)
                    pendingSchwa = true
                    i += 3
                    continue
                }
            }

            val matra = DEVANAGARI_MATRAS[ch]
            val consonant = DEVANAGARI_CONSONANTS[ch]
            val vowel = DEVANAGARI_VOWELS[ch]

            when {
                ch == VIRAMA -> {
                    pendingSchwa = false
                    i++
                }

                matra != null -> {
                    pendingSchwa = false
                    word.append(matra)
                    i++
                }

                consonant != null -> {
                    keepSchwa()
                    word.append(consonant)
                    pendingSchwa = true
                    i++
                }

                vowel != null -> {
                    keepSchwa()
                    word.append(vowel)
                    pendingSchwa = false
                    i++
                }

                ch == '\u0902' -> { // anusvara
                    keepSchwa()
                    word.append(if (next != null && next in NASAL_M) 'm' else 'n')
                    i++
                }

                ch == '\u0901' -> { // chandrabindu
                    keepSchwa()
                    word.append('n')
                    i++
                }

                ch == '\u0903' -> { // visarga
                    keepSchwa()
                    word.append('h')
                    i++
                }

                ch == '\u093D' -> i++ // avagraha

                ch in '\u0966'..'\u096F' -> { // ०-९
                    keepSchwa()
                    word.append('0' + (ch - '\u0966'))
                    i++
                }

                else -> {
                    flushWord()
                    out.append(ch)
                    i++
                }
            }
        }

        flushWord()
        return out.toString()
    }

    /* ------------------------------------------------------------------ */
    /* Arabic / Urdu                                                      */
    /* ------------------------------------------------------------------ */

    private val ARABIC_LETTERS: Map<Char, String> = mapOf(
        '\u0621' to "", '\u0622' to "aa", '\u0623' to "a", '\u0624' to "o",
        '\u0625' to "i", '\u0626' to "e", '\u0627' to "a", '\u0628' to "b",
        '\u0629' to "h", '\u062A' to "t", '\u062B' to "s", '\u062C' to "j",
        '\u062D' to "h", '\u062E' to "kh", '\u062F' to "d", '\u0630' to "z",
        '\u0631' to "r", '\u0632' to "z", '\u0633' to "s", '\u0634' to "sh",
        '\u0635' to "s", '\u0636' to "z", '\u0637' to "t", '\u0638' to "z",
        '\u0639' to "", '\u063A' to "gh", '\u0641' to "f", '\u0642' to "q",
        '\u0643' to "k", '\u0644' to "l", '\u0645' to "m", '\u0646' to "n",
        '\u0647' to "h", '\u0648' to "o", '\u0649' to "a", '\u064A' to "y",
        // Urdu extras
        '\u0679' to "t", '\u067A' to "t", '\u067B' to "p", '\u067E' to "p",
        '\u0680' to "b", '\u0681' to "j", '\u0683' to "ng", '\u0684' to "g",
        '\u0686' to "ch", '\u0687' to "ch", '\u0688' to "d", '\u0689' to "d",
        '\u068A' to "d", '\u068B' to "d", '\u068C' to "d", '\u068D' to "d",
        '\u068E' to "d", '\u068F' to "d", '\u0691' to "r", '\u0692' to "r",
        '\u0693' to "r", '\u0694' to "r", '\u0695' to "rh", '\u0696' to "r",
        '\u0697' to "r", '\u0698' to "zh", '\u0699' to "r", '\u069A' to "s",
        '\u06A9' to "k", '\u06AA' to "k", '\u06AB' to "g", '\u06AD' to "ng",
        '\u06AF' to "g", '\u06B0' to "g", '\u06B1' to "ng", '\u06B2' to "g",
        '\u06B3' to "g", '\u06B4' to "g", '\u06B5' to "l", '\u06B6' to "l",
        '\u06BA' to "n", '\u06BB' to "n", '\u06BC' to "n", '\u06BE' to "h",
        '\u06C0' to "h", '\u06C1' to "h", '\u06C2' to "h", '\u06C3' to "h",
        '\u06C4' to "o", '\u06C5' to "o", '\u06C6' to "o", '\u06C7' to "u",
        '\u06C8' to "u", '\u06C9' to "u", '\u06CB' to "o", '\u06CC' to "i",
        '\u06CD' to "e", '\u06CE' to "i", '\u06D0' to "e", '\u06D1' to "i",
        '\u06D2' to "e", '\u06D3' to "e", '\u06D4' to ".", '\u06D5' to "a",
    )

    private val ARABIC_MARKS: Map<Char, String> = mapOf(
        '\u064B' to "an", '\u064C' to "un", '\u064D' to "in",
        '\u064E' to "a", '\u064F' to "u", '\u0650' to "i",
        '\u0651' to "", '\u0652' to "", '\u0653' to "",
        '\u0654' to "", '\u0655' to "", '\u0670' to "aa",
        '\u0640' to "",
    )

    /**
     * Perso-Arabic -> Latin. Arabic script does not write short vowels, so the
     * output is the consonant skeleton plus whatever vowel marks the text
     * carries (دِل -> dil, but محبت -> mhbt without harakat).
     */
    fun romanizeArabic(text: String): String {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFKC)
        val out = StringBuilder(normalized.length * 2)

        for (ch in normalized) {
            when {
                ARABIC_MARKS[ch] != null -> out.append(ARABIC_MARKS.getValue(ch))
                ARABIC_LETTERS[ch] != null -> out.append(ARABIC_LETTERS.getValue(ch))
                ch in '\u0660'..'\u0669' -> out.append('0' + (ch - '\u0660'))
                ch in '\u06F0'..'\u06F9' -> out.append('0' + (ch - '\u06F0'))
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    /* ------------------------------------------------------------------ */
    /* Greek                                                              */
    /* ------------------------------------------------------------------ */

    private val GREEK_LETTERS: Map<Char, String> = mapOf(
        '\u03B1' to "a", '\u03B2' to "v", '\u03B3' to "g", '\u03B4' to "d",
        '\u03B5' to "e", '\u03B6' to "z", '\u03B7' to "i", '\u03B8' to "th",
        '\u03B9' to "i", '\u03BA' to "k", '\u03BB' to "l", '\u03BC' to "m",
        '\u03BD' to "n", '\u03BE' to "x", '\u03BF' to "o", '\u03C0' to "p",
        '\u03C1' to "r", '\u03C3' to "s", '\u03C2' to "s", '\u03C4' to "t",
        '\u03C5' to "y", '\u03C6' to "f", '\u03C7' to "ch", '\u03C8' to "ps",
        '\u03C9' to "o",
    )

    private val GREEK_DIGRAPHS: Map<String, String> = mapOf(
        "\u03B1\u03B9" to "ai", "\u03B5\u03B9" to "ei", "\u03BF\u03B9" to "oi",
        "\u03BF\u03C5" to "ou", "\u03B1\u03C5" to "av", "\u03B5\u03C5" to "ev",
        "\u03B3\u03B3" to "ng", "\u03B3\u03BA" to "gk", "\u03BC\u03C0" to "b",
        "\u03BD\u03C4" to "d", "\u03C4\u03C3" to "ts", "\u03C4\u03B6" to "tz",
    )

    fun romanizeGreek(text: String): String {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("[\\u0300-\\u036f]"), "")
        val out = StringBuilder(normalized.length * 2)
        var i = 0
        while (i < normalized.length) {
            if (i + 1 < normalized.length) {
                val pair = normalized.substring(i, i + 2).lowercase()
                val digraph = GREEK_DIGRAPHS[pair]
                if (digraph != null) {
                    out.append(digraph)
                    i += 2
                    continue
                }
            }
            val ch = normalized[i].lowercaseChar()
            val letter = GREEK_LETTERS[ch]
            if (letter != null) out.append(letter) else out.append(normalized[i])
            i++
        }
        return out.toString()
    }

    /* ------------------------------------------------------------------ */
    /* Universal fallback                                                 */
    /* ------------------------------------------------------------------ */

    private const val CYRILLIC = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдеёжзийклмнопрстуфхцчшщъыьэюя"
    private val CYRILLIC_LATIN = listOf(
        "A", "B", "V", "G", "D", "E", "Yo", "Zh", "Z", "I", "Y", "K", "L", "M", "N", "O",
        "P", "R", "S", "T", "U", "F", "Kh", "Ts", "Ch", "Sh", "Shch", "", "Y", "", "E", "Yu", "Ya",
        "a", "b", "v", "g", "d", "e", "yo", "zh", "z", "i", "y", "k", "l", "m", "n", "o",
        "p", "r", "s", "t", "u", "f", "kh", "ts", "ch", "sh", "shch", "", "y", "", "e", "yu", "ya",
    )

    /**
     * Last-resort transliteration for scripts without a hand-written table
     * (Thai, Hebrew, Armenian, Georgian, ...).
     *
     * Uses the ICU data bundled in Android itself, so there is no extra library
     * and no APK growth. Returns null when ICU is unavailable (plain JVM unit
     * tests) or when it produced nothing new.
     */
    private fun universalTransliterate(text: String): String? {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return null
        return try {
            val transliterator = android.icu.text.Transliterator.getInstance("Any-Latin; Latin-ASCII")
            val result = transliterator.transliterate(text)
            if (result == text) null else result
        } catch (_: Throwable) {
            null
        }
    }

    fun stripAccents(text: String): String {
        val mapped = buildString(text.length) {
            for (ch in text) {
                val index = CYRILLIC.indexOf(ch)
                if (index >= 0) append(CYRILLIC_LATIN[index]) else append(ch)
            }
        }
        return Normalizer.normalize(mapped, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
    }
}
