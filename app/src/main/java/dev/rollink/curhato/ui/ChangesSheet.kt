package dev.rollink.curhato.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import dev.rollink.curhato.CurhatoViewModel
import dev.rollink.curhato.UiState
import dev.rollink.curhato.data.GitChange

@Composable
private fun changeTint(status: String?): Color = when (status?.uppercase()) {
    "ADDED", "A" -> AuroraTeal
    "DELETED", "D" -> AuroraRose
    "MODIFIED", "M" -> AuroraAmber
    else -> AuroraViolet
}

private fun changeLabel(status: String?): String = when (status?.uppercase()) {
    "ADDED", "A" -> "baru"
    "DELETED", "D" -> "hapus"
    "MODIFIED", "M" -> "ubah"
    "MOVED", "R" -> "pindah"
    else -> status?.lowercase() ?: "ubah"
}

/** Working-tree review: what the agent touched, without leaving the phone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangesSheet(state: UiState, vm: CurhatoViewModel) {
    val context = LocalContext.current
    val active = state.active
    val prUrl = active?.let { conversation ->
        conversation.prNumbers.firstOrNull()?.let { number ->
            conversation.selectedRepository?.let { repo -> "https://github.com/$repo/pull/$number" }
        }
    }

    ModalBottomSheet(
        onDismissRequest = vm::closeChanges,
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
                .padding(bottom = 24.dp),
        ) {
            SectionLabel("Review")
            Spacer(Modifier.height(4.dp))
            Text("Perubahan", fontFamily = DisplayFamily, fontSize = 26.sp, color = Mist)
            Spacer(Modifier.height(4.dp))
            Text(
                if (state.changes.isEmpty()) "Belum ada perubahan untuk ditinjau." else "${state.changes.size} berkas berubah di sandbox.",
                color = MistFaint,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(12.dp))

            when {
                state.changesLoading -> Box(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator(color = AuroraTeal, strokeWidth = 2.dp) }

                state.changes.isEmpty() -> Text(
                    "Tidak ada berkas yang diubah di sandbox.",
                    color = MistFaint,
                    fontSize = 12.5.sp,
                )

                else -> LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(state.changes, key = { it.path ?: it.hashCode().toString() }) { change ->
                        ChangeRow(change) { path -> vm.openChangesFile(path) }
                    }
                }
            }

            if (prUrl != null) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(prUrl)))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AuroraTeal),
                ) {
                    Icon(Icons.Outlined.OpenInNew, null, tint = AuroraTeal, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Buka PR di GitHub", fontSize = 12.5.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Merge tetap di GitHub: API OpenHands belum menyediakan aksi merge.",
                    color = MistFaint,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun ChangeRow(change: GitChange, onOpen: (String) -> Unit) {
    val path = change.path ?: return
    val tint = changeTint(change.status)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Glass)
            .clickable(role = Role.Button) { onOpen(path) }
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(tint.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(changeLabel(change.status), color = tint, fontSize = 10.5.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            path,
            color = Mist,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
