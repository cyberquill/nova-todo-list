package com.nova.feature.tasks.lists

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.nova.core.designsystem.component.AuroraBackground
import com.nova.core.designsystem.component.GradientButton
import com.nova.core.designsystem.component.ListIcons
import com.nova.core.designsystem.component.NovaEmptyState
import com.nova.core.designsystem.component.ProgressRing
import com.nova.core.designsystem.theme.ListAccentSwatches
import com.nova.core.designsystem.theme.Outline
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.model.TaskList

/** Screen #2 — grid of list cards with accent colour, icon, counts and a progress ring (§10 row 2). */
@Composable
fun ListsRoute(
    onListClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ListsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    ListsScreen(
        uiState = uiState,
        onListClick = onListClick,
        onSave = { viewModel.onAction(ListsAction.Save(it)) },
        onDelete = { viewModel.onAction(ListsAction.DeleteList(it)) },
        modifier = modifier,
    )
}

@Composable
fun ListsScreen(
    uiState: ListsUiState,
    onListClick: (Long) -> Unit,
    onSave: (TaskList) -> Unit,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editing by remember { mutableStateOf<TaskList?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<TaskListCardUiState?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AuroraBackground(modifier = Modifier.matchParentSize(), intensity = 0.7f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Lists", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        text = "${uiState.totalOpen} open across ${uiState.cards.size} lists",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
                GradientButton(text = "New", icon = Icons.Outlined.Add, onClick = { creating = true })
            }
        }

        if (uiState.cards.isEmpty() && !uiState.isLoading) {
            NovaEmptyState(
                icon = Icons.Outlined.Inbox,
                title = "No lists yet",
                body = "Buckets like Work, Personal or Shopping keep things findable.",
                actionLabel = "Create a list",
                onAction = { creating = true },
                modifier = Modifier.padding(16.dp),
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 168.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(uiState.cards, key = { it.list.id }) { card ->
                ListCard(
                    card = card,
                    onClick = { onListClick(card.list.id) },
                    onLongClick = { editing = card.list },
                )
            }
        }
    }

    if (creating || editing != null) {
        ListEditorSheet(
            initial = editing,
            onSave = {
                onSave(it)
                creating = false
                editing = null
            },
            onDelete = editing
                ?.takeIf { it.id != com.nova.core.model.INBOX_LIST_ID }
                ?.let { list ->
                    {
                        deleting = uiState.cards.firstOrNull { it.list.id == list.id }
                        editing = null
                    }
                },
            onDismiss = {
                creating = false
                editing = null
            },
        )
    }

    deleting?.let { card ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \"${card.list.name}\"?") },
            text = {
                Text(
                    "Its ${card.totalCount} task${if (card.totalCount == 1) "" else "s"} will move to Inbox. " +
                        "Nothing is deleted.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(card.list.id)
                    deleting = null
                }) { Text("Delete list") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ListCard(card: TaskListCardUiState, onClick: () -> Unit, onLongClick: () -> Unit) {
    val accent = Color(card.list.accentColor)
    val done = card.totalCount - card.openCount

    Column(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.verticalGradient(listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.06f))),
            )
            .border(1.dp, accent.copy(alpha = 0.30f), MaterialTheme.shapes.large)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(16.dp)
            .semantics {
                contentDescription = "${card.list.name} list, ${card.openCount} open of ${card.totalCount}, " +
                    "double tap to open, long press to edit"
            },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ListIcons.forKey(card.list.iconKey),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            ProgressRing(
                progress = card.progress,
                size = 40.dp,
                strokeWidth = 4.dp,
                showLabel = false,
                gradient = Brush.sweepGradient(listOf(accent, accent.copy(alpha = 0.4f), accent)),
            )
        }
        Text(
            text = card.list.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
        )
        Text(
            text = if (card.totalCount == 0) "Empty" else "$done of ${card.totalCount} done",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListEditorSheet(
    initial: TaskList?,
    onSave: (TaskList) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var accent by remember { mutableStateOf(initial?.accentColor ?: ListAccentSwatches.first().toArgb()) }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: ListIcons.entries.first().first) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text(
                text = if (initial == null) "New list" else "Edit list",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 16.dp),
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Colour", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ListAccentSwatches.forEach { swatch ->
                    val argb = swatch.toArgb()
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Accent colour" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (argb == accent) 34.dp else 28.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (argb == accent) 3.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape,
                                )
                                .combinedClickable(onClick = { accent = argb }),
                        )
                    }
                }
            }

            Text("Icon", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ListIcons.entries.forEach { (key, icon) ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (key == iconKey) Color(accent).copy(alpha = 0.22f) else Color.Transparent,
                            )
                            .border(1.dp, if (key == iconKey) Color(accent) else Outline, CircleShape)
                            .combinedClickable(onClick = { iconKey = key })
                            .semantics { contentDescription = ListIcons.label(key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, contentDescription = null, tint = Color(accent), modifier = Modifier.size(20.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Delete") }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                GradientButton(
                    text = "Save",
                    enabled = name.isNotBlank(),
                    onClick = {
                        onSave(
                            (initial ?: TaskList(name = name, accentColor = accent, iconKey = iconKey)).copy(
                                name = name.trim(),
                                accentColor = accent,
                                iconKey = iconKey,
                            ),
                        )
                    },
                )
            }
        }
    }
}
