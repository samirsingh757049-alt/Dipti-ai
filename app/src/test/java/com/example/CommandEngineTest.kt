package com.example

import com.example.command.CameraLaunchMode
import com.example.command.CommandEngine
import com.example.command.CommandIntent
import com.example.command.VolumeAction
import com.example.data.WakeWordSensitivity
import com.example.voice.VoiceRecognitionManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandEngineTest {

    private val engine = CommandEngine()

    @Test
    fun parsesWakeWordPrefixedAppLaunch() {
        val intent = engine.parse("Hey Dipti, open WhatsApp.")
        assertEquals(CommandIntent.OpenApp("WhatsApp"), intent)
    }

    @Test
    fun parsesCallCommandWithContactName() {
        assertEquals(CommandIntent.MakeCall("Mother"), engine.parse("Call Mother."))
        assertEquals(CommandIntent.MakeCall("Samir"), engine.parse("Hey Dipti call Samir"))
    }

    @Test
    fun parsesCameraCommands() {
        assertEquals(
            CommandIntent.OpenCamera(CameraLaunchMode.AUTO_CAPTURE_BACK),
            engine.parse("Hey Dipti, take a photo.")
        )
        assertEquals(
            CommandIntent.OpenCamera(CameraLaunchMode.FRONT),
            engine.parse("Open front camera.")
        )
        assertEquals(
            CommandIntent.OpenCamera(CameraLaunchMode.BACK),
            engine.parse("Open back camera.")
        )
    }

    @Test
    fun parsesFlashlightAndVolumeCommands() {
        assertEquals(CommandIntent.Flashlight(true), engine.parse("Turn on flashlight."))
        assertEquals(CommandIntent.Flashlight(false), engine.parse("Turn off flashlight."))
        assertEquals(CommandIntent.Volume(VolumeAction.INCREASE), engine.parse("Increase volume."))
        assertEquals(CommandIntent.Volume(VolumeAction.DECREASE), engine.parse("Decrease volume."))
        assertEquals(CommandIntent.Volume(VolumeAction.MUTE), engine.parse("Mute volume."))
    }

    @Test
    fun parsesConnectivityAndWeather() {
        assertEquals(CommandIntent.OpenWifiSettings, engine.parse("Open Wi-Fi settings"))
        assertEquals(CommandIntent.OpenBluetoothSettings, engine.parse("Turn on Bluetooth"))
        assertEquals(CommandIntent.Weather("Bhubaneswar"), engine.parse("What is the weather in Bhubaneswar"))
    }

    @Test
    fun parsesWakeWordSensitivityMatching() {
        assertTrue(VoiceRecognitionManager.matchesWakeWord("Hey Dipti open YouTube", WakeWordSensitivity.LOW))
        assertTrue(VoiceRecognitionManager.matchesWakeWord("deepti", WakeWordSensitivity.MEDIUM))
        assertFalse(VoiceRecognitionManager.matchesWakeWord("good morning everyone", WakeWordSensitivity.HIGH))
    }
}
