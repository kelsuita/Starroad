package com.kelsuita.starroad.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Smooth long-press drag-to-reorder card container (Miuix style, no move buttons).
 *
 * Uses a custom [Layout] with stable item identities and parent-coordinate pointer tracking:
 * - Zero 1-frame jump/flicker on swap (each non-dragged row springs directly to its new slot Y).
 * - Smooth spring settle animation on drop, with pending-commit lock to avoid Room async bounce.
 * - Clean Miuix elevated highlight (surface tint + subtle border + scale) instead of clipped shadows.
 * - Suppresses child click release when a long-press drag was active.
 */
@Composable
internal fun <T : Any> DragReorderCard(
    items: List<T>,
    itemKey: (T) -> Any,
    onReorder: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    rowContent: @Composable (item: T, isDragging: Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnReorder by rememberUpdatedState(onReorder)

    val itemMap = remember(items) { items.associateBy(itemKey) }
    val incomingKeys = remember(items) { items.map(itemKey) }

    var workingKeys by remember { mutableStateOf(incomingKeys) }
    var pendingCommitKeys by remember { mutableStateOf<List<Any>?>(null) }
    var draggingKey by remember { mutableStateOf<Any?>(null) }
    var settlingKey by remember { mutableStateOf<Any?>(null) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var dragStartTopY by remember { mutableFloatStateOf(0f) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }
    val settlingY = remember { Animatable(0f) }
    val rowHeights = remember { mutableStateMapOf<Any, Int>() }

    // Sync workingKeys with incoming props without clobbering active drag/settle or async Room writes.
    LaunchedEffect(incomingKeys, draggingKey, settlingKey) {
        if (draggingKey != null || settlingKey != null) return@LaunchedEffect
        val pending = pendingCommitKeys
        if (pending != null) {
            if (incomingKeys == pending) {
                pendingCommitKeys = null
                workingKeys = incomingKeys
            } else if (incomingKeys.toSet() != pending.toSet()) {
                pendingCommitKeys = null
                workingKeys = incomingKeys
            }
        } else if (workingKeys != incomingKeys) {
            workingKeys = incomingKeys
        }
    }

    // Safety release if parent rejected or didn't echo the reordered list within 1.5s.
    LaunchedEffect(pendingCommitKeys) {
        if (pendingCommitKeys != null) {
            delay(1500L)
            if (draggingKey == null && settlingKey == null) {
                pendingCommitKeys = null
                workingKeys = incomingKeys
            }
        }
    }

    val effectiveKeys = remember(workingKeys, itemMap) {
        workingKeys.filter { it in itemMap }
    }
    // Keep Compose tree identity order stable by rendering in incoming key order while placing by working order.
    val renderKeys = remember(incomingKeys, effectiveKeys) {
        val set = effectiveKeys.toSet()
        (incomingKeys.filter { it in set } + effectiveKeys).distinct()
    }

    fun slotTopFor(targetKey: Any, order: List<Any> = effectiveKeys): Float {
        var acc = 0
        for (k in order) {
            if (k == targetKey) return acc.toFloat()
            acc += rowHeights[k] ?: 0
        }
        return acc.toFloat()
    }

    fun totalHeightFor(order: List<Any> = effectiveKeys): Float {
        var acc = 0
        for (k in order) {
            acc += rowHeights[k] ?: 0
        }
        return acc.toFloat()
    }

    val slotTops = remember(effectiveKeys, rowHeights.toMap()) {
        val map = LinkedHashMap<Any, Float>(effectiveKeys.size)
        var acc = 0
        for (k in effectiveKeys) {
            map[k] = acc.toFloat()
            acc += rowHeights[k] ?: 0
        }
        map
    }

    val latestEffectiveKeys by rememberUpdatedState(effectiveKeys)
    val latestItemMap by rememberUpdatedState(itemMap)

    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
    ) {
        val animatedTops = remember { HashMap<Any, Animatable<Float, *>>() }
        val activeKeys = renderKeys

        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                        val keysSnapshot = latestEffectiveKeys
                        if (keysSnapshot.size < 2) return@awaitEachGesture

                        // Find which visual slot was long-pressed in parent coordinates.
                        var accY = 0f
                        var pickedKey: Any? = null
                        var pickedTop = 0f
                        for (k in keysSnapshot) {
                            val h = (rowHeights[k] ?: 0).toFloat()
                            if (down.position.y >= accY && down.position.y <= accY + h) {
                                pickedKey = k
                                pickedTop = accY
                                break
                            }
                            accY += h
                        }
                        if (pickedKey == null) return@awaitEachGesture

                        longPress.consume()
                        settlingKey = null
                        draggingKey = pickedKey
                        dragStartTopY = pickedTop
                        dragDeltaY = 0f
                        val startOrder = keysSnapshot
                        var order = keysSnapshot
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                        val pointerId = longPress.id
                        var finishedNormally = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                change.consume()
                                finishedNormally = true
                                break
                            }
                            val dy = change.positionChange().y
                            change.consume()
                            if (dy == 0f) continue
                            dragDeltaY += dy

                            val draggedH = (rowHeights[pickedKey] ?: 0).toFloat()
                            val maxTop = (totalHeightFor(order) - draggedH).coerceAtLeast(0f)
                            val currentTop = (dragStartTopY + dragDeltaY).coerceIn(0f, maxTop)
                            val centerY = currentTop + draggedH * 0.5f

                            var curIdx = order.indexOf(pickedKey)
                            if (curIdx < 0) continue

                            // Support fast drags that cross multiple rows in one frame.
                            // When clamped at the top/bottom boundary, allow taking the first/last slot
                            // even if the dragged row is taller than its neighbor (center may never cross).
                            val atTopEdge = currentTop <= 0.5f
                            val atBottomEdge = currentTop >= maxTop - 0.5f
                            while (curIdx < order.lastIndex) {
                                val nextKey = order[curIdx + 1]
                                val nextTop = slotTopFor(nextKey, order)
                                val nextH = (rowHeights[nextKey] ?: 0).toFloat()
                                if (atBottomEdge || centerY > nextTop + nextH * 0.5f) {
                                    val mutable = order.toMutableList()
                                    mutable.removeAt(curIdx)
                                    mutable.add(curIdx + 1, pickedKey)
                                    order = mutable
                                    workingKeys = order
                                    curIdx += 1
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else {
                                    break
                                }
                            }
                            while (curIdx > 0) {
                                val prevKey = order[curIdx - 1]
                                val prevTop = slotTopFor(prevKey, order)
                                val prevH = (rowHeights[prevKey] ?: 0).toFloat()
                                if (atTopEdge || centerY < prevTop + prevH * 0.5f) {
                                    val mutable = order.toMutableList()
                                    mutable.removeAt(curIdx)
                                    mutable.add(curIdx - 1, pickedKey)
                                    order = mutable
                                    workingKeys = order
                                    curIdx -= 1
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else {
                                    break
                                }
                            }
                        }

                        val draggedH = (rowHeights[pickedKey] ?: 0).toFloat()
                        val finalOrder = if (finishedNormally) order else startOrder
                        workingKeys = finalOrder
                        val maxTop = (totalHeightFor(finalOrder) - draggedH).coerceAtLeast(0f)
                        val dropTop = (dragStartTopY + dragDeltaY).coerceIn(0f, maxTop)
                        val targetTop = slotTopFor(pickedKey, finalOrder)

                        if (finishedNormally && finalOrder != startOrder) {
                            pendingCommitKeys = finalOrder
                            val map = latestItemMap
                            val reorderedItems = finalOrder.mapNotNull { map[it] }
                            if (reorderedItems.size == finalOrder.size) {
                                latestOnReorder(reorderedItems)
                            }
                        }

                        // Animate the dropped row smoothly into its final slot.
                        settleJob?.cancel()
                        settlingKey = pickedKey
                        draggingKey = null
                        settleJob = scope.launch {
                            settlingY.snapTo(dropTop)
                            settlingY.animateTo(
                                targetValue = targetTop,
                                animationSpec = spring(
                                    dampingRatio = 0.85f,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            )
                            if (settlingKey == pickedKey) {
                                settlingKey = null
                            }
                        }
                    }
                },
            content = {
                activeKeys.forEach { k ->
                    key(k) {
                        val item = itemMap[k]
                        val isDragging = draggingKey == k
                        val isSettling = settlingKey == k
                        val targetTop = slotTops[k] ?: 0f
                        val anim = remember(k) { Animatable(targetTop) }
                        DisposableEffect(k, anim) {
                            animatedTops[k] = anim
                            onDispose {
                                if (animatedTops[k] === anim) animatedTops.remove(k)
                            }
                        }

                        LaunchedEffect(targetTop, isDragging, isSettling) {
                            if (isDragging || isSettling) {
                                anim.snapTo(targetTop)
                            } else if (draggingKey != null || settlingKey != null) {
                                anim.animateTo(
                                    targetValue = targetTop,
                                    animationSpec = spring(
                                        dampingRatio = 0.84f,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            } else {
                                anim.snapTo(targetTop)
                            }
                        }

                        val scale by animateFloatAsState(
                            targetValue = if (isDragging) 1.018f else 1f,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                            label = "dragRowScale",
                        )
                        val liftBg by animateColorAsState(
                            targetValue = if (isDragging) {
                                MiuixTheme.colorScheme.surfaceContainerHigh
                            } else {
                                Color.Transparent
                            },
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "dragRowBg",
                        )
                        val liftBorder by animateColorAsState(
                            targetValue = if (isDragging) {
                                MiuixTheme.colorScheme.primary.copy(alpha = 0.28f)
                            } else {
                                Color.Transparent
                            },
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "dragRowBorder",
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .squircleBackground(liftBg, 14.dp)
                                .squircleBorder(1.dp, liftBorder, 14.dp),
                        ) {
                            if (item != null) {
                                rowContent(item, isDragging)
                            }
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val childConstraints = constraints.copy(minHeight = 0)
            val placeables = measurables.map { it.measure(childConstraints) }
            val measuredByKey = LinkedHashMap<Any, Int>(activeKeys.size)
            var totalH = 0
            activeKeys.forEachIndexed { idx, k ->
                val h = placeables[idx].height
                measuredByKey[k] = h
                if (rowHeights[k] != h) {
                    rowHeights[k] = h
                }
                totalH += h
            }

            // Compute exact immediate slot tops for frame-0 & idle placement with zero overlap.
            val immediateTops = LinkedHashMap<Any, Float>(effectiveKeys.size)
            var acc = 0
            for (k in effectiveKeys) {
                immediateTops[k] = acc.toFloat()
                acc += measuredByKey[k] ?: 0
            }

            val isIdle = draggingKey == null && settlingKey == null
            val totalFloat = totalH.toFloat()
            layout(constraints.maxWidth, totalH) {
                activeKeys.forEachIndexed { idx, k ->
                    val p = placeables[idx]
                    val y = when {
                        draggingKey == k -> {
                            val maxTop = (totalFloat - p.height).coerceAtLeast(0f)
                            (dragStartTopY + dragDeltaY).coerceIn(0f, maxTop)
                        }
                        settlingKey == k -> settlingY.value
                        isIdle -> immediateTops[k] ?: 0f
                        else -> animatedTops[k]?.value ?: (immediateTops[k] ?: 0f)
                    }
                    val z = when {
                        draggingKey == k -> 10f
                        settlingKey == k -> 5f
                        else -> 0f
                    }
                    p.placeRelative(0, y.roundToInt(), zIndex = z)
                }
            }
        }
    }
}
