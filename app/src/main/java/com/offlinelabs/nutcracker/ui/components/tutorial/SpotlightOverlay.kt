package com.offlinelabs.nutcracker.ui.components.tutorial

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import kotlinx.coroutines.delay
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import com.offlinelabs.nutcracker.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints

/** The spotlight slides for 500 ms; the card waits for it (and for a target still registering) before showing. */
private const val SPOTLIGHT_SETTLE_MILLIS = 450L

/** True when animations are turned off in system settings (animator duration scale 0). */
@Composable
private fun rememberTutorialReducedMotion(): Boolean {
    val resolver = androidx.compose.ui.platform.LocalContext.current.contentResolver
    return remember(resolver) {
        android.provider.Settings.Global.getFloat(resolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

@Composable
fun SpotlightOverlay(
    step: TutorialStep?,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    /** Zero-based index and total, for the "2 of 7" counter and Back handling; the counter is hidden if [stepCount] <= 0. */
    stepIndex: Int = 0,
    stepCount: Int = 0,
    /** True while the screen moves to the next step's target: the card hides right away. */
    moving: Boolean = false
) {
    if (step == null) return

    // System Back steps back; on the first step it closes the tutorial like Skip (never leaves the app)
    BackHandler {
        when (tutorialBackAction(stepIndex)) {
            TutorialBack.PREVIOUS_STEP -> onPrevious()
            TutorialBack.CLOSE -> onSkip()
        }
    }
    
    val density = LocalDensity.current
    val tutorialPaneTitle = stringResource(R.string.tutorial_pane_title)
    val scrim = MaterialTheme.colorScheme.scrim
    
    // Animate spotlight position
    val animatedOffset by animateOffsetAsState(
        targetValue = step.targetOffset ?: Offset.Zero,
        animationSpec = tween(500),
        label = "spotlight_offset"
    )
    
    // Animate spotlight size (width and height separately for rectangles)
    val targetSize = step.targetSize
    val animatedWidth by animateDpAsState(
        targetValue = if (targetSize != null) with(density) { targetSize.width.toDp() } else 0.dp,
        animationSpec = tween(500),
        label = "spotlight_width"
    )
    
    val animatedHeight by animateDpAsState(
        targetValue = if (targetSize != null) with(density) { targetSize.height.toDp() } else 0.dp,
        animationSpec = tween(500),
        label = "spotlight_height"
    )
    
    // Extra spotlights don't slide: they fade in once the main one has arrived, and vanish on leaving
    var extrasShown by remember { mutableStateOf(false) }
    val extrasReducedMotion = rememberTutorialReducedMotion()
    LaunchedEffect(stepIndex, step.extraTargets.isNotEmpty()) {
        extrasShown = false
        if (step.extraTargets.isNotEmpty()) {
            if (!extrasReducedMotion) delay(SPOTLIGHT_SETTLE_MILLIS)
            extrasShown = true
        }
    }
    val extrasAlpha by animateFloatAsState(
        targetValue = if (extrasShown) 1f else 0f,
        animationSpec = if (extrasShown) tween(250) else snap(),
        label = "spotlight_extras"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(1000f) // Ensure it's above all content
            // A modal pane for TalkBack: the screen behind is hidden from accessibility while it shows
            .semantics {
                paneTitle = tutorialPaneTitle
                isTraversalGroup = true
            }
    ) {
        // Full-screen pointer blocking layer (blocks ALL interactions except tooltip)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    // Consume all pointer events to block interactions
                    detectTapGestures { /* consume and do nothing */ }
                }
        )
        
        // Semi-transparent overlay with spotlight cutout (only if there's a target)
        if (step.targetOffset != null && step.targetSize != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Enable blend mode support
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
            ) {
                val widthPx = with(density) { animatedWidth.toPx() }
                val heightPx = with(density) { animatedHeight.toPx() }
                val overlayColor = scrim.copy(alpha = 0.7f)
                
                // Draw the full overlay first
                drawRect(
                    color = overlayColor,
                    size = size
                )
                
                // Cut out the spotlight area with rounded corners using blend mode
                if (widthPx > 0 && heightPx > 0) {
                    val cornerRadius = 16.dp.toPx() // Fixed corner radius for clean rounded rectangles
                    
                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = Offset(
                            animatedOffset.x - widthPx / 2,
                            animatedOffset.y - heightPx / 2
                        ),
                        size = androidx.compose.ui.geometry.Size(
                            widthPx,
                            heightPx
                        ),
                        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                        blendMode = BlendMode.Clear
                    )
                }
                // Extra spotlights (e.g. both bonus buttons): fixed, faded in by extrasAlpha
                step.extraTargets.forEach { (center, extraSize) ->
                    drawRoundRect(
                        color = Color.Black.copy(alpha = extrasAlpha),
                        topLeft = Offset(center.x - extraSize.width / 2, center.y - extraSize.height / 2),
                        size = extraSize,
                        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                        blendMode = BlendMode.DstOut
                    )
                }
            }
        } else {
            // For steps without target, show darker overlay to match other steps
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrim.copy(alpha = 0.7f))
            )
        }
        
        // Tooltip content - show for all steps (on top of everything with higher zIndex)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1f) // Higher than the blocking layer
        ) {
            // The card is placed from the step's final target and shown once the spotlight has arrived,
            // so it never jumps or flips sides while the cutout slides (or while a tab target settles)
            val finalOffset = step.targetOffset
            val finalSize = step.targetSize
            val cardKey = Triple(stepIndex, finalOffset, finalSize)
            var settledKey by remember { mutableStateOf<Triple<Int, Offset?, androidx.compose.ui.geometry.Size?>?>(null) }
            val reducedMotion = rememberTutorialReducedMotion()
            LaunchedEffect(cardKey) {
                val wait = if (reducedMotion) 0L else if (finalOffset != null) SPOTLIGHT_SETTLE_MILLIS else 120L
                if (wait > 0L) delay(wait)
                settledKey = cardKey
            }
            val cardSettled = settledKey == cardKey && !moving
            val cardAlpha by animateFloatAsState(
                targetValue = if (cardSettled) 1f else 0f,
                animationSpec = if (cardSettled && !reducedMotion) tween(200) else snap(),
                label = "tutorial_card_alpha"
            )
            TooltipContent(
                step = step,
                onNext = onNext,
                onSkip = onSkip,
                onPrevious = onPrevious,
                // With several spotlights the card centres between them (same row: the main one's y)
                targetOffset = finalOffset?.let { main ->
                    if (step.extraTargets.isEmpty()) main
                    else Offset((main.x + step.extraTargets.sumOf { it.first.x.toDouble() }.toFloat()) / (1 + step.extraTargets.size), main.y)
                } ?: Offset.Zero,
                targetHeightPx = finalSize?.height ?: 0f,
                cardVisible = cardSettled,
                cardAlpha = cardAlpha,
                stepIndex = stepIndex,
                stepCount = stepCount,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}


@Composable
private fun TooltipContent(
    step: TutorialStep,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onPrevious: () -> Unit,
    targetOffset: Offset,
    targetHeightPx: Float,
    cardVisible: Boolean,
    cardAlpha: Float,
    stepIndex: Int,
    stepCount: Int,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val insets = WindowInsets.safeDrawing
    val insetTop = insets.getTop(density).toFloat()
    val insetBottom = insets.getBottom(density).toFloat()
    val hasTarget = step.targetOffset != null
    val marginPx = with(density) { 16.dp.toPx() }
    val spacingPx = with(density) { 24.dp.toPx() }
    val minUsablePx = with(density) { 160.dp.toPx() }
    val maxWidthPx = with(density) { 360.dp.toPx() }
    val minWidthPx = with(density) { 280.dp.toPx() }

    // The card is measured, not guessed: it takes the larger free side of the spotlight, scrolls
    // its content when that is not enough (large fonts, long translations) and sits above or below.
    Layout(
        modifier = modifier,
        content = {
            // Not composed while hidden: no stray clicks, and TalkBack meets the card when it appears
            if (cardVisible || cardAlpha > 0f) {
                Box(modifier = Modifier.graphicsLayer { alpha = cardAlpha }) {
                    TooltipCard(
                        step = step,
                        onNext = onNext,
                        onSkip = onSkip,
                        onPrevious = onPrevious,
                        stepIndex = stepIndex,
                        stepCount = stepCount
                    )
                    if (!cardVisible) {
                        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                    }
                }
            }
        }
    ) { measurables, constraints ->
        if (measurables.isEmpty()) return@Layout layout(constraints.maxWidth, constraints.maxHeight) {}
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val bandTop = insetTop + marginPx
        val bandBottom = screenH - insetBottom - marginPx
        val tTop = if (hasTarget) targetOffset.y - targetHeightPx / 2f else null
        val tBottom = if (hasTarget) targetOffset.y + targetHeightPx / 2f else null

        val maxW = minOf(maxWidthPx, screenW - 2 * marginPx).coerceAtLeast(0f)
        val minW = minOf(minWidthPx, maxW)
        val maxH = TooltipPlacement.maxHeight(tTop, tBottom, bandTop, bandBottom, spacingPx, minUsablePx)
        val placeable = measurables.first().measure(
            Constraints(minWidth = minW.toInt(), maxWidth = maxW.toInt(), maxHeight = maxH.toInt().coerceAtLeast(0))
        )
        val top = TooltipPlacement.top(placeable.height.toFloat(), tTop, tBottom, bandTop, bandBottom, spacingPx)
        val left = TooltipPlacement.left(
            placeable.width.toFloat(), if (hasTarget) targetOffset.x else null, marginPx, screenW - marginPx
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.place(left.toInt(), top.toInt())
        }
    }
}

@Composable
private fun TooltipCard(
    step: TutorialStep,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onPrevious: () -> Unit,
    stepIndex: Int,
    stepCount: Int
) {
    val colors = MaterialTheme.colorScheme
    val isLast = stepCount > 0 && stepIndex == stepCount - 1
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.onSurface),
        // A shadow alone vanishes on the dark scrim: the outline keeps the card apart from the
        // (dimmed) cards behind it in both themes
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Title, description and extra content scroll together; the buttons stay in view
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (stepCount > 0) {
                    Text(
                        text = stringResource(R.string.tutorial_step_counter, stepIndex + 1, stepCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = step.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                step.content?.let {
                    Spacer(modifier = Modifier.height(12.dp))
                    it()
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (stepIndex > 0) {
                    OutlinedButton(
                        onClick = onPrevious,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.tutorial_previous),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface)
                ) {
                    Text(
                        text = stringResource(R.string.tutorial_skip),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center
                    )
                }
                Button(
                    onClick = onNext,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    if (isLast || step.id.contains("completion")) {
                        Text(stringResource(R.string.tutorial_done), textAlign = TextAlign.Center)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.tutorial_next),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Two radio choices for the scrolling hand, saved to [settingsManager] as soon as one is tapped. */
@Composable
fun ScrollHandChoice(settingsManager: com.offlinelabs.nutcracker.data.SettingsManager) {
    val current = settingsManager.scrollHand
    Column(modifier = Modifier.selectableGroup()) {
        listOf(
            com.offlinelabs.nutcracker.data.ScrollHand.RIGHT to R.string.settings_scroll_hand_right,
            com.offlinelabs.nutcracker.data.ScrollHand.LEFT to R.string.settings_scroll_hand_left
        ).forEach { (hand, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(
                        selected = current == hand,
                        role = Role.RadioButton,
                        onClick = { settingsManager.updateScrollHand(hand) }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = current == hand, onClick = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** "Stay connected" (default) or "Fully offline", saved to [settingsManager] as soon as one is tapped. */
@Composable
fun OfflineModeChoice(settingsManager: com.offlinelabs.nutcracker.data.SettingsManager) {
    val offline = settingsManager.offlineMode
    Column(modifier = Modifier.selectableGroup()) {
        listOf(
            false to R.string.tutorial_offline_mode_connected,
            true to R.string.tutorial_offline_mode_offline
        ).forEach { (value, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(
                        selected = offline == value,
                        role = Role.RadioButton,
                        onClick = { settingsManager.updateOfflineMode(value) }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = offline == value, onClick = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** "Keep everything on this phone" (default) or "Back up to my Google account", saved to [settingsManager] as soon as one is tapped. */
@Composable
fun CloudBackupChoice(settingsManager: com.offlinelabs.nutcracker.data.SettingsManager) {
    val enabled = settingsManager.cloudBackupEnabled
    Column(modifier = Modifier.selectableGroup()) {
        listOf(
            false to R.string.tutorial_cloud_backup_local,
            true to R.string.tutorial_cloud_backup_google
        ).forEach { (value, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(
                        selected = enabled == value,
                        role = Role.RadioButton,
                        onClick = { settingsManager.updateCloudBackup(value) }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = enabled == value, onClick = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
