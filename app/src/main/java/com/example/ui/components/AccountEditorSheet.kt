package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountInput
import com.example.data.model.AccountCategory
import com.example.data.model.AccountStatus
import com.example.data.model.ManagedAccount
import com.example.data.model.PlatformCatalog
import com.example.data.model.PlatformPreset
import com.example.data.model.Workspace

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountEditorSheet(
    editingAccount: ManagedAccount?,
    initialPreset: PlatformPreset?,
    workspaces: List<Workspace>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (AccountInput) -> Unit,
    onDelete: ((ManagedAccount) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var category by remember(editingAccount, initialPreset) {
        mutableStateOf(
            editingAccount?.categoryType ?: initialPreset?.category ?: AccountCategory.SOCIAL
        )
    }
    var platform by remember(editingAccount, initialPreset) {
        mutableStateOf(editingAccount?.platform ?: initialPreset?.name.orEmpty())
    }
    var label by remember(editingAccount, initialPreset) {
        mutableStateOf(editingAccount?.label.orEmpty())
    }
    var handle by remember(editingAccount) {
        mutableStateOf(editingAccount?.handle.orEmpty())
    }
    var loginUrl by remember(editingAccount, initialPreset) {
        mutableStateOf(editingAccount?.loginUrl ?: initialPreset?.loginUrl.orEmpty())
    }
    var planTier by remember(editingAccount, initialPreset) {
        mutableStateOf(editingAccount?.planTier ?: initialPreset?.defaultPlans?.firstOrNull() ?: "Gratis")
    }
    var status by remember(editingAccount) {
        mutableStateOf(editingAccount?.statusType ?: AccountStatus.ACTIVE)
    }
    var selectedWorkspaceId by remember(editingAccount) {
        mutableStateOf(editingAccount?.workspaceId)
    }
    var pinned by remember(editingAccount) {
        mutableStateOf(editingAccount?.pinned ?: false)
    }
    var twoFaEnabled by remember(editingAccount) {
        mutableStateOf(editingAccount?.twoFaEnabled ?: false)
    }
    var notes by remember(editingAccount) {
        mutableStateOf(editingAccount?.notes.orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val matchingPresets = remember(category) {
        PlatformCatalog.allPresets.filter { it.category == category }
    }
    val activePreset = remember(platform) { PlatformCatalog.findPreset(platform) }
    val planOptions = remember(activePreset) {
        activePreset?.defaultPlans ?: listOf("Gratis", "Plus", "Pro", "Bisnis")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (editingAccount == null) "Tambah Akun Baru" else "Edit Akun",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                    )
                }
            }

            // Category toggle
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AccountCategory.entries.forEachIndexed { index, cat ->
                    SegmentedButton(
                        selected = category == cat,
                        onClick = { category = cat },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = AccountCategory.entries.size,
                        ),
                        icon = {
                            Icon(
                                imageVector = if (cat == AccountCategory.AI) {
                                    Icons.Rounded.AutoAwesome
                                } else {
                                    Icons.Rounded.Public
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.testTag("category_segment_${cat.name.lowercase()}"),
                    ) {
                        Text(cat.label)
                    }
                }
            }

            // Quick platform preset chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Pilih Platform Cepat",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(matchingPresets, key = { it.name }) { preset ->
                        val isSelected = platform.equals(preset.name, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                platform = preset.name
                                if (loginUrl.isBlank() || PlatformCatalog.allPresets.any { it.loginUrl == loginUrl }) {
                                    loginUrl = preset.loginUrl
                                }
                                if (editingAccount == null && planTier.isBlank()) {
                                    planTier = preset.defaultPlans.firstOrNull() ?: "Gratis"
                                }
                            },
                            label = { Text(preset.name) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = platform,
                onValueChange = {
                    platform = it.take(40)
                    validationError = null
                },
                label = { Text("Nama Platform *") },
                placeholder = { Text(if (category == AccountCategory.AI) "Contoh: ChatGPT, Claude" else "Contoh: Instagram, TikTok") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_platform_input"),
            )

            OutlinedTextField(
                value = label,
                onValueChange = {
                    label = it.take(60)
                    validationError = null
                },
                label = { Text("Label Akun *") },
                placeholder = { Text("Contoh: IG Toko Kopi, ChatGPT Riset") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_label_input"),
            )

            OutlinedTextField(
                value = handle,
                onValueChange = {
                    handle = it.take(120)
                    validationError = null
                },
                label = { Text("Username / Email Login *") },
                placeholder = { Text(activePreset?.hintHandle ?: "@username atau email@domain.com") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_handle_input"),
            )

            OutlinedTextField(
                value = loginUrl,
                onValueChange = {
                    loginUrl = it.take(300)
                    validationError = null
                },
                label = { Text("URL Buka Platform (Opsional)") },
                placeholder = { Text("https://...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_url_input"),
            )

            // Workspace selection
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Ruang Kerja",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedWorkspaceId == null,
                            onClick = { selectedWorkspaceId = null },
                            label = { Text("Tanpa Ruang") },
                        )
                    }
                    items(workspaces, key = { it.id }) { ws ->
                        FilterChip(
                            selected = selectedWorkspaceId == ws.id,
                            onClick = { selectedWorkspaceId = ws.id },
                            label = { Text(ws.name) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(ws.accentColor.color)
                                )
                            },
                        )
                    }
                }
            }

            // Plan tier chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Paket / Tier Akun",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(planOptions) { option ->
                        FilterChip(
                            selected = planTier.equals(option, ignoreCase = true),
                            onClick = { planTier = option },
                            label = { Text(option) },
                        )
                    }
                }
            }

            // Status selection
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Status Akun",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(st.color)
                                )
                            },
                        )
                    }
                }
            }

            // Security / Quick toggles
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { twoFaEnabled = !twoFaEnabled }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Verifikasi 2 Langkah (2FA) Aktif",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "Tandai keamanan akun sudah aktif",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = twoFaEnabled,
                            onCheckedChange = { twoFaEnabled = it },
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pinned = !pinned }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sematkan ke Favorit",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Tampilkan paling atas di Beranda",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = pinned,
                            onCheckedChange = { pinned = it },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(500) },
                label = { Text("Catatan Aman (Opsional)") },
                placeholder = { Text("Tujuan akun, tanggal tagihan, pengingat pemulihan...") },
                supportingText = {
                    Text("Jangan simpan kata sandi mentah atau kode OTP di catatan.")
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_notes_input"),
            )

            validationError?.let { err ->
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (editingAccount != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        enabled = !isSaving,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("delete_account_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Button(
                    onClick = {
                        when {
                            platform.isBlank() -> validationError = "Nama platform wajib diisi."
                            label.isBlank() -> validationError = "Label akun wajib diisi."
                            handle.isBlank() -> validationError = "Username atau email login wajib diisi."
                            else -> {
                                val selectedWs = workspaces.firstOrNull { it.id == selectedWorkspaceId }
                                onSave(
                                    AccountInput(
                                        label = label,
                                        platform = platform,
                                        category = category,
                                        handle = handle,
                                        workspaceId = selectedWs?.id,
                                        workspaceName = selectedWs?.name,
                                        loginUrl = loginUrl,
                                        planTier = planTier,
                                        status = status,
                                        pinned = pinned,
                                        twoFaEnabled = twoFaEnabled,
                                        notes = notes,
                                    )
                                )
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("save_account_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text = if (editingAccount == null) "Simpan Akun" else "Simpan Perubahan",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && editingAccount != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus akun ini?") },
            text = { Text("Akun \"${editingAccount.label}\" akan dihapus dari AkunHub secara permanen.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(editingAccount)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
