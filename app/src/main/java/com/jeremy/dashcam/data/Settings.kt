package com.jeremy.dashcam.data

import android.content.Context
import android.content.SharedPreferences
import com.jeremy.dashcam.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Resolution(val label: String, val height: Int) { HD("720p (HD)", 720), FHD("1080p (Full HD)", 1080), UHD("2160p (4K)", 2160) }
enum class Sensitivity(val labelRes: Int) { LOW(R.string.sens_low), MEDIUM(R.string.sens_med), HIGH(R.string.sens_high) }
enum class AppLanguage(val tag: String, val labelRes: Int) { SYSTEM("", R.string.lang_system), HEBREW("he", R.string.lang_he), ENGLISH("en", R.string.lang_en) }
enum class ScreenOrientation(val labelRes: Int) { AUTO(R.string.orient_auto), PORTRAIT(R.string.orient_portrait), LANDSCAPE(R.string.orient_landscape) }
enum class LayoutDir(val labelRes: Int) { AUTO(R.string.dir_auto), RTL(R.string.dir_rtl), LTR(R.string.dir_ltr) }

data class AppSettings(
    val preEventSeconds: Int = 15,
    val resolution: Resolution = Resolution.FHD,
    val fps: Int = 30,
    val recordAudio: Boolean = true,
    val showDateTime: Boolean = true,
    val shockDetection: Boolean = true,
    val shockSensitivity: Sensitivity = Sensitivity.MEDIUM,
    val smartDetection: Boolean = true,
    val smartSensitivity: Sensitivity = Sensitivity.MEDIUM,
    val voiceCommands: Boolean = false,
    val voiceStartPhrase: String = "",
    val voiceStopPhrase: String = "",
    val voiceFeedback: Boolean = true,
    val autoDelete: Boolean = true,
    val maxStorageGb: Int = 8,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val layoutDir: LayoutDir = LayoutDir.AUTO,
    val overlayPromptShown: Boolean = false,
    val volumeKeys: Boolean = true,
    val tripRecording: Boolean = true,
    val tripClipMinutes: Int = 3,
    val tripMaxStorageGb: Int = 16,
    val tripBurn: Boolean = true,
    val orientation: ScreenOrientation = ScreenOrientation.AUTO,
    /** true = recording orientation is locked at drive start; false = follows the phone live. */
    val lockRotation: Boolean = false,
    val autoStop: Boolean = true,
    val autoStopSeconds: Int = 20,
    /** Keep the screen on while a drive is active (phone mounted on the windshield). */
    val keepScreenOn: Boolean = false,
    /** Dim the screen to minimum after a few seconds without touch while driving (saves heat/battery);
     *  any touch restores full brightness. Buttons still work while dimmed. */
    val autoDim: Boolean = true,
    /** Battery saver: caps resolution/fps and slows the on-device detectors to run cooler. On by
     *  default because the phone-on-the-windshield use runs hot; users can turn it off for max quality. */
    val batterySaver: Boolean = true,
    // PRO
    val proSpeedLocation: Boolean = true,
    val carBtAddress: String? = null,
    val carBtName: String? = null,
    val proPlates: Boolean = true,
    val sosEnabled: Boolean = false,
    val sosName: String = "",
    val sosNumber: String = "",
    val sosSeconds: Int = 30,
    val sosMinG: Float = 3.5f,
    val proDual: Boolean = false,
    val proAi: Boolean = true,
    /** PRO "dashcam mode": launch Jeremy and start recording automatically when the device powers on. */
    val bootAutoStart: Boolean = false,
    /** PRO: run the camera AI AFTER the drive (while charging) instead of live, to keep the phone cool.
     *  On by default; turn off to detect live during the drive. */
    val postDriveAiScan: Boolean = true,
    val driveMode: DriveMode = DriveMode.OFF,
    val driveCellular: Boolean = false,
    // what is burned into the video (PRO)
    val burnSpeed: Boolean = true,
    val burnLocation: Boolean = true,
    val burnBrand: Boolean = true,
)

/** PRO: Google Drive backup. */
enum class DriveMode { OFF, EVENTS, ALL, MANUAL }

/** Simple, synchronous settings store observable via StateFlow (shared by UI and service). */
object SettingsStore {
    val PRE_EVENT_OPTIONS = listOf(5, 10, 15, 30, 60)
    val FPS_OPTIONS = listOf(24, 30, 60)
    val STORAGE_OPTIONS = listOf(2, 4, 8, 16, 32, 64)
    val AUTO_STOP_OPTIONS = listOf(10, 15, 20, 30, 45, 60, 90)
    val TRIP_CLIP_OPTIONS = listOf(1, 2, 3, 5, 10, 15)
    val TRIP_STORAGE_OPTIONS = listOf(4, 8, 16, 32, 64, 128)

