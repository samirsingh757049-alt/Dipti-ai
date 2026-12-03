package com.example.command

import com.example.voice.VoiceRecognitionManager
import java.util.Locale

class CommandEngine {

    fun parse(rawInput: String): CommandIntent {
        val cleaned = VoiceRecognitionManager.stripWakeWordPrefix(rawInput).trim()
        if (cleaned.isEmpty()) {
            return CommandIntent.GeneralAiQuery(rawInput.trim())
        }
        val lower = cleaned.lowercase(Locale.ROOT)

        // 1. Flashlight control (English, Odia, Roman Mundari)
        if (containsAny(lower, "flashlight", "torch", "flash light", "ଟର୍ଚ୍ଚ", "ଫ୍ଲାସଲାଇଟ୍", "bati")) {
            val turnOff = containsAny(lower, "off", "stop", "disable", "close", "ବନ୍ଦ", "band")
            val turnOn = containsAny(lower, "on", "start", "enable", "open", "ଚାଲୁ", "ଅନ୍", "chalu")
            if (turnOff || turnOn) {
                return CommandIntent.Flashlight(turnOn = !turnOff)
            }
        }

        // 2. Volume control
        if (containsAny(lower, "volume", "sound", "ଭଲ୍ୟୁମ୍", "ଆୱାଜ", "awaj") ||
            lower == "mute" || lower == "unmute"
        ) {
            return when {
                containsAny(lower, "unmute", "ଅନମ୍ୟୁଟ୍") -> CommandIntent.Volume(VolumeAction.UNMUTE)
                containsAny(lower, "mute", "silent", "quiet", "ମ୍ୟୁଟ୍", "ଚୁପ୍", "band") ->
                    CommandIntent.Volume(VolumeAction.MUTE)
                containsAny(lower, "decrease", "lower", "down", "reduce", "less", "କମ୍", "କମାଅ", "kam") ->
                    CommandIntent.Volume(VolumeAction.DECREASE)
                containsAny(lower, "increase", "raise", "up", "higher", "louder", "more", "ବଢାଅ", "ବେଶୀ", "badhao") ->
                    CommandIntent.Volume(VolumeAction.INCREASE)
                else -> CommandIntent.Volume(VolumeAction.INCREASE)
            }
        }

        // 3. Camera commands
        if (containsAny(lower, "take a photo", "take photo", "click a photo", "capture photo", "snap photo", "ଫଟୋ ଉଠାଅ", "photo uthao")) {
            return CommandIntent.OpenCamera(CameraLaunchMode.AUTO_CAPTURE_BACK)
        }
        if (containsAny(lower, "front camera", "selfie camera", "selfie", "ସେଲଫି", "ଆଗ କ୍ୟାମେରା")) {
            return CommandIntent.OpenCamera(CameraLaunchMode.FRONT)
        }
        if (containsAny(lower, "back camera", "rear camera", "ପଛ କ୍ୟାମେରା")) {
            return CommandIntent.OpenCamera(CameraLaunchMode.BACK)
        }
        if (lower == "open camera" || lower == "camera" || lower.contains("କ୍ୟାମେରା ଖୋଲ")) {
            return CommandIntent.OpenCamera(CameraLaunchMode.BACK)
        }

        // 4. Wi-Fi and Bluetooth panels
        if (containsAny(lower, "wi-fi", "wifi", "wi fi", "ୱାଇଫାଇ") &&
            containsAny(lower, "open", "turn", "toggle", "settings", "panel", "on", "off", "connect", "ଖୋଲ", "ସେଟିଂସ୍")
        ) {
            return CommandIntent.OpenWifiSettings
        }
        if (containsAny(lower, "bluetooth", "ବ୍ଲୁଟୁଥ୍") &&
            containsAny(lower, "open", "turn", "toggle", "settings", "panel", "on", "off", "connect", "ଖୋଲ", "ସେଟିଂସ୍")
        ) {
            return CommandIntent.OpenBluetoothSettings
        }

        // 5. Phone Calls (with contact extraction)
        val callRegex = Regex(
            "^(?:please\\s+)?(?:call|phone|dial|ring|make a call to|କଲ୍ କର|ଫୋନ୍ କର)\\s+(.+)$",
            RegexOption.IGNORE_CASE
        )
        callRegex.find(cleaned)?.let { match ->
            val target = match.groupValues[1].trim().trimEnd('.', '?', '!')
            if (target.isNotBlank()) {
                return CommandIntent.MakeCall(target)
            }
        }
        if (cleaned.endsWith("କଲ୍ କର") || cleaned.endsWith("ଫୋନ୍ କର") || lower.endsWith("ko call")) {
            val target = cleaned
                .replace("କଲ୍ କର", "")
                .replace("ଫୋନ୍ କର", "")
                .replace("କୁ", "")
                .replace("ko call", "", ignoreCase = true)
                .trim()
            if (target.isNotBlank()) {
                return CommandIntent.MakeCall(target)
            }
        }

        // 6. Open Apps
        val openAppRegex = Regex(
            "^(?:please\\s+)?(?:open|launch|start|run)\\s+(.+)$",
            RegexOption.IGNORE_CASE
        )
        openAppRegex.find(cleaned)?.let { match ->
            val appName = match.groupValues[1].trim().trimEnd('.', '?', '!')
            if (appName.equals("camera", ignoreCase = true)) {
                return CommandIntent.OpenCamera(CameraLaunchMode.BACK)
            }
            if (appName.isNotBlank()) {
                return CommandIntent.OpenApp(appName)
            }
        }
        if (cleaned.contains("ଖୋଲ") || lower.endsWith("kholao") || lower.endsWith("kholo")) {
            val appName = cleaned
                .replace("ଖୋଲ", "")
                .replace("kholao", "", ignoreCase = true)
                .replace("kholo", "", ignoreCase = true)
                .trim()
            if (appName.isNotBlank()) {
                return CommandIntent.OpenApp(appName)
            }
        }

        // 7. Weather integration
        if (containsAny(lower, "weather", "temperature", "forecast", "rain today", "ପାଣିପାଗ", "ମୌସୁମୀ", "mausam")) {
            val city = extractWeatherCity(cleaned)
            return CommandIntent.Weather(city)
        }

        // 8. Explicit Internet Search
        val searchRegex = Regex(
            "^(?:search|search internet for|search web for|search for|google|look up|find online)\\s+(.+)$",
            RegexOption.IGNORE_CASE
        )
        searchRegex.find(cleaned)?.let { match ->
            val q = match.groupValues[1].trim().trimEnd('.', '?', '!')
            if (q.isNotBlank()) {
                return CommandIntent.WebSearch(q)
            }
        }

        // 9. Battery status
        if (containsAny(lower, "battery", "charge level", "ବ୍ୟାଟେରୀ")) {
            return CommandIntent.BatteryStatus
        }

        // 10. Direct math expression
        val strippedMath = lower
            .replace("calculate", "")
            .replace("what is", "")
            .replace("plus", "+")
            .replace("minus", "-")
            .replace("times", "*")
            .replace("multiplied by", "*")
            .replace("divided by", "/")
            .replace("?", "")
            .trim()
        if (strippedMath.any { it in charArrayOf('+', '-', '*', '/', '^', '%') } &&
            Regex("^[0-9.\\s+\\-*/^()%]+$").matches(strippedMath)
        ) {
            return CommandIntent.Calculate(cleaned)
        }

        // 11. Time and Date
        if (containsAny(lower, "what time", "current time", "what is the date", "today's date", "ସମୟ କେତେ", "ଆଜି ତାରିଖ")) {
            return CommandIntent.TimeAndDate
        }

        return CommandIntent.GeneralAiQuery(cleaned)
    }

    private fun extractWeatherCity(input: String): String? {
        val inMatch = Regex("\\b(?:in|for|at|of)\\s+([A-Za-z][A-Za-z\\s]{1,30})$", RegexOption.IGNORE_CASE)
            .find(input.trimEnd('?', '.', '!'))
        val candidate = inMatch?.groupValues?.getOrNull(1)?.trim()
        if (!candidate.isNullOrBlank() &&
            !candidate.equals("today", true) &&
            !candidate.equals("now", true) &&
            !candidate.equals("my area", true)
        ) {
            return candidate
        }
        return null
    }

    private fun containsAny(text: String, vararg needles: String): Boolean =
        needles.any { text.contains(it) }
}
