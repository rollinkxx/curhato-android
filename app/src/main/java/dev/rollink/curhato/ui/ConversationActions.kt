package dev.rollink.curhato.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import dev.rollink.curhato.data.Conversation

/** Long-press actions for one row, so the list is usable without opening a conversation. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationActionsSheet(
    conversation: Conversation,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onSandboxAction: (String) -> Unit,
    onToggleShare: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val paused = conversation.sandboxStatus == "PAUSED"
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Obsidian2,
        contentColor = Mist,
        dragHandle = { BottomSheetDefaults.DragHandle(color = HairlineStrong) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
        ) {
            SectionLabel("Aksi")
            Spacer(Modifier.height(4.dp))
            Text(
                conversation.title?.takeIf { it.isNotBlank() } ?: "Tanpa judul",
                color = Mist,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            conversation.selectedRepository?.let {
                Text(it, color = MistFaint, fontSize = 11.5.sp)
            }
            Spacer(Modifier.height(10.dp))

            SheetAction(Icons.Outlined.OpenInNew, "Buka", onOpen)
            SheetAction(Icons.Outlined.Edit, "Ganti nama", onRename)
            if (conversation.sandboxId != null) {
                SheetAction(
                    icon = if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                    label = if (paused) "Bangunkan sandbox" else "Pause sandbox",
                    onClick = { onSandboxAction(if (paused) "resume" else "pause") },
                )
            }
            SheetAction(
                icon = Icons.Outlined.Share,
                label = if (conversation.isPublic == true) "Jadikan privat" else "Bagikan",
                onClick = onToggleShare,
            )
            SheetAction(Icons.Outlined.Delete, "Hapus", onDelete, danger = true)
        }
    }
}

@Composable
private fun SheetAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (danger) AuroraRose else MistDim,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            color = if (danger) AuroraRose else Mist,
            fontSize = 14.sp,
        )
    }
}

@Composable
fun RenameDialog(current: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var value by remember(current) { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Obsidian2,
        titleContentColor = Mist,
        textContentColor = MistDim,
        title = { Text("Ganti nama", fontFamily = DisplayFamily, fontSize = 24.sp) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { if (value.isNotBlank()) onConfirm(value) }) {
                Text("Simpan", color = AuroraTeal)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal", color = MistDim) }
        },
    )
}
