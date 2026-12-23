package com.kelsuita.starroad.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Pure Compose long-press drag-to-reorder card container (no up/down move buttons per §5.5/§5.6).
 * Non-dragged rows spring into their new slots and the dragged row lifts with a shaped Miuix card
 * surface/shadow instead of a rectangular graphicsLayer shadow.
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
    var working by remember(items) { mutableStateOf(items) }
    var draggingKey by remember { mutableStateOf<Any?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    val heights = remember { mutableStateMapOf<Any, Int>() }
    val prevIndices = remember { mutableMapOf<Any, Int>() }
    val dragShape = remember { RoundedCornerShape(12.dp) }

    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            working.forEachIndexed { idx, item ->
                val k = itemKey(item)
                key(k) {
                    val isDragging = draggingKey == k
                    val shift = remember(k) { Animatable(0f) }
                    val scale by animateFloatAsState(
                        targetValue = if (isDragging) 1.02f else 1f,
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                        label = "dragItemScale",
                    )
                    val prevIdx = prevIndices[k]
                    LaunchedEffect(idx, isDragging, heights[k]) {
                        val h = heights[k] ?: 0
                        if (!isDragging && prevIdx != null && prevIdx != idx && h > 0) {
                            shift.snapTo((prevIdx - idx) * h.toFloat())
                            prevIndices[k] = idx
                            shift.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.82f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        } else if (isDragging) {
                            shift.snapTo(0f)
                            prevIndices[k] = idx
                        } else {
                            prevIndices[k] = idx
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .onSizeChanged { heights[k] = it.height }
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else shift.value
                                scaleX = scale
                                scaleY = scale
                            }
                            .then(
                                if (isDragging) {
                                    Modifier
                                        .shadow(
                                            elevation = 8.dp,
                                            shape = dragShape,
                                            clip = false,
                                        )
                                        .background(MiuixTheme.colorScheme.surfaceContainer, dragShape)
                                } else {
                                    Modifier
                                },
                            )
                            .pointerInput(k, working.size) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        val startIdx = working.indexOfFirst { itemKey(it) == k }
                                        if (startIdx >= 0) {
                                            draggingKey = k
                                            draggingIndex = startIdx
                                            dragOffsetY = 0f
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    },
                                    onDragEnd = {
                                        val finalOrder = working
                                        draggingKey = null
                                        draggingIndex = -1
                                        dragOffsetY = 0f
                                        onReorder(finalOrder)
                                    },
                                    onDragCancel = {
                                        draggingKey = null
                                        draggingIndex = -1
                                        dragOffsetY = 0f
                                        working = items
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (draggingIndex < 0) return@detectDragGesturesAfterLongPress
                                        dragOffsetY += dragAmount.y
                                        val curH = (heights[k] ?: 120).coerceAtLeast(60)
                                        val threshold = curH * 0.55f
                                        if (dragOffsetY > threshold && draggingIndex < working.lastIndex) {
                                            val next = working.toMutableList()
                                            val moved = next.removeAt(draggingIndex)
                                            next.add(draggingIndex + 1, moved)
                                            working = next
                                            draggingIndex += 1
                                            dragOffsetY -= curH
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else if (dragOffsetY < -threshold && draggingIndex > 0) {
                                            val next = working.toMutableList()
                                            val moved = next.removeAt(draggingIndex)
                                            next.add(draggingIndex - 1, moved)
                                            working = next
                                            draggingIndex -= 1
                                            dragOffsetY += curH
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                )
                            },
                    ) {
                        rowContent(item, isDragging)
                    }
                }
            }
        }
    }
}
