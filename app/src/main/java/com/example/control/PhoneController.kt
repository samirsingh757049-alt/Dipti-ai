package com.example.control

import android.Manifest
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.ContactsContract
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.command.VolumeAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "PhoneController"

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String
)

data class ControlActionResult(
    val success: Boolean,
    val message: String,
    val missingPermission: String? = null
)

class PhoneController(private val context: Context) {

    private val cameraManager: CameraManager? =
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val keyguardManager: KeyguardManager? =
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    private val connectivityManager: ConnectivityManager? =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            _isFlashlightOn.value = enabled
        }
    }

    init {
        try {
            cameraManager?.registerTorchCallback(torchCallback, null)
        } catch (e: Exception) {
            Log.w(TAG, "TorchCallback registration skipped", e)
        }
    }

    fun release() {
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {
        }
    }

    fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun isNetworkConnected(): Boolean {
        val cm = connectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun isDeviceLocked(): Boolean = keyguardManager?.isKeyguardLocked == true

    fun getBatteryPercentage(): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return -1
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    @SuppressLint("MissingPermission")
    fun getLastKnownCoarseLocation(): Pair<Double, Double>? {
        if (!hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)) return null
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val providers = listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
                LocationManager.GPS_PROVIDER
            )
            var best: Location? = null
            for (provider in providers) {
                val loc = try {
                    lm.getLastKnownLocation(provider)
                } catch (_: Exception) {
                    null
                }
                if (loc != null && (best == null || loc.time > best.time)) {
                    best = loc
                }
            }
            best?.let { it.latitude to it.longitude }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to obtain last known location", e)
            null
        }
    }

    fun openApp(appQuery: String): ControlActionResult {
        val query = appQuery.trim().lowercase(Locale.ROOT)
        if (query.isEmpty()) {
            return ControlActionResult(false, "Please tell me which app to open.")
        }

        if (query == "settings" || query == "setting" || query == "ସେଟିଂସ୍") {
            return launchIntentSafely(
                Intent(Settings.ACTION_SETTINGS),
                "Opening Android Settings."
            )
        }

        val pm = context.packageManager

        // 1. Direct well-known package lookup
        val knownPackages = mapOf(
            "whatsapp" to "com.whatsapp",
            "whats app" to "com.whatsapp",
            "youtube" to "com.google.android.youtube",
            "you tube" to "com.google.android.youtube",
            "chrome" to "com.android.chrome",
            "browser" to "com.android.chrome",
            "maps" to "com.google.android.apps.maps",
            "google maps" to "com.google.android.apps.maps",
            "instagram" to "com.instagram.android",
            "spotify" to "com.spotify.music",
            "gmail" to "com.google.android.gm",
            "clock" to "com.google.android.deskclock",
            "calculator" to "com.google.android.calculator",
            "messages" to "com.google.android.apps.messaging",
            "phone" to "com.google.android.dialer"
        )

        knownPackages[query]?.let { pkg ->
            pm.getLaunchIntentForPackage(pkg)?.let { intent ->
                return launchIntentSafely(intent, "Opening $appQuery.")
            }
        }

        // 2. Dynamic launcher activity label matching using Play-compliant <queries> MAIN/LAUNCHER filter
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val installedApps = try {
            pm.queryIntentActivities(launcherIntent, 0)
        } catch (e: Exception) {
            Log.e(TAG, "Failed querying launcher apps", e)
            emptyList()
        }

        val exactOrPartial = installedApps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label == query
        } ?: installedApps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label.contains(query) || query.contains(label)
        }

        if (exactOrPartial != null) {
            val pkg = exactOrPartial.activityInfo.packageName
            val label = exactOrPartial.loadLabel(pm).toString()
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                return launchIntentSafely(launchIntent, "Opening $label.")
            }
        }

        return ControlActionResult(
            success = false,
            message = "I could not find \"$appQuery\" installed on this device."
        )
    }

    fun lookupContact(contactQuery: String): Result<ContactMatch?> {
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
            return Result.failure(SecurityException(Manifest.permission.READ_CONTACTS))
        }

        val raw = contactQuery.trim()
        // If user already spoke/typed a phone number directly
        val digitsOnly = raw.filter { it.isDigit() || it == '+' }
        if (digitsOnly.length >= 7) {
            return Result.success(ContactMatch(displayName = raw, phoneNumber = digitsOnly))
        }

        val searchTerms = expandKinshipAliases(raw.lowercase(Locale.ROOT))

        return try {
            val matches = mutableListOf<ContactMatch>()
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val number = cursor.getString(numIdx)?.trim().orEmpty()
                    if (name.isNotBlank() && number.isNotBlank()) {
                        val lowerName = name.lowercase(Locale.ROOT)
                        if (searchTerms.any { term -> lowerName.contains(term) }) {
                            matches.add(ContactMatch(name, number))
                        }
                    }
                }
            }

            val best = matches.firstOrNull { match ->
                searchTerms.any { it.equals(match.displayName, ignoreCase = true) }
            } ?: matches.firstOrNull()

            Result.success(best)
        } catch (e: Exception) {
            Log.e(TAG, "Contacts query failed", e)
            Result.failure(e)
        }
    }

    private fun expandKinshipAliases(query: String): List<String> = when (query) {
        "mother", "mom", "maa", "ma", "bou", "enga", "mummy", "ମାଆ" ->
            listOf(query, "mother", "mom", "maa", "mummy", "bou", "enga")
        "father", "dad", "bapa", "papa", "apu", "baba", "ବାପା" ->
            listOf(query, "father", "dad", "bapa", "papa", "apu", "baba")
        else -> listOf(query)
    }

    /**
     * Places a call ONLY after explicit user confirmation in the UI.
     * Uses ACTION_CALL only when CALL_PHONE permission is explicitly granted;
     * otherwise safely opens the Android Phone Dialer (ACTION_DIAL).
     */
    @SuppressLint("MissingPermission")
    fun executeConfirmedCall(phoneNumber: String, preferDirectCall: Boolean): ControlActionResult {
        val telUri = Uri.parse("tel:${Uri.encode(phoneNumber)}")
        val canDirectCall = preferDirectCall && hasPermission(Manifest.permission.CALL_PHONE)
        val intent = Intent(if (canDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, telUri)
        val statusText = if (canDirectCall) {
            "Placing authorized call to $phoneNumber."
        } else {
            "Opening dialer with $phoneNumber."
        }
        return launchIntentSafely(intent, statusText)
    }

    fun setFlashlight(turnOn: Boolean): ControlActionResult {
        val cm = cameraManager
            ?: return ControlActionResult(false, "Camera hardware service is unavailable on this device.")
        return try {
            val flashCameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }

            if (flashCameraId == null) {
                return ControlActionResult(false, "This device does not have a controllable camera flashlight.")
            }

            cm.setTorchMode(flashCameraId, turnOn)
            _isFlashlightOn.value = turnOn
            ControlActionResult(
                success = true,
                message = if (turnOn) "Flashlight turned on." else "Flashlight turned off."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Flashlight toggle failed", e)
            ControlActionResult(false, "Unable to change flashlight: ${e.localizedMessage ?: "Camera busy"}")
        }
    }

    fun adjustVolume(action: VolumeAction): ControlActionResult {
        val am = audioManager ?: return ControlActionResult(false, "Audio service unavailable.")
        return try {
            val stream = AudioManager.STREAM_MUSIC
            when (action) {
                VolumeAction.INCREASE -> am.adjustStreamVolume(
                    stream,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI
                )
                VolumeAction.DECREASE -> am.adjustStreamVolume(
                    stream,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
                )
                VolumeAction.MUTE -> am.adjustStreamVolume(
                    stream,
                    AudioManager.ADJUST_MUTE,
                    AudioManager.FLAG_SHOW_UI
                )
                VolumeAction.UNMUTE -> am.adjustStreamVolume(
                    stream,
                    AudioManager.ADJUST_UNMUTE,
                    AudioManager.FLAG_SHOW_UI
                )
            }
            val current = am.getStreamVolume(stream)
            val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)
            val percent = (current * 100) / max
            val msg = when (action) {
                VolumeAction.INCREASE -> "Media volume increased to $percent%."
                VolumeAction.DECREASE -> "Media volume decreased to $percent%."
                VolumeAction.MUTE -> "Media volume muted."
                VolumeAction.UNMUTE -> "Media volume unmuted ($percent%)."
            }
            ControlActionResult(true, msg)
        } catch (e: Exception) {
            Log.e(TAG, "Volume control failed", e)
            ControlActionResult(false, "Could not adjust volume: ${e.localizedMessage ?: "Permission restricted"}")
        }
    }

    fun openWifiSettingsPanel(): ControlActionResult {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        return launchIntentSafely(
            intent,
            "Opened Android Wi-Fi & Internet settings panel (Android restricts apps from silently toggling Wi-Fi)."
        )
    }

    fun openBluetoothSettings(): ControlActionResult {
        return launchIntentSafely(
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
            "Opened Android Bluetooth settings."
        )
    }

    fun openBatteryOptimizationSettings(): ControlActionResult {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        val fallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            ControlActionResult(true, "Opened Battery Optimization settings.")
        } catch (_: Exception) {
            launchIntentSafely(fallback, "Opened App Battery settings.")
        }
    }

    fun openAppDetailsSettings(): ControlActionResult {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        return launchIntentSafely(intent, "Opened Dipti AI system app settings.")
    }

    private fun launchIntentSafely(intent: Intent, successMessage: String): ControlActionResult {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            ControlActionResult(true, successMessage)
        } catch (e: Exception) {
            Log.e(TAG, "Failed launching intent ${intent.action}", e)
            ControlActionResult(false, "Unable to open requested system screen on this device.")
        }
    }
}
