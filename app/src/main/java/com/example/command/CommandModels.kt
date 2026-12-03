package com.example.command

enum class VolumeAction {
    INCREASE,
    DECREASE,
    MUTE,
    UNMUTE
}

enum class CameraLaunchMode {
    BACK,
    FRONT,
    AUTO_CAPTURE_BACK
}

sealed interface CommandIntent {
    data class OpenApp(val appName: String) : CommandIntent
    data class MakeCall(val contactQuery: String) : CommandIntent
    data class OpenCamera(val mode: CameraLaunchMode) : CommandIntent
    data class Flashlight(val turnOn: Boolean) : CommandIntent
    data class Volume(val action: VolumeAction) : CommandIntent
    data object OpenWifiSettings : CommandIntent
    data object OpenBluetoothSettings : CommandIntent
    data class Weather(val cityQuery: String?) : CommandIntent
    data class WebSearch(val searchQuery: String) : CommandIntent
    data class Calculate(val expression: String) : CommandIntent
    data object TimeAndDate : CommandIntent
    data object BatteryStatus : CommandIntent
    data class GeneralAiQuery(val prompt: String) : CommandIntent
}
