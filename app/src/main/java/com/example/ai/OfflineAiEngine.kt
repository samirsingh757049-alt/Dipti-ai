package com.example.ai

import com.example.data.AssistantLanguage
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow
import kotlin.math.sqrt

data class OfflineResponse(
    val text: String,
    val badge: String
)

class OfflineAiEngine(
    private val modelManager: OfflineModelManager
) {

    private data class PhraseEntry(
        val english: String,
        val odia: String,
        val mundariRoman: String
    )

    private val lexicon = listOf(
        PhraseEntry("hello", "ନମସ୍କାର (Namaskar)", "Johar"),
        PhraseEntry("good morning", "ଶୁଭ ସକାଳ (Shubha Sakala)", "Seta johaar"),
        PhraseEntry("good night", "ଶୁଭ ରାତ୍ରି (Shubha Ratri)", "Nida bugite gitij me"),
        PhraseEntry("how are you", "ଆପଣ କେମିତି ଅଛନ୍ତି?", "Aam chika leka menam?"),
        PhraseEntry("i am fine", "ମୁଁ ଭଲ ଅଛି।", "Aing bugige menaing."),
        PhraseEntry("thank you", "ଧନ୍ୟବାଦ (Dhanyabad)", "Johar / Sagen dhanyabad"),
        PhraseEntry("water", "ପାଣି (Pani)", "Da"),
        PhraseEntry("food", "ଖାଦ୍ୟ / ଭାତ (Khadya / Bhata)", "Mandi"),
        PhraseEntry("mother", "ମାଆ (Maa)", "Enga"),
        PhraseEntry("father", "ବାପା (Bapa)", "Apu"),
        PhraseEntry("house", "ଘର (Ghara)", "Ora"),
        PhraseEntry("friend", "ସାଙ୍ଗ (Sanga)", "Gati"),
        PhraseEntry("what is your name", "ଆପଣଙ୍କ ନାମ କଣ?", "Ama nutum chika?"),
        PhraseEntry("help", "ସାହାଯ୍ୟ (Sahajya)", "Denga"),
        PhraseEntry("yes", "ହଁ (Haan)", "He"),
        PhraseEntry("no", "ନା (Na)", "Ka")
    )

    suspend fun answerOffline(
        query: String,
        language: AssistantLanguage
    ): OfflineResponse {
        val lower = query.lowercase(Locale.ROOT).trim()

        // 1. Math calculation check
        evaluateMathExpression(lower)?.let { result ->
            val formatted = formatNumber(result)
            val reply = when (language) {
                AssistantLanguage.ODIA -> "ଅଫଲାଇନ୍ ଗଣନା ଉତ୍ତର: $formatted"
                AssistantLanguage.MUNDARI -> "Offline hisab ra uttar: $formatted"
                AssistantLanguage.ENGLISH -> "Offline calculation result: $formatted"
            }
            return OfflineResponse(reply, "Offline Calc")
        }

        // 2. Greetings / Identity
        if (lower.matches(Regex(".*\\b(hello|hi|hey|namaskar|johar|namaste|good morning|good evening)\\b.*")) ||
            lower.contains("ନମସ୍କାର")
        ) {
            val reply = when (language) {
                AssistantLanguage.ODIA -> "ନମସ୍କାର! ମୁଁ ଦୀପ୍ତି ଏଆଇ (ଅଫଲାଇନ୍ ମୋଡ୍)। ମୁଁ ଆପ୍ ଖୋଲିବା, ଫ୍ଲାସଲାଇଟ୍, ଭଲ୍ୟୁମ୍, କ୍ୟାମେରା, କଲ୍ ଏବଂ ଗଣନାରେ ସାହାଯ୍ୟ କରିପାରିବି।"
                AssistantLanguage.MUNDARI -> "Johar! Aing Dipti AI (Offline mode). Aing app kholao, flashlight, volume, camera, call ar hisab re denga darima."
                AssistantLanguage.ENGLISH -> "Hello! I am Dipti AI running in Offline Mode. I can open apps, control flashlight and volume, launch the camera, help with calls, calculate math, and translate core Odia and Mundari phrases."
            }
            return OfflineResponse(reply, "Offline Assistant")
        }

        // 3. Offline phrase translation lookup
        if (lower.contains("translate") || lower.contains("meaning") || lower.contains("how to say") ||
            lower.contains("ଅନୁବାଦ") || lower.contains("ଅର୍ଥ")
        ) {
            val matched = lexicon.firstOrNull { entry ->
                lower.contains(entry.english) ||
                    lower.contains(entry.mundariRoman.lowercase(Locale.ROOT)) ||
                    lower.contains(entry.odia.substringBefore(" (").lowercase(Locale.ROOT))
            }
            if (matched != null) {
                val reply = "English: ${matched.english.replaceFirstChar { it.uppercase() }}\n" +
                    "Odia: ${matched.odia}\n" +
                    "Mundari (Roman): ${matched.mundariRoman}"
                return OfflineResponse(reply, "Offline Lexicon")
            }
        }

        // 4. Time / Date check
        if (lower.contains("time") || lower.contains("date") || lower.contains("ସମୟ") ||
            lower.contains("ତାରିଖ") || lower.contains("samay") || lower.contains("din")
        ) {
            return OfflineResponse(formatCurrentDateTime(language), "Offline Clock")
        }

        // 5. Search downloaded local knowledge pack if installed
        val downloaded = modelManager.loadDownloadedEntries()
        if (downloaded.isNotEmpty()) {
            val hit = downloaded.firstOrNull { entry ->
                entry.keywords.any { kw -> kw.length >= 2 && lower.contains(kw) } ||
                    lower.contains(entry.topic.lowercase(Locale.ROOT))
            }
            if (hit != null) {
                val header = when (language) {
                    AssistantLanguage.ODIA -> "ଅଫଲାଇନ୍ ଜ୍ଞାନ ପ୍ୟାକ୍ (${hit.topic}):\n"
                    AssistantLanguage.MUNDARI -> "Offline pack khon (${hit.topic}):\n"
                    AssistantLanguage.ENGLISH -> "From downloaded offline pack (${hit.topic}):\n"
                }
                return OfflineResponse(header + hit.summary, "Offline Pack")
            }
        }

        // 6. Honest disclosure when open-ended AI needs Online mode
        val packHint = if (modelManager.isPackInstalled()) {
            ""
        } else {
            when (language) {
                AssistantLanguage.ODIA -> " ଆପଣ ସେଟିଂସ୍ ରୁ ଅଫଲାଇନ୍ ଜ୍ଞାନ ପ୍ୟାକ୍ ଡାଉନଲୋଡ୍ କରିପାରିବେ।"
                AssistantLanguage.MUNDARI -> " Aam Settings khon offline knowledge pack download darima."
                AssistantLanguage.ENGLISH -> " You can also download the Offline Knowledge Pack in Settings."
            }
        }

        val honestFallback = when (language) {
            AssistantLanguage.ODIA -> "ମୁଁ ବର୍ତ୍ତମାନ ଅଫଲାଇନ୍ ମୋଡ୍ ରେ ଅଛି, ତେଣୁ ଏହି ସାଧାରଣ ପ୍ରଶ୍ନ ପାଇଁ ଅନ୍-ଲାଇନ୍ ଏଆଇ ଆବଶ୍ୟକ। ଅଫଲାଇନ୍ ରେ ଆପଣ ଆପ୍ ଖୋଲିବା, ଫ୍ଲାସଲାଇଟ୍, ଭଲ୍ୟୁମ୍, କ୍ୟାମେରା, କଲ୍, ସମୟ କିମ୍ବା ଗଣନା ଚେଷ୍ଟା କରିପାରିବେ।$packHint"
            AssistantLanguage.MUNDARI -> "Nita aing Offline mode re menaing, ena mente ne kuli ra uttar lagid Online AI darkar. Offline re aam app kholao, flashlight, volume, camera, call, samay ar hisab rika darima.$packHint"
            AssistantLanguage.ENGLISH -> "I am currently in Offline Mode, so answering open-ended questions requires Online AI. Offline, I can still run phone commands (open apps, calls, camera, flashlight, volume, Wi-Fi/Bluetooth), math calculations, time/date, and core Odia/Mundari phrases.$packHint"
        }
        return OfflineResponse(honestFallback, "Offline Notice")
    }

    fun formatCurrentDateTime(language: AssistantLanguage): String {
        val now = Date()
        val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val date = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(now)
        return when (language) {
            AssistantLanguage.ODIA -> "ବର୍ତ୍ତମାନ ସମୟ: $time • ତାରିଖ: $date"
            AssistantLanguage.MUNDARI -> "Nita samay: $time • Tarikh: $date"
            AssistantLanguage.ENGLISH -> "Current time is $time on $date."
        }
    }

    fun evaluateMathExpression(input: String): Double? {
        val normalized = input
            .replace("calculate", "", ignoreCase = true)
            .replace("compute", "", ignoreCase = true)
            .replace("what is", "", ignoreCase = true)
            .replace("plus", "+", ignoreCase = true)
            .replace("minus", "-", ignoreCase = true)
            .replace("multiplied by", "*", ignoreCase = true)
            .replace("times", "*", ignoreCase = true)
            .replace("divided by", "/", ignoreCase = true)
            .replace("x", "*", ignoreCase = true)
            .replace("×", "*")
            .replace("÷", "/")
            .replace("?", "")
            .trim()

        val mathRegex = Regex("^[0-9.\\s+\\-*/^()%]+$")
        val hasOperator = normalized.any { it in charArrayOf('+', '-', '*', '/', '^', '%') }
        if (!hasOperator || !mathRegex.matches(normalized)) {
            val sqrtMatch = Regex("sqrt\\s*\\(?\\s*([0-9]+(?:\\.[0-9]+)?)\\s*\\)?").find(input.lowercase(Locale.ROOT))
            if (sqrtMatch != null) {
                val value = sqrtMatch.groupValues[1].toDoubleOrNull() ?: return null
                return if (value >= 0) sqrt(value) else null
            }
            return null
        }

        return try {
            ExpressionParser(normalized).parse()
        } catch (_: Exception) {
            null
        }
    }

    private fun formatNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Undefined"
        return DecimalFormat("#.####").format(value)
    }

    private class ExpressionParser(private val str: String) {
        private var pos = -1
        private var ch = 0

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < str.length) throw IllegalArgumentException("Unexpected char: ${ch.toChar()}")
            return x
        }

        private fun nextChar() {
            pos++
            ch = if (pos < str.length) str[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+'.code) -> x + parseTerm()
                    eat('-'.code) -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*'.code) -> x * parseFactor()
                    eat('/'.code) -> {
                        val denom = parseFactor()
                        if (denom == 0.0) throw ArithmeticException("Division by zero")
                        x / denom
                    }
                    eat('%'.code) -> x % parseFactor()
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()
            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = str.substring(startPos, pos).toDouble()
            } else {
                throw IllegalArgumentException("Unexpected char: ${ch.toChar()}")
            }
            if (eat('^'.code)) x = x.pow(parseFactor())
            return x
        }
    }
}
