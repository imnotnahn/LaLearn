package com.example.learning.domain

import java.text.Normalizer

object InputConverters {
    private val toneVowels = mapOf(
        'a' to "āáǎà",
        'e' to "ēéěè",
        'i' to "īíǐì",
        'o' to "ōóǒò",
        'u' to "ūúǔù",
        'ü' to "ǖǘǚǜ",
        'v' to "ǖǘǚǜ",
    )

    fun numericPinyinToMarked(input: String): String {
        val regex = Regex("([a-zA-ZüÜ]+)([1-5])")
        return regex.replace(input) { m ->
            val raw = m.groupValues[1].replace("v", "ü").replace("V", "Ü")
            val tone = m.groupValues[2].toInt()
            if (tone == 5) raw else applyTone(raw, tone)
        }
    }

    private fun applyTone(syllable: String, tone: Int): String {
        val lower = syllable.lowercase()
        val idx = when {
            lower.contains('a') -> lower.indexOf('a')
            lower.contains('e') -> lower.indexOf('e')
            lower.contains("ou") -> lower.indexOf('o')
            else -> lower.indexOfLast { it in "iouü" }
        }
        if (idx < 0) return syllable
        val ch = lower[idx]
        val marked = toneVowels[ch]?.getOrNull(tone - 1) ?: return syllable
        val outChar = if (syllable[idx].isUpperCase()) marked.uppercaseChar() else marked
        return syllable.substring(0, idx) + outChar + syllable.substring(idx + 1)
    }

    fun extractPinyinTones(spacedPinyin: String): List<Pair<String, Int>> {
        val tone1 = "āēīōūǖĀĒĪŌŪ"
        val tone2 = "áéíóúǘÁÉÍÓÚ"
        val tone3 = "ǎěǐǒǔǚǍĚǏǑǓ"
        val tone4 = "àèìòùǜÀÈÌÒÙ"
        return spacedPinyin.trim().split(Regex("\\s+"))
            .filter { it.isNotBlank() && it.lowercase() != "r" }
            .map { syl ->
                val tone = when {
                    syl.any { it in tone1 } -> 1
                    syl.any { it in tone2 } -> 2
                    syl.any { it in tone3 } -> 3
                    syl.any { it in tone4 } -> 4
                    else -> 5
                }
                val base = stripDiacritics(syl).lowercase()
                base to tone
            }
    }

    fun stripDiacritics(s: String): String {
        val nfd = Normalizer.normalize(s.replace('ü', 'v'), Normalizer.Form.NFD)
        return nfd.replace(Regex("\\p{Mn}+"), "").replace("'", "").replace(" ", "").lowercase()
    }

    private val romajiMap = linkedMapOf(
        "kya" to "きゃ", "kyu" to "きゅ", "kyo" to "きょ",
        "sha" to "しゃ", "shu" to "しゅ", "sho" to "しょ", "sya" to "しゃ", "syu" to "しゅ", "syo" to "しょ",
        "cha" to "ちゃ", "chu" to "ちゅ", "cho" to "ちょ", "tya" to "ちゃ", "tyu" to "ちゅ", "tyo" to "ちょ",
        "nya" to "にゃ", "nyu" to "にゅ", "nyo" to "にょ",
        "hya" to "ひゃ", "hyu" to "ひゅ", "hyo" to "ひょ",
        "mya" to "みゃ", "myu" to "みゅ", "myo" to "みょ",
        "rya" to "りゃ", "ryu" to "りゅ", "ryo" to "りょ",
        "gya" to "ぎゃ", "gyu" to "ぎゅ", "gyo" to "ぎょ",
        "ja" to "じゃ", "ju" to "じゅ", "jo" to "じょ", "jya" to "じゃ", "jyu" to "じゅ", "jyo" to "じょ",
        "bya" to "びゃ", "byu" to "びゅ", "byo" to "びょ",
        "pya" to "ぴゃ", "pyu" to "ぴゅ", "pyo" to "ぴょ",
        "shi" to "し", "chi" to "ち", "tsu" to "つ", "fu" to "ふ",
        "ka" to "か", "ki" to "き", "ku" to "く", "ke" to "け", "ko" to "こ",
        "sa" to "さ", "si" to "し", "su" to "す", "se" to "せ", "so" to "そ",
        "ta" to "た", "ti" to "ち", "tu" to "つ", "te" to "て", "to" to "と",
        "na" to "な", "ni" to "に", "nu" to "ぬ", "ne" to "ね", "no" to "の",
        "ha" to "は", "hi" to "ひ", "hu" to "ふ", "he" to "へ", "ho" to "ほ",
        "ma" to "ま", "mi" to "み", "mu" to "む", "me" to "め", "mo" to "も",
        "ya" to "や", "yu" to "ゆ", "yo" to "よ",
        "ra" to "ら", "ri" to "り", "ru" to "る", "re" to "れ", "ro" to "ろ",
        "wa" to "わ", "wo" to "を", "nn" to "ん",
        "ga" to "が", "gi" to "ぎ", "gu" to "ぐ", "ge" to "げ", "go" to "ご",
        "za" to "ざ", "ji" to "じ", "zi" to "じ", "zu" to "ず", "ze" to "ぜ", "zo" to "ぞ",
        "da" to "だ", "di" to "ぢ", "du" to "づ", "de" to "で", "do" to "ど",
        "ba" to "ば", "bi" to "び", "bu" to "ぶ", "be" to "べ", "bo" to "ぼ",
        "pa" to "ぱ", "pi" to "ぴ", "pu" to "ぷ", "pe" to "ぺ", "po" to "ぽ",
        "a" to "あ", "i" to "い", "u" to "う", "e" to "え", "o" to "お",
    )

    fun romajiToHiragana(input: String): String {
        val s = input.lowercase()
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (i + 1 < s.length && c == s[i + 1] && c in "bcdfghjklmpqrstvwxyz" && c != 'n') {
                sb.append('っ')
                i += 1
                continue
            }
            if (c == 'n' && i + 1 < s.length && s[i + 1] !in "aiueoyn") {
                sb.append('ん')
                i += if (s[i + 1] == '\'') 2 else 1
                continue
            }
            var matched = false
            for (len in 3 downTo 1) {
                if (i + len <= s.length) {
                    val sub = s.substring(i, i + len)
                    val kana = romajiMap[sub]
                    if (kana != null) {
                        sb.append(kana)
                        i += len
                        matched = true
                        break
                    }
                }
            }
            if (!matched) {
                sb.append(c)
                i += 1
            }
        }
        return sb.toString()
    }

    fun katakanaToHiragana(s: String): String = buildString(s.length) {
        for (c in s) {
            append(if (c in '\u30A1'..'\u30F6') (c.code - 0x60).toChar() else c)
        }
    }
}
