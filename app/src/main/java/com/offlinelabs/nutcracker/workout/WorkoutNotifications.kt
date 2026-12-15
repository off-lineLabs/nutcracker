package com.offlinelabs.nutcracker.workout

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import com.offlinelabs.nutcracker.MainActivity
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.ui.components.form.formatDecimal
import com.offlinelabs.nutcracker.ui.theme.BrandGold
import com.offlinelabs.nutcracker.ui.theme.BrandNavyLight
import com.offlinelabs.nutcracker.ui.theme.BrandRed

/** The buttons the notification can show; each maps to one controller call in the service. */
enum class WorkoutNotificationAction { DONE, START, ADD_15, PAUSE, RESUME }

/** Which colour the (pre-36) colourized notification gets. */
enum class WorkoutNotificationTone { ACTIVE, REST, EXTRA_REST, COMPLETE, PAUSED }

/**
 * What the notification shows for a [WorkoutState]: pure data, so the mapping is unit-testable.
 * [chronometerWhen] != null means a system chronometer: counting down to it when [countDown],
 * else up from it.
 */
data class WorkoutNotificationContent(
    val title: String,
    val text: String?,
    val subText: String,
    val chronometerWhen: Long?,
    val countDown: Boolean,
    val actions: List<WorkoutNotificationAction>,
    val tone: WorkoutNotificationTone,
    /** Short text for the API 36 status-bar chip (null: let the chip show the chronometer). */
    val criticalText: String?
)

/** The strings the mapping needs, injectable so tests don't need resources. */
class WorkoutNotificationStrings(
    val setTitle: (number: Int, total: Int, name: String) -> String,
    val resting: (upNext: String) -> String,
    val extraRest: String,
    val complete: String,
    val completeShort: String,
    val reps: (Int) -> String,
    val minutes: (Int) -> String,
    val kg: (String) -> String,
    val join: (String, String) -> String,
    val paused: String
) {
    companion object {
        fun from(context: Context) = WorkoutNotificationStrings(
            setTitle = { n, total, name ->
                context.getString(
                    R.string.workout_set_with_name,
                    context.getString(R.string.workout_set_label, n, total),
                    name
                )
            },
            resting = { context.getString(R.string.notification_workout_resting, it) },
            extraRest = context.getString(R.string.workout_status_extra_rest),
            complete = context.getString(R.string.workout_routine_complete),
            completeShort = context.getString(R.string.workout_done),
            reps = { "$it ${context.getString(R.string.reps_unit)}" },
            minutes = { "$it ${context.getString(R.string.min_unit)}" },
            kg = { "$it ${context.getString(R.string.kg_unit)}" },
            join = { a, b -> context.getString(R.string.workout_set_with_name, a, b) },
            paused = context.getString(R.string.workout_paused)
        )
    }
}

/** Ask for POST_NOTIFICATIONS only on API 33+, when it isn't granted and we haven't asked before. */
fun shouldRequestNotificationPermission(sdkInt: Int, granted: Boolean, alreadyAsked: Boolean): Boolean =
    sdkInt >= Build.VERSION_CODES.TIRAMISU && !granted && !alreadyAsked

object WorkoutNotifications {
    const val CHANNEL_ID = "workout_timer"
    const val NOTIFICATION_ID = 4201
    const val EXTRA_OPEN_WORKOUT = "com.offlinelabs.nutcracker.extra.OPEN_WORKOUT"

    // Theme brand colours (the notification has no Compose theme to read roles from)
    private val COLOR_ACTIVE get() = BrandNavyLight.toArgb()
    private val COLOR_REST get() = BrandGold.toArgb()
    private val COLOR_EXTRA_REST get() = BrandRed.toArgb()

    private const val REQUEST_CONTENT = 1
    private const val REQUEST_DONE = 11
    private const val REQUEST_START = 13
    private const val REQUEST_ADD_15 = 14
    private const val REQUEST_PAUSE = 15
    private const val REQUEST_RESUME = 16

