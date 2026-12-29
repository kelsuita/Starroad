package com.kelsuita.starroad.ui

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.tr
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Shared top banner displayed when a master-data screen is in Xiaoxing-style detail migration mode.
 */
@Composable
internal fun MasterMigrateBanner(
    sourceName: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tr("master.migrate.mode_title"),
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.primary,
                )
                Text(
                    text = tr("master.migrate.mode_hint", sourceName),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            TextButton(
                text = tr("common.cancel"),
                onClick = onCancel,
            )
        }
    }
}

/**
 * Shared bottom batch action bar for Member / Tag / Shop / Category management screens.
 */
@Composable
internal fun MasterBatchActionBar(
    selectedCount: Int,
    canCopyToBook: Boolean,
    showMoveGroup: Boolean = false,
    onCopyToBook: () -> Unit,
    onMoveGroup: () -> Unit = {},
    onDelete: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tr("master.batch.selected_count", selectedCount),
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onSurface,
                )
                TextButton(
                    text = tr("common.cancel"),
                    onClick = onExit,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (canCopyToBook) {
                    TextButton(
                        text = tr("master.batch.copy_book"),
                        enabled = selectedCount > 0,
                        onClick = onCopyToBook,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (showMoveGroup) {
                    TextButton(
                        text = tr("master.batch.move_group"),
                        enabled = selectedCount > 0,
                        onClick = onMoveGroup,
                        modifier = Modifier.weight(1f),
                    )
                }
                Button(
                    onClick = onDelete,
                    enabled = selectedCount > 0,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(color = MiuixTheme.colorScheme.error),
                ) {
                    Text(
                        text = tr("common.delete"),
                        color = MiuixTheme.colorScheme.onError,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Shared confirmation dialog for migrating details from one master-data entity to another,
 * matching Xiaoxing's optional "同时删除原项" checkbox.
 */
@Composable
internal fun MasterMigrateConfirmDialog(
    show: Boolean,
    fromName: String,
    toName: String,
    deleteSource: Boolean,
    canDeleteSource: Boolean = true,
    onDeleteSourceChange: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppDialog(
        show = show,
        title = tr("master.migrate.confirm_title"),
        summary = tr("master.migrate.confirm_summary", fromName, toName),
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (canDeleteSource) {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    SwitchPreference(
                        title = tr("master.migrate.also_delete_source"),
                        checked = deleteSource,
                        onCheckedChange = onDeleteSourceChange,
                    )
                }
            }
            DialogActionRow(
                onDismiss = onDismiss,
                onConfirm = onConfirm,
            )
        }
    }
}

/**
 * Target book picker sheet for cross-book copying of Members / Categories / Tags / Shops.
 */
@Composable
internal fun MasterCopyBookPickerSheet(
    show: Boolean,
    books: List<BookEntity>,
    currentBookId: Long,
    onSelectBook: (BookEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val targetBooks = books.filter { it.isDeleted == 0 && it.id != currentBookId }
    AppBottomSheet(
        show = show,
        title = tr("master.batch.copy_book_title"),
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.56f)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (targetBooks.isEmpty()) {
                Text(
                    text = tr("master.batch.copy_book_empty"),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    targetBooks.forEach { book ->
                        BasicComponent(
                            title = book.name,
                            startAction = {
                                ColoredSymbolBadge(
                                    iconBook,
                                    MiuixTheme.colorScheme.primary,
                                    sizeDp = 30,
                                    iconSizeDp = 16,
                                    cornerDp = 8,
                                    tint = MiuixTheme.colorScheme.onPrimary,
                                )
                            },
                            onClick = {
                                onSelectBook(book)
                                onDismiss()
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Xiaoxing-aligned Member Avatar Picker (`MemberIconActivity`):
 * 3x3 built-in avatar grid (`m3, m2, m8, m7, m1, m6, m5, m4, m9`) + cropped gallery photo upload.
 */
@Composable
internal fun MemberAvatarPickerSheet(
    show: Boolean,
    selectedIcon: String?,
    memberName: String,
    onSelectAvatar: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cropPicker = rememberSquareImageCropPicker(outputSizePx = 200) { uri: Uri ->
        scope.launch {
            val saved = saveCustomSquareImage(
                context = context,
                uri = uri,
                dirName = "member_avatars",
                prefix = "member",
                outputSizePx = 200,
            )
            if (saved != null) {
                onSelectAvatar(saved)
                onDismiss()
            }
        }
    }

    AppBottomSheet(
        show = show,
        title = tr("master.member.avatar_picker_title"),
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.68f)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("master.avatar.pick_gallery"),
                    summary = tr("master.avatar.pick_gallery_sub"),
                    startAction = {
                        ColoredSymbolBadge(
                            icon = iconImage,
                            color = MiuixTheme.colorScheme.tertiaryContainer,
                            tint = MiuixTheme.colorScheme.onTertiaryContainer,
                            sizeDp = 32,
                            iconSizeDp = 18,
                            cornerDp = 9,
                        )
                    },
                    onClick = { cropPicker.launch("image/*") },
                )
            }

            MemberAvatarRegistry.all.chunked(3).forEach { rowSpecs ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowSpecs.forEach { spec ->
                        val isSelected = selectedIcon == spec.code || (selectedIcon.isNullOrBlank() && spec.code == "m3")
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (isSelected) {
                                        Modifier
                                            .squircleSurface(MiuixTheme.colorScheme.tertiaryContainer, 14.dp)
                                            .squircleBorder(1.2.dp, MiuixTheme.colorScheme.primary, 14.dp)
                                    } else {
                                        Modifier.squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 14.dp)
                                    },
                                )
                                .squircleClip(14.dp)
                                .clickable {
                                    onSelectAvatar(spec.code)
                                    onDismiss()
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            MemberAvatarSpecBadge(spec = spec, sizeDp = 48)
                        }
                    }
                    repeat(3 - rowSpecs.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