    private lateinit var prefs: SharedPreferences
    private val _state = MutableStateFlow(AppSettings())
    val state: StateFlow<AppSettings> = _state.asStateFlow()
    val current: AppSettings get() = _state.value

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.getSharedPreferences("jeremy_settings", Context.MODE_PRIVATE)
        _state.value = load(context)
    }

    private fun load(c: Context): AppSettings = with(prefs) {
        AppSettings(
            preEventSeconds = getInt("pre", 15),
            resolution = enumOr(getString("res", null), Resolution.FHD),
            fps = getInt("fps", 30),
            recordAudio = getBoolean("audio", true),
            showDateTime = getBoolean("datetime", true),
            shockDetection = getBoolean("shock", true),
            shockSensitivity = enumOr(getString("shockSens", null), Sensitivity.MEDIUM),
            smartDetection = getBoolean("smart", true),
            smartSensitivity = enumOr(getString("smartSens", null), Sensitivity.MEDIUM),
            voiceCommands = getBoolean("voice", false),
            voiceStartPhrase = getString("voiceStart", null) ?: c.getString(R.string.default_voice_start),
            voiceStopPhrase = getString("voiceStop", null) ?: c.getString(R.string.default_voice_stop),
            voiceFeedback = getBoolean("voiceFb", true),
            autoDelete = getBoolean("autoDel", true),
            maxStorageGb = getInt("maxGb", 8),
            language = enumOr(getString("lang", null), AppLanguage.SYSTEM),
            layoutDir = enumOr(getString("dir", null), LayoutDir.AUTO),
            overlayPromptShown = getBoolean("overlayPrompt", false),
            volumeKeys = getBoolean("volKeys", true),
            tripRecording = getBoolean("trip", true),
            tripClipMinutes = getInt("tripMin", 3),
            tripMaxStorageGb = getInt("tripGb", 16),
            tripBurn = getBoolean("tripBurn", true),
            orientation = enumOr(getString("orient", null), ScreenOrientation.AUTO),
            lockRotation = getBoolean("lockRot", false),
            autoStop = getBoolean("autoStop", true),
            autoStopSeconds = getInt("autoStopSec", 20),
            keepScreenOn = getBoolean("keepScreen", false),
            autoDim = getBoolean("autoDim", true),
            batterySaver = getBoolean("batSaver", true),
            proSpeedLocation = getBoolean("proLoc", true),
            carBtAddress = getString("carBt", null),
            carBtName = getString("carBtName", null),
            proPlates = getBoolean("proPlates", true),
            sosEnabled = getBoolean("sos", false),
            sosName = getString("sosName", "") ?: "",
            sosNumber = getString("sosNumber", "") ?: "",
            sosSeconds = getInt("sosSec", 30),
            sosMinG = getFloat("sosG", 3.5f),
            proDual = getBoolean("proDual", false),
            proAi = getBoolean("proAi", true),
            bootAutoStart = getBoolean("bootStart", false),
            postDriveAiScan = getBoolean("postAi", true),
            driveMode = enumOr(getString("driveMode", null), DriveMode.OFF),
            driveCellular = getBoolean("driveCell", false),
            burnSpeed = getBoolean("burnSpeed", true),
            burnLocation = getBoolean("burnLoc", true),
            burnBrand = getBoolean("burnBrand", true),
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val s = transform(_state.value)
        _state.value = s
        prefs.edit()
            .putInt("pre", s.preEventSeconds)
            .putString("res", s.resolution.name)
            .putInt("fps", s.fps)
            .putBoolean("audio", s.recordAudio)
            .putBoolean("datetime", s.showDateTime)
            .putBoolean("shock", s.shockDetection)
            .putString("shockSens", s.shockSensitivity.name)
            .putBoolean("smart", s.smartDetection)
            .putString("smartSens", s.smartSensitivity.name)
            .putBoolean("voice", s.voiceCommands)
            .putString("voiceStart", s.voiceStartPhrase)
            .putString("voiceStop", s.voiceStopPhrase)
            .putBoolean("voiceFb", s.voiceFeedback)
            .putBoolean("autoDel", s.autoDelete)
            .putInt("maxGb", s.maxStorageGb)
            .putString("lang", s.language.name)
            .putString("dir", s.layoutDir.name)
            .putBoolean("overlayPrompt", s.overlayPromptShown)
            .putBoolean("volKeys", s.volumeKeys)
            .putBoolean("trip", s.tripRecording)
            .putInt("tripMin", s.tripClipMinutes)
            .putInt("tripGb", s.tripMaxStorageGb)
            .putBoolean("tripBurn", s.tripBurn)
            .putString("orient", s.orientation.name)
            .putBoolean("lockRot", s.lockRotation)
            .putBoolean("autoStop", s.autoStop)
            .putInt("autoStopSec", s.autoStopSeconds)
            .putBoolean("keepScreen", s.keepScreenOn)
            .putBoolean("autoDim", s.autoDim)
            .putBoolean("batSaver", s.batterySaver)
            .putBoolean("proLoc", s.proSpeedLocation)
            .putString("carBt", s.carBtAddress)
            .putString("carBtName", s.carBtName)
            .putBoolean("proPlates", s.proPlates)
            .putBoolean("sos", s.sosEnabled)
            .putString("sosName", s.sosName)
            .putString("sosNumber", s.sosNumber)
            .putInt("sosSec", s.sosSeconds)
            .putFloat("sosG", s.sosMinG)
            .putBoolean("proDual", s.proDual)
            .putBoolean("proAi", s.proAi)
            .putBoolean("bootStart", s.bootAutoStart)
            .putBoolean("postAi", s.postDriveAiScan)
            .putString("driveMode", s.driveMode.name)
            .putBoolean("driveCell", s.driveCellular)
            .putBoolean("burnSpeed", s.burnSpeed)
            .putBoolean("burnLoc", s.burnLocation)
            .putBoolean("burnBrand", s.burnBrand)
            .apply()
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, def: T): T =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: def
}