    fun createChannel(context: Context) {
        // Alerts are played by the service, so the channel itself is silent
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_workout),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_workout_description)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** "8 reps · 62.5 kg", "12 min" or "8 reps": the values the user acknowledges with Done. */
    internal fun valuesText(state: WorkoutState, now: Long, strings: WorkoutNotificationStrings): String? {
        val item = state.currentItem ?: return null
        return when (item.type) {
            ExerciseType.STRENGTH ->
                strings.join(strings.reps(state.currentReps), strings.kg(formatDecimal(state.currentWeight)))
            ExerciseType.BODYWEIGHT -> strings.reps(state.currentReps)
            ExerciseType.CARDIO -> strings.minutes(
                if (state.phase == WorkoutPhaseKind.ACTIVE) state.currentMinutes(now) else state.currentReps
            )
        }
    }

    fun content(state: WorkoutState, now: Long, strings: WorkoutNotificationStrings): WorkoutNotificationContent {
        val item = state.currentItem
        val label = state.setLabel
        val setTitle = if (item != null && label != null) strings.setTitle(label.number, label.total, item.name) else ""
        val values = valuesText(state, now, strings)
        return when {
            // Frozen: no chronometer (it can't be stopped), just what is paused and Resume
            state.isPaused -> WorkoutNotificationContent(
                title = strings.paused,
                text = when {
                    state.phase == WorkoutPhaseKind.COMPLETE -> strings.complete
                    state.phase == WorkoutPhaseKind.REST -> strings.resting(setTitle)
                    values != null && setTitle.isNotEmpty() -> strings.join(setTitle, values)
                    else -> setTitle.ifEmpty { null }
                },
                subText = state.routineName,
                chronometerWhen = null,
                countDown = false,
                actions = listOf(WorkoutNotificationAction.RESUME),
                tone = WorkoutNotificationTone.PAUSED,
                criticalText = strings.paused
            )
            state.phase == WorkoutPhaseKind.COMPLETE -> WorkoutNotificationContent(
                title = strings.complete,
                text = null,
                subText = state.routineName,
                chronometerWhen = null,
                countDown = false,
                actions = emptyList(),
                tone = WorkoutNotificationTone.COMPLETE,
                criticalText = strings.completeShort
            )
            state.phase == WorkoutPhaseKind.ACTIVE -> WorkoutNotificationContent(
                title = setTitle,
                text = values,
                subText = state.routineName,
                // Shifted by the phase's finished pauses, so the count-up skips them
                chronometerWhen = state.phaseClockOrigin,
                countDown = false,
                actions = listOf(WorkoutNotificationAction.DONE, WorkoutNotificationAction.PAUSE),
                tone = WorkoutNotificationTone.ACTIVE,
                criticalText = null
            )
            state.isExtraRest -> WorkoutNotificationContent(
                title = strings.extraRest,
                text = if (values != null && setTitle.isNotEmpty()) strings.join(setTitle, values) else values,
                subText = state.routineName,
                chronometerWhen = state.restOverAt,
                countDown = false,
                actions = listOf(WorkoutNotificationAction.START, WorkoutNotificationAction.PAUSE),
                tone = WorkoutNotificationTone.EXTRA_REST,
                criticalText = null
            )
            else -> WorkoutNotificationContent(
                title = strings.resting(setTitle),
                text = values,
                subText = state.routineName,
                chronometerWhen = state.restOverAt,
                countDown = true,
                actions = listOf(WorkoutNotificationAction.START, WorkoutNotificationAction.ADD_15, WorkoutNotificationAction.PAUSE),
                tone = WorkoutNotificationTone.REST,
                criticalText = null
            )
        }
    }

    fun build(context: Context, state: WorkoutState, now: Long = System.currentTimeMillis()): Notification =
        build(context, content(state, now, WorkoutNotificationStrings.from(context)))

    fun build(context: Context, content: WorkoutNotificationContent): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_workout)
            .setContentTitle(content.title)
            .setContentText(content.text)
            .setSubText(content.subText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(contentIntent(context))
        val chronometerWhen = content.chronometerWhen
        if (chronometerWhen != null) {
            builder.setWhen(chronometerWhen)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(content.countDown)
        } else {
            builder.setShowWhen(false)
        }
        content.actions.forEach { action ->
            builder.addAction(0, actionLabel(context, action), actionIntent(context, action))
        }
        if (Build.VERSION.SDK_INT >= 36) {
            // Promoted (Live Update) notifications must not be colourized
            builder.setRequestPromotedOngoing(true)
            content.criticalText?.let { builder.setShortCriticalText(it) }
        } else {
            builder.setColorized(true).setColor(
                when (content.tone) {
                    WorkoutNotificationTone.ACTIVE, WorkoutNotificationTone.COMPLETE, WorkoutNotificationTone.PAUSED -> COLOR_ACTIVE
                    WorkoutNotificationTone.REST -> COLOR_REST
                    WorkoutNotificationTone.EXTRA_REST -> COLOR_EXTRA_REST
                }
            )
        }
        return builder.build()
    }

    /** Opens MainActivity on the workout screen. */
    fun contentIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_CONTENT,
        Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_OPEN_WORKOUT, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun actionLabel(context: Context, action: WorkoutNotificationAction): String = context.getString(
        when (action) {
            WorkoutNotificationAction.DONE -> R.string.workout_done
            WorkoutNotificationAction.START -> R.string.workout_start_set
            WorkoutNotificationAction.ADD_15 -> R.string.workout_rest_plus
            WorkoutNotificationAction.PAUSE -> R.string.workout_pause
            WorkoutNotificationAction.RESUME -> R.string.workout_resume
        }
    )

    private fun actionIntent(context: Context, action: WorkoutNotificationAction): PendingIntent {
        val (name, code) = when (action) {
            WorkoutNotificationAction.DONE -> WorkoutTimerService.ACTION_DONE to REQUEST_DONE
            WorkoutNotificationAction.START -> WorkoutTimerService.ACTION_START to REQUEST_START
            WorkoutNotificationAction.ADD_15 -> WorkoutTimerService.ACTION_ADD_15 to REQUEST_ADD_15
            WorkoutNotificationAction.PAUSE -> WorkoutTimerService.ACTION_PAUSE to REQUEST_PAUSE
            WorkoutNotificationAction.RESUME -> WorkoutTimerService.ACTION_RESUME to REQUEST_RESUME
        }
        return PendingIntent.getService(
            context,
            code,
            Intent(context, WorkoutTimerService::class.java).setAction(name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
