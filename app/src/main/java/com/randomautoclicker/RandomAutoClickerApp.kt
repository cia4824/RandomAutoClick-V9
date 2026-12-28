package com.randomautoclicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import rikka.shizuku.Shizuku

object ClickerPreferences {
    private const val PREFS_NAME = "random_auto_clicker_prefs_v2"
    private const val KEY_APP_MODE = "app_mode"
    private const val KEY_MACRO_STEPS = "macro_steps"
    private const val KEY_MIN_INTERVAL = "min_interval_ms"
    private const val KEY_MAX_INTERVAL = "max_interval_ms"
    private const val KEY_RADIUS = "random_radius_px"
    private const val KEY_MIN_HOLD = "min_hold_ms"
    private const val KEY_MAX_HOLD = "max_hold_ms"
    private const val KEY_RANDOM_ORDER = "random_point_order"
    private const val KEY_STOP_MODE = "stop_mode"
    private const val KEY_START_DELAY = "start_delay_sec"
    private const val KEY_RUN_DURATION = "run_duration_sec"
    private const val KEY_STOP_CYCLES = "stop_cycles"
    private const val KEY_ANTI_DETECT = "anti_detection_enabled"
    private const val KEY_ANTI_INT_JITTER = "anti_detect_interval_jitter_ms"
    private const val KEY_ANTI_RADIUS = "anti_detect_radius_px"
    private const val KEY_ANTI_HOLD_JITTER = "anti_detect_hold_jitter_ms"
    private const val KEY_TRIGGER_ENABLED = "floating_trigger_enabled"
    private const val KEY_TRIGGER_SIZE = "floating_trigger_size_dp"
    private const val KEY_TRIGGER_MODE = "floating_trigger_mode"
    private const val KEY_TRIGGER_LOCKED = "floating_trigger_locked"
    private const val KEY_TRIGGERS_JSON = "floating_triggers_json_v1"
    private const val KEY_BAR_VISIBLE = "floating_bar_visible"
    private const val KEY_BAR_COLLAPSED = "floating_bar_collapsed"
    private const val KEY_RECORD_ON_RUN = "record_on_run_enabled"
    private const val KEY_TOUCH_ENGINE = "touch_engine"

    const val ENGINE_ACCESSIBILITY = "accessibility"
    const val ENGINE_SHIZUKU = "shizuku"

    const val APP_MODE_STANDARD = "standard"
    const val APP_MODE_MACRO = "macro"

    const val TRIGGER_MODE_HOLD = "hold"
    const val TRIGGER_MODE_TAP = "tap"
    const val TRIGGER_MODE_TOGGLE = "toggle"

    const val MODE_INFINITE = "infinite"
    const val MODE_DURATION = "duration"
    const val MODE_CYCLES = "cycles"

    const val MIN_INTERVAL_MS = 0L
    const val MIN_HOLD_MS = 10L
    const val MAX_STEPS = 15
    const val MAX_TRIGGERS = 4
    const val MIN_TRIGGER_SIZE_DP = 40
    const val MAX_TRIGGER_SIZE_DP = 130

    const val DEFAULT_APP_MODE = "standard"
    const val DEFAULT_MACRO_STEPS_RAW = "15,15,15,25;110,110,15,25"
    const val DEFAULT_MIN_INTERVAL = 400L
    const val DEFAULT_MAX_INTERVAL = 1200L
    const val DEFAULT_RADIUS = 38f
    const val DEFAULT_MIN_HOLD = 15L
    const val DEFAULT_MAX_HOLD = 25L
    const val DEFAULT_RANDOM_ORDER = false
    const val DEFAULT_STOP_MODE = "infinite"
    const val DEFAULT_START_DELAY = 0L
    const val DEFAULT_RUN_DURATION = 300L
    const val DEFAULT_STOP_CYCLES = 10L
    const val DEFAULT_ANTI_DETECT = true
    const val DEFAULT_ANTI_INT_JITTER = 12L
    const val DEFAULT_ANTI_RADIUS = 4f
    const val DEFAULT_ANTI_HOLD_JITTER = 5L
    const val DEFAULT_TRIGGER_ENABLED = true
    const val DEFAULT_TRIGGER_SIZE = 70
    const val DEFAULT_TRIGGER_MODE = "hold"
    const val DEFAULT_TRIGGER_LOCKED = false
    const val DEFAULT_TRIGGERS_JSON = "[{\"id\":\"trig-1\",\"name\":\"MACRO\",\"enabled\":true,\"sizePx\":70,\"mode\":\"hold\",\"locked\":false,\"macroProfileId\":\"preset-105-10\"}]"
    const val DEFAULT_BAR_VISIBLE = true
    const val DEFAULT_BAR_COLLAPSED = false
    const val DEFAULT_RECORD_ON_RUN = false
    const val DEFAULT_TOUCH_ENGINE = "accessibility"

