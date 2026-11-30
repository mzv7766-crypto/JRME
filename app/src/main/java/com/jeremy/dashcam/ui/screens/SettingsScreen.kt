package com.jeremy.dashcam.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import android.content.res.Configuration
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.background
import com.jeremy.dashcam.core.DashcamController
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeremy.dashcam.BuildConfig
import com.jeremy.dashcam.R
import com.jeremy.dashcam.data.AppLanguage
import com.jeremy.dashcam.data.EventRepository
import com.jeremy.dashcam.data.LayoutDir
import com.jeremy.dashcam.data.Resolution
import com.jeremy.dashcam.data.ScreenOrientation
import com.jeremy.dashcam.data.Sensitivity
import com.jeremy.dashcam.data.SettingsStore
import com.jeremy.dashcam.data.DriveMode
import com.jeremy.dashcam.data.AppSettings
import com.jeremy.dashcam.ui.components.JCard
import com.jeremy.dashcam.ui.components.ScreenHeader
import com.jeremy.dashcam.ui.theme.J

private data class Choice<T>(val title: String, val options: List<T>, val label: (T) -> String, val selected: T, val onPick: (T) -> Unit)

@Composable
fun SettingsScreen(onOpenPro: () -> Unit = {}) {
    val s by SettingsStore.state.collectAsStateWithLifecycle()
    val events by EventRepository.events.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var choice by remember { mutableStateOf<Choice<*>?>(null) }
    var editPhrase by remember { mutableStateOf<Boolean?>(null) } // true = start, false = stop

    val secFmt = stringResource(R.string.seconds_fmt)
    val gbFmt = stringResource(R.string.gb_fmt)
    val minFmt = stringResource(R.string.min_fmt)
    val sensLabel: (Sensitivity) -> String = { ctx.getString(it.labelRes) }
    var pendingMic by remember { mutableStateOf<((AppSettings) -> AppSettings)?>(null) }
    val micPerm = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) pendingMic?.let { f -> SettingsStore.update(f) }
        else android.widget.Toast.makeText(ctx, "בלי הרשאת מיקרופון אין שמע ופקודות קוליות", android.widget.Toast.LENGTH_LONG).show()
        pendingMic = null
    }
    fun withMic(enable: Boolean, f: (AppSettings) -> AppSettings) {
        val has = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (enable && !has) { pendingMic = f; micPerm.launch(android.Manifest.permission.RECORD_AUDIO) } else SettingsStore.update(f)
    }
    // lowering a storage limit may delete clips – ask first
    var confirmTrim by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    fun trimThen(kind: com.jeremy.dashcam.data.RecordKind, limitGb: Int?, apply: () -> Unit) {
        val n = if (limitGb == null) 0 else EventRepository.wouldDelete(kind, limitGb.toLong() shl 30)
        if (n == 0) { apply(); Thread { EventRepository.enforceStorageLimit() }.start() }
        else confirmTrim = "$n קטעים ישנים (לא נעולים) יימחקו כדי לעמוד במגבלה החדשה. להמשיך?" to { apply(); Thread { EventRepository.enforceStorageLimit() }.start() }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.settings_title))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {

            ProSettingsCard(onOpenPro)

            Section(stringResource(R.string.sec_video)) {
                Nav(stringResource(R.string.pre_event), secFmt.format(s.preEventSeconds)) {
                    choice = Choice(ctx.getString(R.string.pre_event), SettingsStore.PRE_EVENT_OPTIONS, { secFmt.format(it) }, s.preEventSeconds) { v ->
                        SettingsStore.update { it.copy(preEventSeconds = v) }
                    }
                }
                Nav(stringResource(R.string.resolution), s.resolution.label) {
                    choice = Choice(ctx.getString(R.string.resolution), Resolution.entries, { it.label }, s.resolution) { v -> SettingsStore.update { it.copy(resolution = v) } }
                }
                Nav(stringResource(R.string.fps), s.fps.toString()) {
                    choice = Choice(ctx.getString(R.string.fps), SettingsStore.FPS_OPTIONS, { "$it FPS" }, s.fps) { v -> SettingsStore.update { it.copy(fps = v) } }
                }
                Toggle(stringResource(R.string.record_audio), s.recordAudio) { v -> withMic(v) { it.copy(recordAudio = v) } }
                Toggle(stringResource(R.string.show_datetime), s.showDateTime, last = true) { v -> SettingsStore.update { it.copy(showDateTime = v) } }
            }
            if (s.recordAudio) Text(
                "הקלטת שמע עשויה לגרום לקטיעה רגעית קטנה במוזיקה אחת לדקה, כשנפתח קטע הקלטה חדש (הטלפון פותח מחדש את המיקרופון). כיבוי השמע מבטל זאת לגמרי.",
                color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )

            Section("שיתוף") {
                var shareOpen by remember { mutableStateOf(false) }
                var shareSummary by remember { mutableStateOf(com.jeremy.dashcam.data.SharePrefs.summary(ctx)) }
                Nav("מה נשלח יחד עם הסרטון", shareSummary, last = true) { shareOpen = true }
                if (shareOpen) SharePrefsDialog(onDismiss = { shareOpen = false; shareSummary = com.jeremy.dashcam.data.SharePrefs.summary(ctx) })
            }

            Section(stringResource(R.string.sec_detect)) {
                Toggle(stringResource(R.string.shock_detect), s.shockDetection) { v -> SettingsStore.update { it.copy(shockDetection = v) } }
                Nav(stringResource(R.string.shock_sens), sensLabel(s.shockSensitivity), enabled = s.shockDetection) {
                    choice = Choice(ctx.getString(R.string.shock_sens), Sensitivity.entries, sensLabel, s.shockSensitivity) { v -> SettingsStore.update { it.copy(shockSensitivity = v) } }
                }
                Toggle(stringResource(R.string.smart_detect), s.smartDetection) { v -> SettingsStore.update { it.copy(smartDetection = v) } }
                Nav(stringResource(R.string.smart_sens), sensLabel(s.smartSensitivity), enabled = s.smartDetection) {
                    choice = Choice(ctx.getString(R.string.smart_sens), Sensitivity.entries, sensLabel, s.smartSensitivity) { v -> SettingsStore.update { it.copy(smartSensitivity = v) } }
                }
                Toggle(stringResource(R.string.auto_stop), s.autoStop) { v -> SettingsStore.update { it.copy(autoStop = v) } }
                Nav(stringResource(R.string.auto_stop_after), secFmt.format(s.autoStopSeconds), enabled = s.autoStop, last = true) {
                    choice = Choice(ctx.getString(R.string.auto_stop_after), SettingsStore.AUTO_STOP_OPTIONS, { secFmt.format(it) }, s.autoStopSeconds) { v ->
                        SettingsStore.update { it.copy(autoStopSeconds = v) }
                    }
                }
            }

            Text(stringResource(R.string.detect_note), color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            LiveSensorsCard()

            Section(stringResource(R.string.sec_voice)) {
                Toggle(stringResource(R.string.voice_cmds), s.voiceCommands) { v -> withMic(v) { it.copy(voiceCommands = v) } }
                Nav(stringResource(R.string.voice_start), "\"${s.voiceStartPhrase}\"") { editPhrase = true }
                Nav(stringResource(R.string.voice_stop), "\"${s.voiceStopPhrase}\"") { editPhrase = false }
                Toggle(stringResource(R.string.voice_feedback), s.voiceFeedback, last = true) { v -> SettingsStore.update { it.copy(voiceFeedback = v) } }
            }
            Text(stringResource(R.string.voice_note), color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))

            Section(stringResource(R.string.volume_keys)) {
                Toggle(stringResource(R.string.volume_keys), s.volumeKeys) { v -> SettingsStore.update { it.copy(volumeKeys = v) } }
                Text(stringResource(R.string.volume_keys_desc), color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }

            Section(stringResource(R.string.sec_trip)) {
                Toggle(stringResource(R.string.trip_record), s.tripRecording) { v -> SettingsStore.update { it.copy(tripRecording = v) } }
                Nav(stringResource(R.string.trip_clip_len), minFmt.format(s.tripClipMinutes), enabled = s.tripRecording) {
                    choice = Choice(ctx.getString(R.string.trip_clip_len), SettingsStore.TRIP_CLIP_OPTIONS, { minFmt.format(it) }, s.tripClipMinutes) { v ->
                        SettingsStore.update { it.copy(tripClipMinutes = v) }
                    }
                }
                Nav(stringResource(R.string.trip_max_storage), gbFmt.format(s.tripMaxStorageGb), enabled = s.tripRecording) {
                    choice = Choice(ctx.getString(R.string.trip_max_storage), SettingsStore.TRIP_STORAGE_OPTIONS, { gbFmt.format(it) }, s.tripMaxStorageGb) { v ->
                        trimThen(com.jeremy.dashcam.data.RecordKind.TRIP, v) { SettingsStore.update { it.copy(tripMaxStorageGb = v) } }
                    }
                }
                Toggle(stringResource(R.string.trip_burn), s.tripBurn) { v -> SettingsStore.update { it.copy(tripBurn = v) } }
                Nav(
                    stringResource(R.string.storage_used),
                    "%.2f GB • %d".format(events.filter { it.isTrip }.sumOf { it.sizeBytes } / 1_073_741_824.0, events.count { it.isTrip }),
                    clickable = false, last = true,
                ) {}
            }
            Text(stringResource(R.string.trip_note), color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))

            Section(stringResource(R.string.sec_storage)) {
                Toggle(stringResource(R.string.auto_delete), s.autoDelete) { v ->
                    trimThen(com.jeremy.dashcam.data.RecordKind.EVENT, if (v) s.maxStorageGb else null) { SettingsStore.update { it.copy(autoDelete = v) } }
                }
                Nav(stringResource(R.string.max_storage), gbFmt.format(s.maxStorageGb), enabled = s.autoDelete) {
                    choice = Choice(ctx.getString(R.string.max_storage), SettingsStore.STORAGE_OPTIONS, { gbFmt.format(it) }, s.maxStorageGb) { v ->
                        trimThen(com.jeremy.dashcam.data.RecordKind.EVENT, v) { SettingsStore.update { it.copy(maxStorageGb = v) } }
                    }
                }
                Nav(stringResource(R.string.storage_used), "%.2f GB • %d".format(events.filter { !it.isTrip }.sumOf { it.sizeBytes } / 1_073_741_824.0, events.count { !it.isTrip }), clickable = false, last = true) {}
            }
            Text(stringResource(R.string.auto_delete_note), color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))

            Section(stringResource(R.string.sec_display)) {
                Nav(stringResource(R.string.language), stringResource(s.language.labelRes)) {
                    choice = Choice(ctx.getString(R.string.language), AppLanguage.entries, { ctx.getString(it.labelRes) }, s.language) { v ->
                        SettingsStore.update { it.copy(language = v) }
                        AppCompatDelegate.setApplicationLocales(
                            if (v.tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(v.tag)
                        )
                    }
                }
                Nav(stringResource(R.string.orientation), stringResource(s.orientation.labelRes)) {
                    choice = Choice(ctx.getString(R.string.orientation), ScreenOrientation.entries, { ctx.getString(it.labelRes) }, s.orientation) { v -> SettingsStore.update { it.copy(orientation = v) } }
                }
                val rotLabel: (Boolean) -> String = { if (it) "נעול בתחילת הנסיעה" else "עוקב אחרי כיוון הטלפון" }
                Nav("סיבוב הצילום", rotLabel(s.lockRotation)) {
                    choice = Choice("סיבוב הצילום", listOf(false, true), rotLabel, s.lockRotation) { v -> SettingsStore.update { it.copy(lockRotation = v) } }
                }
                Nav(stringResource(R.string.direction), stringResource(s.layoutDir.labelRes)) {
                    choice = Choice(ctx.getString(R.string.direction), LayoutDir.entries, { ctx.getString(it.labelRes) }, s.layoutDir) { v -> SettingsStore.update { it.copy(layoutDir = v) } }
                }
                Toggle("השאר מסך דלוק בזמן נסיעה", s.keepScreenOn) { v -> SettingsStore.update { it.copy(keepScreenOn = v) } }
                Toggle("עמעום מסך אוטומטי בנסיעה", s.autoDim, last = true) { v -> SettingsStore.update { it.copy(autoDim = v) } }
            }
            Text(
                "סיבוב הצילום: \"עוקב\" מצלם לכיוון שהטלפון מופנה אליו בכל רגע (כמו מצלמה רגילה). \"נעול\" קובע את הכיוון בתחילת הנסיעה ושומר עליו עד הסוף. \"השאר מסך דלוק\" מונע מהמסך להיכבות כל עוד הנסיעה פעילה (מתאים לפלאפון על השמשה). \"עמעום אוטומטי\" מוריד את בהירות המסך למינימום אחרי כמה שניות בלי מגע בזמן נסיעה (חוסך חום וסוללה); נגיעה בכל מקום מחזירה בהירות, והכפתורים עובדים גם כשעמום.",
                color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )

            Section("סוללה וביצועים") {
                Toggle("מצב חיסכון בסוללה", s.batterySaver, last = true) { v -> SettingsStore.update { it.copy(batterySaver = v) } }
            }
            Text(
                "מצב חיסכון מקטין חימום וצריכת סוללה: הצילום מוגבל ל־Full HD ועד 30 FPS, והזיהוי החכם וה־AI פועלים בקצב נמוך יותר. האיכות עדיין טובה לתיעוד. דלוק כברירת מחדל כי טלפון על השמשה מתחמם; אפשר לכבות לאיכות מרבית. בנוסף, \"מגן חום\" אוטומטי: אם הסוללה מתחממת (מעל ~43°) האיכות יורדת לבד וחוזרת כשמתקרר — כך הצילום לא נעצר בחום.",
                color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )

            Spacer(Modifier.height(10.dp))
            PermissionsCard()
            var testReport by remember { mutableStateOf(false) }
            Section("אודות") {
                Nav("גרסה מותקנת", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", clickable = false) {}
                Nav("דוח בדיקה — מה עבד / מה לא", "שלח אליי") { testReport = true }
                Nav("שתף נתוני נסיעות (הכל)", "חום / סוללה / אירועים", last = true) { shareLastDriveLog(ctx) }
            }
            if (testReport) TestReportDialog(onDismiss = { testReport = false })
            Text(
                stringResource(R.string.version_fmt, BuildConfig.VERSION_NAME), color = J.TextDim, fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    @Suppress("UNCHECKED_CAST")
    (choice as Choice<Any?>?)?.let { c -> ChoiceDialog(c) { choice = null } }
    confirmTrim?.let { (msg, go) ->
        AlertDialog(
            onDismissRequest = { confirmTrim = null }, containerColor = J.Surface,
            title = { Text("למחוק סרטונים ישנים?") },
            text = { Text(msg) },
            confirmButton = { TextButton({ confirmTrim = null; go() }) { Text("כן, למחוק", color = J.Red) } },
            dismissButton = { TextButton({ confirmTrim = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    editPhrase?.let { isStart ->
        var text by remember(isStart) { mutableStateOf(if (isStart) s.voiceStartPhrase else s.voiceStopPhrase) }
        AlertDialog(
            onDismissRequest = { editPhrase = null }, containerColor = J.Surface,
            title = { Text(stringResource(if (isStart) R.string.voice_start else R.string.voice_stop)) },
            text = { OutlinedTextField(text, { text = it }, singleLine = true) },
            confirmButton = {
                TextButton({
                    val t = text.trim()
                    if (t.isNotEmpty()) SettingsStore.update { if (isStart) it.copy(voiceStartPhrase = t) else it.copy(voiceStopPhrase = t) }
                    editPhrase = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton({ editPhrase = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(10.dp))
    Text(title, color = J.Mint, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
    JCard(Modifier.fillMaxWidth()) { Column { content() } }
}

@Composable
private fun Toggle(label: String, value: Boolean, last: Boolean = false, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = J.Text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = J.Green, checkedThumbColor = Color.White, uncheckedTrackColor = J.Surface))
    }
    if (!last) HorizontalDivider(color = J.Stroke, modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun Nav(label: String, value: String, enabled: Boolean = true, clickable: Boolean = true, last: Boolean = false, onClick: () -> Unit) {
    val alpha = if (enabled) 1f else 0.4f
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled && clickable, onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = J.Text.copy(alpha = alpha), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, color = J.TextDim.copy(alpha = alpha), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false))
        if (clickable) {
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = J.TextDim.copy(alpha = alpha), modifier = Modifier.size(20.dp))
        }
    }
    if (!last) HorizontalDivider(color = J.Stroke, modifier = Modifier.padding(horizontal = 16.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceDialog(c: Choice<Any?>, onDismiss: () -> Unit) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = J.Surface,
        title = { Text(c.title) },
        text = {
            if (landscape) {
                // Landscape: all options as large chips side by side – everything visible without scrolling.
                FlowRow(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    c.options.forEach { o ->
                        val sel = o == c.selected
                        Box(
                            Modifier.clip(RoundedCornerShape(14.dp))
                                .background(if (sel) J.Green.copy(alpha = 0.25f) else J.Card)
                                .border(if (sel) 2.dp else 1.dp, if (sel) J.Green else J.Stroke, RoundedCornerShape(14.dp))
                                .clickable { c.onPick(o); onDismiss() }
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                        ) { Text(c.label(o), color = if (sel) J.Mint else J.Text, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, fontSize = 16.sp) }
                    }
                }
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    c.options.forEach { o ->
                        Row(
                            Modifier.fillMaxWidth().clickable { c.onPick(o); onDismiss() }.background(if (o == c.selected) J.Green.copy(alpha = 0.1f) else Color.Transparent)
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(o == c.selected, { c.onPick(o); onDismiss() }, colors = RadioButtonDefaults.colors(selectedColor = J.Green))
                            Text(c.label(o), color = J.Text)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun LiveSensorsCard() {
    val m by DashcamController.metrics.collectAsStateWithLifecycle()
    Spacer(Modifier.height(6.dp))
    JCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(stringResource(R.string.live_sensors), color = J.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            val x = m
            if (x == null) {
                Text(stringResource(R.string.live_off), color = J.TextDim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            } else {
                Spacer(Modifier.height(10.dp))
                Meter(stringResource(R.string.live_force), "%.2fG".format(x.horizontalG), x.horizontalG / x.impactThresholdG, x.harshThresholdG / x.impactThresholdG, x.sensorsOn)
                Text(
                    stringResource(R.string.live_peak) + ": %.2fG".format(x.peakG), color = J.TextDim, fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))
                Meter(stringResource(R.string.live_vision), "%d%%".format((x.visionScore * 100).toInt()), x.visionScore / (x.visionThreshold * 2), 0.5f, x.visionOn)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.live_impact_thr, x.impactThresholdG, x.harshThresholdG), color = J.TextDim, fontSize = 12.sp)
            }
        }
    }
}

/** Horizontal bar; [marker] is a 0..1 tick (e.g. the braking threshold), full bar = trigger threshold. */
@Composable
private fun Meter(label: String, value: String, fraction: Float, marker: Float, enabled: Boolean) {
    val f = fraction.coerceIn(0f, 1f)
    val color = when { !enabled -> J.TextDim; f >= 1f -> J.Red; f >= marker -> J.Amber; else -> J.Green }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = J.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(4.dp))
    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(J.Surface)) {
        Box(Modifier.fillMaxWidth(f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
        Box(Modifier.fillMaxWidth(marker.coerceIn(0f, 1f)).height(10.dp)) {
            Box(Modifier.align(Alignment.CenterEnd).width(2.dp).height(10.dp).background(J.Text.copy(alpha = 0.6f)))
        }
    }
}

/** Pro entry point + Pro-only features (locked unless Pro). */
@Composable
private fun ProSettingsCard(onOpenPro: () -> Unit) {
    val p by com.jeremy.dashcam.data.ProStore.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    Spacer(Modifier.height(10.dp))
    JCard(Modifier.fillMaxWidth(), onClick = onOpenPro) {
        Row(
            Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(J.GreenDark, J.Card))).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(androidx.compose.material.icons.Icons.Filled.Star, null, tint = if (p.isPro) J.Mint else J.Amber, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Jeremy Pro", color = J.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    when {
                        p.isAdmin -> "מנהל • Pro מלא"
                        p.isFreeAccount && p.email != null -> "חשבון חינם • Pro מלא"
                        p.subscribed && p.autoRenewing -> "Pro פעיל"
                        p.subscribed -> "המנוי בוטל • פעיל עד סוף התקופה"
                        else -> "${com.jeremy.dashcam.data.ProStore.TRIAL_DAYS} ימי ניסיון חינם, אחר כך ${p.price} לחודש"
                    },
                    color = J.TextDim, fontSize = 13.sp,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = J.TextDim)
        }
    }
    ProFeaturesSection(p.isPro, p.email != null, onOpenPro)
}


/**
 * PRO features. Every feature has its own on/off switch and a PRO badge – shown to everyone.
 * Pro users: the switches work. Others: the switches are locked and tapping opens the Pro screen.
 */
@Composable
private fun ProFeaturesSection(isPro: Boolean, signedIn: Boolean, onOpenPro: () -> Unit) {
    val ctx = LocalContext.current
    val st by SettingsStore.state.collectAsStateWithLifecycle()
    val dualSupported by DashcamController.dualSupported.collectAsStateWithLifecycle()
    val dualActive by DashcamController.dualActive.collectAsStateWithLifecycle()
    var pickCar by remember { mutableStateOf(false) }
    var editSos by remember { mutableStateOf(false) }

    fun has(p: String) = androidx.core.content.ContextCompat.checkSelfPermission(ctx, p) == android.content.pm.PackageManager.PERMISSION_GRANTED
    val btPerm = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> if (ok) pickCar = true }
    val callPerm = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { _ -> editSos = true }
    val camPerm = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { _ -> }

    // Google Drive: ask for access (consent screen) before turning backup on
    val needsDriveAuth by com.jeremy.dashcam.core.pro.DriveBackup.needsAuth.collectAsStateWithLifecycle()
    var pickDrive by remember { mutableStateOf(false) }
    var burnDialog by remember { mutableStateOf(false) }
    var pendingDrive by remember { mutableStateOf<DriveMode?>(null) }
    val toast = { m: String -> android.widget.Toast.makeText(ctx, m, android.widget.Toast.LENGTH_LONG).show() }
    val driveConsent = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val ok = res.resultCode == android.app.Activity.RESULT_OK && com.jeremy.dashcam.core.pro.DriveBackup.resultFromIntent(ctx, res.data)?.accessToken != null
        if (ok) {
            com.jeremy.dashcam.core.pro.DriveBackup.needsAuth.value = false
            pendingDrive?.let { m -> SettingsStore.update { it.copy(driveMode = m) } }
        } else toast("לא ניתנה גישה לגוגל דרייב")
        pendingDrive = null
    }
    fun setDrive(mode: DriveMode) {
        if (mode == DriveMode.OFF) { SettingsStore.update { it.copy(driveMode = DriveMode.OFF) }; return }
        if (!signedIn) { toast("כדי לגבות לדרייב צריך להתחבר עם Google במסך Pro"); onOpenPro(); return }
        val act = ctx.findActivity() ?: return
        pendingDrive = mode
        com.jeremy.dashcam.core.pro.DriveBackup.authorize(
            act,
            launch = { pi -> driveConsent.launch(androidx.activity.result.IntentSenderRequest.Builder(pi.intentSender).build()) },
            onGranted = { SettingsStore.update { it.copy(driveMode = mode) }; pendingDrive = null },
            onError = { toast(it); pendingDrive = null },
        )
    }

    Section("תכונות Pro") {
        Nav("מה מופיע על הסרטון", burnSummary(st, isPro)) { burnDialog = true }
        ProRow(
            "מצלמה כפולה (קדמית + אחורית)",
            when {
                dualSupported == false -> "לא נתמך במכשיר זה"
                dualActive -> "פעילה עכשיו • הנהג בחלון קטן בפינה"
                dualSupported == null -> "ייבדק בהפעלת הנסיעה הבאה"
                else -> "הכביש + הנהג בסרטון אחד"
            },
            isPro, st.proDual, onOpenPro,
        ) { v ->
            if (v && !has(android.Manifest.permission.CAMERA)) camPerm.launch(android.Manifest.permission.CAMERA)
            SettingsStore.update { it.copy(proDual = v) }
        }
        ProRow("הפעלה אוטומטית ברכב", st.carBtName?.let { "מחובר ל: $it" } ?: "מתחיל לצלם כשהטלפון מתחבר ל־Bluetooth של הרכב", isPro, st.carBtAddress != null, onOpenPro) { v ->
            if (!v) SettingsStore.update { it.copy(carBtAddress = null, carBtName = null) }
            else if (android.os.Build.VERSION.SDK_INT >= 31 && !has(android.Manifest.permission.BLUETOOTH_CONNECT)) btPerm.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
            else pickCar = true
        }
        ProRow("מצב מצלמת דרך", "האפליקציה עולה ומתחילה לצלם לבד בכל הדלקת המכשיר", isPro, st.bootAutoStart, onOpenPro) { v ->
            SettingsStore.update { it.copy(bootAutoStart = v) }
        }
        ProRow("קריאת לוחיות רישוי", "מזהה מספרי רכב בסרטוני אירועים", isPro, st.proPlates, onOpenPro) { v ->
            SettingsStore.update { it.copy(proPlates = v) }
        }
        ProRow(
            "התראת חירום עם חיוג",
            if (st.sosNumber.isNotBlank()) "${st.sosName.ifBlank { st.sosNumber }} • ${st.sosSeconds} שנ׳" else "אחרי מכה חזקה – חיוג למספר שתגדיר",
            isPro, st.sosEnabled && st.sosNumber.isNotBlank(), onOpenPro,
        ) { v ->
            when {
                !v -> SettingsStore.update { it.copy(sosEnabled = false) }
                !has(android.Manifest.permission.CALL_PHONE) -> callPerm.launch(android.Manifest.permission.CALL_PHONE)
                st.sosNumber.isBlank() -> editSos = true
                else -> SettingsStore.update { it.copy(sosEnabled = true) }
            }
        }
        if (isPro) Nav("הגדרות חירום", if (st.sosNumber.isBlank()) "לא הוגדר" else st.sosNumber) {
            if (!has(android.Manifest.permission.CALL_PHONE)) callPerm.launch(android.Manifest.permission.CALL_PHONE) else editSos = true
        }
        ProRow(
            "זיהוי חכם עם בינה מלאכותית",
            if (st.smartDetection || !st.proAi) "מזהה רכבים והולכי רגל שמתקרבים מהר – בטלפון, בלי אינטרנט" else "פועל רק כש\"זיהוי חכם\" דלוק",
            isPro, st.proAi, onOpenPro,
        ) { v -> SettingsStore.update { if (v) it.copy(proAi = true, smartDetection = true) else it.copy(proAi = false) } }
        if (isPro && st.proAi) ProRow(
            "סריקת AI בסוף הנסיעה",
            if (st.postDriveAiScan) "סורק את הנסיעה בטעינה וחותך אוטומטית את הרגעים החשובים – שומר על הטלפון קריר בזמן נהיגה"
            else "ה־AI רץ בזמן אמת במהלך הנהיגה",
            isPro, st.postDriveAiScan, onOpenPro,
        ) { v -> SettingsStore.update { it.copy(postDriveAiScan = v) } }
        ProRow(
            "גיבוי לגוגל דרייב",
            when (st.driveMode) {
                DriveMode.OFF -> "האירועים נשמרים גם בדרייב שלך, בתיקייה Jeremy"
                DriveMode.EVENTS -> "אירועים – אוטומטית" + if (st.driveCellular) "" else " • רק ב־Wi-Fi"
                DriveMode.ALL -> "אירועים + נסיעות – אוטומטית" + if (st.driveCellular) "" else " • רק ב־Wi-Fi"
                DriveMode.MANUAL -> "ידני – כפתור \"גבה לדרייב\" בכל אירוע"
            },
            isPro, st.driveMode != DriveMode.OFF, onOpenPro, last = !(isPro && st.driveMode != DriveMode.OFF),
        ) { v -> if (v) pickDrive = true else setDrive(DriveMode.OFF) }
        if (isPro && st.driveMode != DriveMode.OFF) {
            if (needsDriveAuth) Nav("⚠ נדרש אישור מחדש לדרייב", "אשר") { setDrive(st.driveMode) }
            Nav("מה לגבות", driveLabel(st.driveMode)) { pickDrive = true }
            Toggle("להעלות גם בחבילת גלישה", st.driveCellular, last = true) { v -> SettingsStore.update { it.copy(driveCellular = v) } }
        }
    }
    Text(
        if (isPro) "הפעלה אוטומטית ברכב והתראת חירום עובדות גם כשהאפליקציה סגורה, בתנאי שהרשאת \"הצגה מעל אפליקציות\" מאושרת. במצב מצלמה כפולה הזיהוי החזותי וה־AI כבויים (החיישנים ממשיכים לעבוד)."
        else "התכונות המסומנות ב־PRO זמינות למנויי Jeremy Pro. לחץ על אחת מהן כדי להתחיל ${com.jeremy.dashcam.data.ProStore.TRIAL_DAYS} ימי ניסיון חינם.",
        color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )

    if (pickDrive) AlertDialog(
        onDismissRequest = { pickDrive = false }, containerColor = J.Surface,
        title = { Text("גיבוי לגוגל דרייב") },
        text = {
            Column {
                listOf(DriveMode.EVENTS, DriveMode.ALL, DriveMode.MANUAL).forEach { m ->
                    Row(
                        Modifier.fillMaxWidth().clickable { pickDrive = false; setDrive(m) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(st.driveMode == m, { pickDrive = false; setDrive(m) }, colors = RadioButtonDefaults.colors(selectedColor = J.Green))
                        Text(driveLabel(m), color = J.Text)
                    }
                }
                Text("הקבצים נשמרים בדרייב שלך בתיקייה Jeremy. Jeremy רואה רק את הקבצים שהיא עצמה העלתה.", color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton({ pickDrive = false }) { Text(stringResource(R.string.cancel)) } },
    )
    if (burnDialog) BurnDialog(st, isPro, onOpenPro = { burnDialog = false; onOpenPro() }, onDismiss = { burnDialog = false })
    if (pickCar) CarPicker(onDismiss = { pickCar = false })
    if (editSos) SosDialog(st, onDismiss = { editSos = false })
}

/** Checklist: details sent as a message next to a shared video. */
@Composable
fun ShareOptions() {
    val ctx = LocalContext.current
    val state = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>().apply {
        com.jeremy.dashcam.data.SharePrefs.options.forEach { put(it.key, com.jeremy.dashcam.data.SharePrefs.isOn(ctx, it.key)) }
    } }
    Column {
        com.jeremy.dashcam.data.SharePrefs.options.forEach { o ->
            val on = state[o.key] == true
            val toggle = { v: Boolean -> state[o.key] = v; com.jeremy.dashcam.data.SharePrefs.set(ctx, o.key, v) }
            Row(Modifier.fillMaxWidth().clickable { toggle(!on) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Checkbox(on, { toggle(it) }, colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = J.Green))
                Text(o.label, color = J.Text, fontSize = 15.sp)
            }
        }
    }
}

/** Switches: what is burned into new videos. Date/time is free; the rest is PRO. */
@Composable
fun BurnOptions(onOpenPro: () -> Unit) {
    val st by SettingsStore.state.collectAsStateWithLifecycle()
    val isPro = com.jeremy.dashcam.data.ProStore.state.collectAsStateWithLifecycle().value.isPro
    val ctx = LocalContext.current
    fun hasLoc() = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
    var locOk by remember { mutableStateOf(hasLoc()) }
    val locPerm = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { r ->
        locOk = r[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (!locOk) android.widget.Toast.makeText(ctx, "צריך לאשר מיקום מדויק כדי להציג מהירות ומיקום", android.widget.Toast.LENGTH_LONG).show()
    }
    @Composable
    fun Row2(label: String, checked: Boolean, pro: Boolean, enabled: Boolean = true, note: String? = null, onChange: (Boolean) -> Unit) {
        val locked = pro && !isPro
        Row(
            Modifier.fillMaxWidth().clickable(enabled = enabled) { if (locked) onOpenPro() else onChange(!checked) }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = J.Text.copy(alpha = if (enabled) 1f else 0.5f), fontSize = 15.sp)
                    if (pro) {
                        Spacer(Modifier.width(6.dp))
                        Text("PRO", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (isPro) J.Mint else J.Amber).padding(horizontal = 6.dp, vertical = 1.dp))
                    }
                }
                note?.let { Text(it, color = J.TextDim, fontSize = 12.sp) }
            }
            if (locked) Icon(Icons.Filled.Lock, null, tint = J.Amber, modifier = Modifier.size(18.dp))
            Switch(if (locked) checked else checked && enabled, { if (locked) onOpenPro() else onChange(it) }, enabled = enabled,
                colors = SwitchDefaults.colors(checkedTrackColor = J.Green, checkedThumbColor = Color.White, uncheckedTrackColor = J.Surface))
        }
    }
    Column {
        Row2("תאריך ושעה", st.showDateTime, pro = false) { v -> SettingsStore.update { it.copy(showDateTime = v) } }
        // Speed & location are FREE (on by default); only Pro can turn them off. Both need location permission.
        val effSpeed = !isPro || st.burnSpeed
        val effLoc = !isPro || st.burnLocation
        Row2("מהירות", effSpeed, pro = true, note = if (isPro) null else "הסתרה זמינה ב־Pro") { v -> SettingsStore.update { it.copy(burnSpeed = v) } }
        Row2("מיקום (קואורדינטות)", effLoc, pro = true, note = if (isPro) null else "הסתרה זמינה ב־Pro") { v -> SettingsStore.update { it.copy(burnLocation = v) } }
        if ((effSpeed || effLoc) && !locOk) {
            Row(Modifier.fillMaxWidth().clickable { locPerm.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("⚠ צריך לאשר הרשאת מיקום כדי שמהירות ומיקום יופיעו", color = J.Amber, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("אשר", color = J.Mint, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row2("לוגו Jeremy", st.burnBrand || !isPro, pro = true, note = if (!isPro) "הסתרת הלוגו זמינה ב־Pro" else null) { v -> SettingsStore.update { it.copy(burnBrand = v) } }
        Row2("חלון המצלמה הקדמית", st.proDual, pro = true, note = "המצלמה הכפולה") { v -> SettingsStore.update { it.copy(proDual = v) } }
    }
}

@Composable
private fun SharePrefsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = J.Surface,
        title = { Text("מה נשלח יחד עם הסרטון") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("כשלוחצים \"שיתוף\" באירוע, הסרטון נשלח מיד יחד עם הפרטים שסימנת כאן (כהודעה לצידו). אם לא מסמנים כלום – נשלח רק הסרטון.",
                    color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                ShareOptions()
                Text("כל פרט נשלח רק כשהוא קיים באירוע. לוחיות ו־AI הן תכונות Pro.", color = J.TextDim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("סגור") } },
    )
}

private fun burnSummary(st: com.jeremy.dashcam.data.AppSettings, isPro: Boolean): String {
    val items = listOfNotNull(
        if (st.showDateTime) "תאריך" else null,
        if (!isPro || st.burnSpeed) "מהירות" else null,
        if (!isPro || st.burnLocation) "מיקום" else null,
        if (!isPro || st.burnBrand) "לוגו" else null,
        if (isPro && st.proDual) "מצלמה קדמית" else null,
    )
    return when {
        items.isEmpty() -> "כלום"
        items.size <= 3 -> items.joinToString(", ")
        else -> items.take(2).joinToString(", ") + " ועוד ${items.size - 2}"
    }
}

@Composable
private fun BurnDialog(st: com.jeremy.dashcam.data.AppSettings, isPro: Boolean, onOpenPro: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = J.Surface,
        title = { Text("מה מופיע על הסרטון") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("נצרב בתוך הסרטונים שנשמרים מעכשיו (לא משנה סרטונים קיימים).", color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                BurnOptions(onOpenPro)
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("סגור") } },
    )
}

private fun driveLabel(m: DriveMode) = when (m) {
    DriveMode.OFF -> "כבוי"
    DriveMode.EVENTS -> "אירועים אוטומטית"
    DriveMode.ALL -> "אירועים + נסיעות"
    DriveMode.MANUAL -> "ידני בלבד"
}

/** A Pro feature row: title, subtitle, PRO badge and an on/off switch (locked when not Pro). */
@Composable
private fun ProRow(
    label: String, sub: String, isPro: Boolean, value: Boolean, onOpenPro: () -> Unit,
    soon: Boolean = false, last: Boolean = false, onChange: (Boolean) -> Unit,
) {
    val usable = isPro && !soon
    val click: () -> Unit = {
        when {
            !isPro -> onOpenPro()
            !soon -> onChange(!value)
            else -> Unit
        }
    }
    Row(
        Modifier.fillMaxWidth().clickable(enabled = !soon || !isPro, onClick = click).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = J.Text.copy(alpha = if (soon) 0.55f else 1f), fontSize = 15.sp, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(6.dp))
                Text(
                    "PRO", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (isPro) J.Mint else J.Amber).padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
            Text(sub, color = J.TextDim, fontSize = 12.sp)
        }
        Spacer(Modifier.width(8.dp))
        if (!isPro) Icon(Icons.Filled.Lock, null, tint = J.Amber, modifier = Modifier.size(18.dp).padding(end = 2.dp))
        Switch(
            checked = usable && value,
            onCheckedChange = { v: Boolean -> if (usable) onChange(v) else if (!isPro) onOpenPro() },
            enabled = !soon,
            colors = SwitchDefaults.colors(checkedTrackColor = J.Green, checkedThumbColor = Color.White, uncheckedTrackColor = J.Surface),
        )
    }
    if (!last) HorizontalDivider(color = J.Stroke, modifier = Modifier.padding(horizontal = 16.dp))
}

@android.annotation.SuppressLint("MissingPermission")
@Composable
private fun CarPicker(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val devices = remember {
        runCatching {
            ctx.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter?.bondedDevices?.map { (it.name ?: it.address) to it.address }
        }.getOrNull().orEmpty().sortedBy { it.first }
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = J.Surface,
        title = { Text("בחר את הרכב") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Jeremy תתחיל לצלם כשהטלפון מתחבר אליו, ותסיים כשהוא מתנתק.", color = J.TextDim, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                if (devices.isEmpty()) Text("לא נמצאו מכשירי Bluetooth מותאמים. חבר קודם את הטלפון לרכב בהגדרות ה־Bluetooth.", color = J.Text)
                devices.forEach { (name, addr) ->
                    Text(name, color = J.Text, fontSize = 16.sp, modifier = Modifier.fillMaxWidth().clickable {
                        SettingsStore.update { it.copy(carBtAddress = addr, carBtName = name) }; onDismiss()
                    }.padding(vertical = 12.dp))
                }
            }
        },
        confirmButton = { TextButton({ SettingsStore.update { it.copy(carBtAddress = null, carBtName = null) }; onDismiss() }) { Text("כבה") } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun SosDialog(st: com.jeremy.dashcam.data.AppSettings, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(st.sosName) }
    var number by remember { mutableStateOf(st.sosNumber) }
    var secs by remember { mutableStateOf(st.sosSeconds) }
    var g by remember { mutableStateOf(st.sosMinG) }
    var on by remember { mutableStateOf(st.sosEnabled || st.sosNumber.isBlank()) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = J.Surface,
        title = { Text("התראת חירום") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("אחרי מכה חזקה יופיע מסך אדום עם ספירה לאחור. אם לא תלחץ \"אני בסדר\", Jeremy תחייג אוטומטית למספר הזה.", color = J.TextDim, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("פעיל", color = J.Text, modifier = Modifier.weight(1f))
                    Switch(on, { on = it }, colors = SwitchDefaults.colors(checkedTrackColor = J.Green))
                }
                OutlinedTextField(name, { name = it }, label = { Text("שם איש הקשר") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    number, { number = it }, label = { Text("מספר טלפון") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
                )
                Text("המתנה לפני חיוג", color = J.Text)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60).forEach { v -> ChoiceChip("$v שנ׳", secs == v) { secs = v } }
                }
                Text("עוצמת מכה שמפעילה", color = J.Text)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2.5f to "רגישה", 3.5f to "בינונית", 5f to "חזקה בלבד").forEach { (v, l) -> ChoiceChip(l, g == v) { g = v } }
                }
                val ctx = LocalContext.current
                TextButton({
                    com.jeremy.dashcam.service.DashcamService.instance?.testSos(name, number)
                        ?: android.widget.Toast.makeText(ctx, "הפעל נסיעה כדי לבדוק", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("בדיקה (בלי חיוג)", color = J.Amber) }
            }
        },
        confirmButton = {
            TextButton({
                SettingsStore.update { it.copy(sosName = name.trim(), sosNumber = number.trim(), sosSeconds = secs, sosMinG = g, sosEnabled = on && number.isNotBlank()) }
                onDismiss()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * In-app test report: the user marks what worked / didn't, adds notes, and the app bundles that with an
 * automatic snapshot (version, device, settings) into a text file to share back for diagnosis.
 */
@Composable
private fun TestReportDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val items = listOf(
        "music" to "מוזיקה לא נקטעת בזמן צילום",
        "audio" to "יש קול בסרטון השמור",
        "rotation" to "סיבוב הצילום נכון (עוקב/נעול)",
        "screen" to "המסך נשאר דלוק בנסיעה",
        "saver" to "מצב חיסכון — איכות וחום סבירים",
        "thermal" to "מגן חום נכנס כשהתחמם (צ׳יפ \"חם\")",
        "aiscan" to "סריקת AI בסוף — נוצרו אירועי AI",
        "event" to "זיהוי מכה / כפתור אירוע עובד",
        "share" to "שיתוף אירוע עובד",
        "install" to "התקנה/עדכון בלי בעיות",
    )
    // 0 = not tested, 1 = worked, 2 = failed
    val marks = remember { androidx.compose.runtime.mutableStateMapOf<String, Int>() }
    var notes by remember { mutableStateOf("") }

    fun buildReport(): String {
        val s = SettingsStore.current
        val p = com.jeremy.dashcam.data.ProStore.current
        val battTemp = runCatching {
            (ctx.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
                ?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1).let { if (it > 0) "%.1f°C".format(it / 10f) else "?" }
        }.getOrDefault("?")
        val sb = StringBuilder()
        sb.appendLine("Jeremy דוח בדיקה")
        sb.appendLine("גרסה: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        sb.appendLine("מכשיר: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} • Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})")
        sb.appendLine("טמפ׳ סוללה כעת: $battTemp")
        sb.appendLine("זמן: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())}")
        sb.appendLine("Pro: ${if (p.isPro) "כן" else "לא"}")
        sb.appendLine("הגדרות: רזולוציה=${s.resolution.name} FPS=${s.fps} שמע=${s.recordAudio} חיסכון=${s.batterySaver} AI-בסוף=${s.postDriveAiScan} זיהוי-חכם=${s.smartDetection} סיבוב=${if (s.lockRotation) "נעול" else "עוקב"} מסך-דלוק=${s.keepScreenOn}")
        sb.appendLine("------")
        items.forEach { (k, label) ->
            val mark = when (marks[k]) { 1 -> "✓ עבד"; 2 -> "✗ לא עבד"; else -> "— לא נבדק" }
            sb.appendLine("$mark — $label")
        }
        sb.appendLine("------")
        sb.appendLine("הערות: ${notes.ifBlank { "—" }}")
        return sb.toString()
    }

    fun share() {
        runCatching {
            val f = java.io.File(ctx.cacheDir, "jeremy_test_report_${System.currentTimeMillis()}.txt")
            f.writeText(buildReport())
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                putExtra(android.content.Intent.EXTRA_TEXT, "דוח בדיקה — Jeremy")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(android.content.Intent.createChooser(send, "שתף דוח בדיקה"))
        }.onFailure { android.widget.Toast.makeText(ctx, "לא ניתן לשתף את הדוח", android.widget.Toast.LENGTH_LONG).show() }
    }

    AlertDialog(
        onDismissRequest = onDismiss, containerColor = J.Surface,
        title = { Text("דוח בדיקה") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("סמן מה עבד ומה לא (לחיצה מחליפה: עבד → לא עבד → לא נבדק), הוסף הערות, ולחץ \"שתף\" כדי לשלוח אליי. הגרסה, המכשיר וההגדרות נוספים אוטומטית.",
                    color = J.TextDim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                items.forEach { (k, label) ->
                    val m = marks[k] ?: 0
                    val color = when (m) { 1 -> J.Green; 2 -> J.Red; else -> J.TextDim }
                    val mark = when (m) { 1 -> "✓"; 2 -> "✗"; else -> "—" }
                    Row(
                        Modifier.fillMaxWidth().clickable { marks[k] = (m + 1) % 3 }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                            Text(mark, color = color, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(label, color = J.Text, fontSize = 14.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(notes, { notes = it }, label = { Text("הערות") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            }
        },
        confirmButton = { TextButton({ share() }) { Text("שתף") } },
        dismissButton = { TextButton(onDismiss) { Text("סגור") } },
    )
}

/** Shares ALL saved drive logs (every drive's telemetry CSV + events log) in one go. */
private fun shareLastDriveLog(ctx: android.content.Context) {
    val files = runCatching {
        java.io.File(ctx.filesDir, "drivelogs").listFiles()?.filter { it.isFile && it.exists() }
            ?.sortedByDescending { it.lastModified() }.orEmpty()
    }.getOrDefault(emptyList())
    if (files.isEmpty()) { android.widget.Toast.makeText(ctx, "עדיין אין נתוני נסיעה — צא לנסיעה קודם", android.widget.Toast.LENGTH_LONG).show(); return }
    runCatching {
        val uris = ArrayList(files.map { androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", it) })
        val send = android.content.Intent(if (uris.size > 1) android.content.Intent.ACTION_SEND_MULTIPLE else android.content.Intent.ACTION_SEND).apply {
            type = "text/*"
            if (uris.size > 1) putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, uris)
            else putExtra(android.content.Intent.EXTRA_STREAM, uris[0])
            putExtra(android.content.Intent.EXTRA_TEXT, "נתוני נסיעות — Jeremy (${files.count { it.name.endsWith(".csv") }} נסיעות)")
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(android.content.Intent.createChooser(send, "שתף נתוני נסיעות").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { android.widget.Toast.makeText(ctx, "לא ניתן לשתף", android.widget.Toast.LENGTH_LONG).show() }
}

@Composable
private fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text, color = if (selected) J.Mint else J.Text, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (selected) J.Green.copy(alpha = 0.22f) else J.Card)
            .border(1.dp, if (selected) J.Green else J.Stroke, RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