    data class NormalizedPoint(
        val x: Float,
        val y: Float
    ) {
        fun clamped(): NormalizedPoint = NormalizedPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
    }

    data class TriggerSlot(
        val id: String,
        val name: String,
        val enabled: Boolean,
        val sizeDp: Int,
        val mode: String,
        val locked: Boolean,
        val macroProfileId: String? = null,
        val posX: Int = -1,
        val posY: Int = -1
    ) {
        fun normalized(index: Int): TriggerSlot {
            val safeId = id.trim().ifEmpty { "trig-${index + 1}" }
            val fallbackName = if (index == 0) "MACRO" else "NUT ${index + 1}"
            val safeName = name.trim().ifEmpty { fallbackName }.take(12)
            val safeSize = sizeDp.coerceIn(MIN_TRIGGER_SIZE_DP, MAX_TRIGGER_SIZE_DP)
            val safeMode = when (mode) {
                TRIGGER_MODE_TAP, TRIGGER_MODE_TOGGLE -> mode
                else -> TRIGGER_MODE_HOLD
            }
            val safeProfileId = macroProfileId?.trim()?.takeIf { it.isNotEmpty() }
            return TriggerSlot(safeId, safeName, enabled, safeSize, safeMode, locked, safeProfileId, posX, posY)
        }
    }

    data class MacroStep(
        val minDelayMs: Long,
        val maxDelayMs: Long,
        val minHoldMs: Long,
        val maxHoldMs: Long
    ) {
        fun normalized(): MacroStep {
            val minD = minDelayMs.coerceIn(MIN_INTERVAL_MS, 60000L)
            val maxD = maxDelayMs.coerceIn(minD, 60000L)
            val minH = minHoldMs.coerceIn(MIN_HOLD_MS, 2000L)
            val maxH = maxHoldMs.coerceIn(minH, 2000L)
            return MacroStep(minD, maxD, minH, maxH)
        }
    }

    data class Config(
        val appMode: String,
        val macroSteps: List<MacroStep>,
        val minIntervalMs: Long,
        val maxIntervalMs: Long,
        val radiusPx: Float,
        val minHoldMs: Long,
        val maxHoldMs: Long,
        val randomPointOrder: Boolean,
        val stopMode: String,
        val startDelaySec: Long,
        val runDurationSec: Long,
        val stopCycles: Long,
        val antiDetectionEnabled: Boolean,
        val antiDetectIntervalJitterMs: Long,
        val antiDetectRadiusPx: Float,
        val antiDetectHoldJitterMs: Long,
        val floatingTriggerEnabled: Boolean,
        val floatingTriggerSizeDp: Int,
        val floatingTriggerMode: String,
        val floatingTriggerLocked: Boolean,
        val floatingBarVisible: Boolean,
        val floatingBarCollapsed: Boolean,
        val floatingTriggers: List<TriggerSlot>,
        val recordOnRunEnabled: Boolean,
        val touchEngine: String = ENGINE_ACCESSIBILITY
    ) {
        fun isMacroMode(): Boolean = appMode == APP_MODE_MACRO
        fun effectiveRadiusPx(): Float =
            if (antiDetectionEnabled) max(radiusPx, antiDetectRadiusPx) else radiusPx
    }

    fun defaultMacroSteps(): List<MacroStep> = parseMacroSteps(DEFAULT_MACRO_STEPS_RAW)

    fun parseMacroSteps(raw: String): List<MacroStep> {
        val parsed = raw.split(";").mapNotNull { token ->
            val parts = token.trim().split(",")
            if (parts.size < 4) return@mapNotNull null
            val minD = parts[0].toLongOrNull() ?: return@mapNotNull null
            val maxD = parts[1].toLongOrNull() ?: minD
            val minH = parts[2].toLongOrNull() ?: 15L
            val maxH = parts[3].toLongOrNull() ?: max(minH, 25L)
            MacroStep(minD, maxD, minH, maxH).normalized()
        }.take(MAX_STEPS)
        return if (parsed.isNotEmpty()) parsed else listOf(
            MacroStep(15L, 15L, 15L, 25L),
            MacroStep(110L, 110L, 15L, 25L)
        )
    }

    fun serializeMacroSteps(steps: List<MacroStep>): String {
        val safe = (if (steps.isEmpty()) defaultMacroSteps() else steps).take(MAX_STEPS)
        return safe.joinToString(";") { s ->
            val n = s.normalized()
            "${n.minDelayMs},${n.maxDelayMs},${n.minHoldMs},${n.maxHoldMs}"
        }
    }

    private fun triggersToJson(list: List<TriggerSlot>): String {
        val arr = JSONArray()
        list.take(MAX_TRIGGERS).forEachIndexed { idx, raw ->
            val s = raw.normalized(idx)
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("enabled", s.enabled)
                put("sizePx", s.sizeDp)
                put("mode", s.mode)
                put("locked", s.locked)
                if (s.macroProfileId != null) put("macroProfileId", s.macroProfileId)
                put("posX", s.posX)
                put("posY", s.posY)
            })
        }
        return arr.toString()
    }

    private fun parseTriggersJson(raw: String, fallbackSlot: TriggerSlot): List<TriggerSlot> {
        val parsed = runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<TriggerSlot>()
            for (i in 0 until minOf(arr.length(), MAX_TRIGGERS)) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "trig-${i + 1}")
                val name = o.optString("name", if (i == 0) "MACRO" else "NUT ${i + 1}")
                val enabled = o.optBoolean("enabled", true)
                val sizeDp = o.optInt("sizePx", o.optInt("sizeDp", DEFAULT_TRIGGER_SIZE))
                val mode = o.optString("mode", TRIGGER_MODE_HOLD)
                val locked = o.optBoolean("locked", false)
                val macroId = if (o.isNull("macroProfileId")) null else o.optString("macroProfileId", "").ifBlank { null }
                val posX = o.optInt("posX", -1)
                val posY = o.optInt("posY", -1)
                list.add(TriggerSlot(id, name, enabled, sizeDp, mode, locked, macroId, posX, posY).normalized(i))
            }
            list
        }.getOrElse { emptyList() }
        return if (parsed.isNotEmpty()) parsed else listOf(fallbackSlot.normalized(0))
    }

    private fun ensureAtLeastOneEnabled(list: List<TriggerSlot>, barVisible: Boolean): List<TriggerSlot> {
        if (list.isEmpty()) return listOf(TriggerSlot("trig-1", "MACRO", true, DEFAULT_TRIGGER_SIZE, TRIGGER_MODE_HOLD, false))
        if (!barVisible && list.none { it.enabled }) {
            return list.mapIndexed { idx, slot -> if (idx == 0) slot.copy(enabled = true) else slot }
        }
        return list
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun safeLong(p: SharedPreferences, key: String, def: Long): Long =
        runCatching { p.getLong(key, def) }.getOrElse { def }

    private fun safeFloat(p: SharedPreferences, key: String, def: Float): Float =
        runCatching { p.getFloat(key, def) }.getOrElse { def }

    private fun safeBool(p: SharedPreferences, key: String, def: Boolean): Boolean =
        runCatching { p.getBoolean(key, def) }.getOrElse { def }

    private fun safeInt(p: SharedPreferences, key: String, def: Int): Int =
        runCatching { p.getInt(key, def) }.getOrElse { def }

    private fun safeStr(p: SharedPreferences, key: String, def: String): String =
        runCatching { p.getString(key, def) ?: def }.getOrElse { def }

    fun load(context: Context): Config {
        val p = prefs(context)
        val appMode = if (safeStr(p, KEY_APP_MODE, DEFAULT_APP_MODE) == APP_MODE_MACRO) APP_MODE_MACRO else APP_MODE_STANDARD
        val macroSteps = parseMacroSteps(safeStr(p, KEY_MACRO_STEPS, DEFAULT_MACRO_STEPS_RAW))
        val minInt = safeLong(p, KEY_MIN_INTERVAL, DEFAULT_MIN_INTERVAL).coerceAtLeast(MIN_INTERVAL_MS)
        val maxInt = safeLong(p, KEY_MAX_INTERVAL, DEFAULT_MAX_INTERVAL).coerceAtLeast(minInt)
        val minHold = safeLong(p, KEY_MIN_HOLD, DEFAULT_MIN_HOLD).coerceAtLeast(MIN_HOLD_MS)
        val maxHold = safeLong(p, KEY_MAX_HOLD, DEFAULT_MAX_HOLD).coerceAtLeast(minHold)
        val radius = safeFloat(p, KEY_RADIUS, DEFAULT_RADIUS).coerceIn(0f, 250f)
        val order = safeBool(p, KEY_RANDOM_ORDER, DEFAULT_RANDOM_ORDER)
        val stopMode = safeStr(p, KEY_STOP_MODE, DEFAULT_STOP_MODE)
        val startDelay = safeLong(p, KEY_START_DELAY, DEFAULT_START_DELAY).coerceIn(0L, 3600L)
        val duration = safeLong(p, KEY_RUN_DURATION, DEFAULT_RUN_DURATION).coerceIn(1L, 86400L)
        val cycles = safeLong(p, KEY_STOP_CYCLES, DEFAULT_STOP_CYCLES).coerceIn(1L, 99999L)
        val antiDetect = safeBool(p, KEY_ANTI_DETECT, DEFAULT_ANTI_DETECT)
        val antiIntJitter = safeLong(p, KEY_ANTI_INT_JITTER, DEFAULT_ANTI_INT_JITTER).coerceIn(0L, 500L)
        val antiRad = safeFloat(p, KEY_ANTI_RADIUS, DEFAULT_ANTI_RADIUS).coerceIn(0f, 100f)
        val antiHoldJitter = safeLong(p, KEY_ANTI_HOLD_JITTER, DEFAULT_ANTI_HOLD_JITTER).coerceIn(0L, 300L)
        val triggerEnabled = safeBool(p, KEY_TRIGGER_ENABLED, DEFAULT_TRIGGER_ENABLED)
        val triggerSize = safeInt(p, KEY_TRIGGER_SIZE, DEFAULT_TRIGGER_SIZE).coerceIn(MIN_TRIGGER_SIZE_DP, MAX_TRIGGER_SIZE_DP)
        val rawTriggerMode = safeStr(p, KEY_TRIGGER_MODE, DEFAULT_TRIGGER_MODE)
        val triggerMode = when (rawTriggerMode) {
            TRIGGER_MODE_TAP, TRIGGER_MODE_TOGGLE -> rawTriggerMode
            else -> TRIGGER_MODE_HOLD
        }
        val triggerLocked = safeBool(p, KEY_TRIGGER_LOCKED, DEFAULT_TRIGGER_LOCKED)
        val barVisible = safeBool(p, KEY_BAR_VISIBLE, DEFAULT_BAR_VISIBLE)
        val barCollapsed = safeBool(p, KEY_BAR_COLLAPSED, DEFAULT_BAR_COLLAPSED)
        val recordOnRun = safeBool(p, KEY_RECORD_ON_RUN, DEFAULT_RECORD_ON_RUN)
        val rawEngine = safeStr(p, KEY_TOUCH_ENGINE, DEFAULT_TOUCH_ENGINE)
        val touchEngine = if (rawEngine == ENGINE_SHIZUKU) ENGINE_SHIZUKU else ENGINE_ACCESSIBILITY

        val fallbackSlot = TriggerSlot("trig-1", "MACRO", triggerEnabled, triggerSize, triggerMode, triggerLocked)
        val rawTriggersJson = safeStr(p, KEY_TRIGGERS_JSON, DEFAULT_TRIGGERS_JSON)
        val triggers = ensureAtLeastOneEnabled(parseTriggersJson(rawTriggersJson, fallbackSlot), barVisible)
        val first = triggers.first()

        return Config(
            appMode, macroSteps,
            minInt, maxInt, radius, minHold, maxHold, order,
            stopMode, startDelay, duration, cycles,
            antiDetect, antiIntJitter, antiRad, antiHoldJitter,
            first.enabled, first.sizeDp, first.mode, first.locked,
            barVisible, barCollapsed, triggers, recordOnRun, touchEngine
        )
    }

    fun save(
        context: Context,
        rawAppMode: String,
        rawMacroSteps: List<MacroStep>,
        rawMinInt: Long,
        rawMaxInt: Long,
        rawRadius: Float,
        rawMinHold: Long,
        rawMaxHold: Long,
        randomOrder: Boolean,
        rawStopMode: String,
        rawStartDelaySec: Long,
        rawDurationSec: Long,
        rawStopCycles: Long,
        antiDetect: Boolean,
        rawAntiIntJitter: Long,
        rawAntiRadius: Float,
        rawAntiHoldJitter: Long,
        triggerEnabled: Boolean,
        rawTriggerSizeDp: Int,
        rawTriggerMode: String,
        triggerLocked: Boolean,
        barVisible: Boolean = true,
        barCollapsed: Boolean = false,
        rawTriggers: List<TriggerSlot>? = null,
        recordOnRun: Boolean? = null
    ): Config {
        val prev = load(context)
        val appMode = if (rawAppMode == APP_MODE_MACRO) APP_MODE_MACRO else APP_MODE_STANDARD
        val cleanSteps = (if (rawMacroSteps.isEmpty()) defaultMacroSteps() else rawMacroSteps)
            .take(MAX_STEPS)
            .map { it.normalized() }
        val minInt = rawMinInt.coerceAtLeast(MIN_INTERVAL_MS)
        val maxInt = rawMaxInt.coerceAtLeast(minInt)
        val minHold = rawMinHold.coerceAtLeast(MIN_HOLD_MS)
        val maxHold = rawMaxHold.coerceAtLeast(minHold)
        val radius = rawRadius.coerceIn(0f, 250f)
        val stopMode = when (rawStopMode) {
            MODE_DURATION, MODE_CYCLES -> rawStopMode
            else -> MODE_INFINITE
        }
        val startDelay = rawStartDelaySec.coerceIn(0L, 3600L)
        val duration = rawDurationSec.coerceIn(1L, 86400L)
        val cycles = rawStopCycles.coerceIn(1L, 99999L)
        val antiIntJitter = rawAntiIntJitter.coerceIn(0L, 500L)
        val antiRad = rawAntiRadius.coerceIn(0f, 100f)
        val antiHoldJitter = rawAntiHoldJitter.coerceIn(0L, 300L)
        val cleanTriggersSource = rawTriggers ?: prev.floatingTriggers.mapIndexed { idx, slot ->
            if (idx == 0) slot.copy(
                enabled = triggerEnabled,
                sizeDp = rawTriggerSizeDp,
                mode = rawTriggerMode,
                locked = triggerLocked
            ) else slot
        }
        val cleanTriggers = ensureAtLeastOneEnabled(
            cleanTriggersSource.take(MAX_TRIGGERS).mapIndexed { idx, s -> s.normalized(idx) },
            barVisible
        )
        val first = cleanTriggers.first()
        val finalRecordOnRun = recordOnRun ?: prev.recordOnRunEnabled
        val finalEngine = prev.touchEngine

        prefs(context).edit()
            .putString(KEY_APP_MODE, appMode)
            .putString(KEY_MACRO_STEPS, serializeMacroSteps(cleanSteps))
            .putLong(KEY_MIN_INTERVAL, minInt)
            .putLong(KEY_MAX_INTERVAL, maxInt)
            .putFloat(KEY_RADIUS, radius)
            .putLong(KEY_MIN_HOLD, minHold)
            .putLong(KEY_MAX_HOLD, maxHold)
            .putBoolean(KEY_RANDOM_ORDER, randomOrder)
            .putString(KEY_STOP_MODE, stopMode)
            .putLong(KEY_START_DELAY, startDelay)
            .putLong(KEY_RUN_DURATION, duration)
            .putLong(KEY_STOP_CYCLES, cycles)
            .putBoolean(KEY_ANTI_DETECT, antiDetect)
            .putLong(KEY_ANTI_INT_JITTER, antiIntJitter)
            .putFloat(KEY_ANTI_RADIUS, antiRad)
            .putLong(KEY_ANTI_HOLD_JITTER, antiHoldJitter)
            .putBoolean(KEY_TRIGGER_ENABLED, first.enabled)
            .putInt(KEY_TRIGGER_SIZE, first.sizeDp)
            .putString(KEY_TRIGGER_MODE, first.mode)
            .putBoolean(KEY_TRIGGER_LOCKED, first.locked)
            .
