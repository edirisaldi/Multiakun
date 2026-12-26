package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ManagedAccount
import com.example.data.model.PlatformCatalog
import com.example.data.model.PlatformPreset
import com.example.data.model.Workspace
import com.example.ui.components.AccountCard
import com.example.ui.components.AccountEditorSheet
import com.example.ui.components.CatalogTab
import com.example.ui.components.ProfileTab
import com.example.ui.components.WorkspaceEditorDialog
import com.example.ui.components.WorkspaceTab
import com.example.ui.theme.AmberBackup
import com.example.ui.theme.CyanAccentDark
import com.example.ui.theme.DeepHubNavy
import com.example.ui.theme.IndigoPrimaryDark
import com.example.ui.theme.RoseAccentDark
import com.example.ui.theme.ThemePreference

enum class MainDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(R.string.nav_home, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    WORKSPACES(R.string.nav_workspaces, Icons.Rounded.Folder, Icons.Outlined.Folder),
    CATALOG(R.string.nav_catalog, Icons.Rounded.Apps, Icons.Outlined.Apps),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person),
}

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    userDisplayName: String,
    userEmail: String?,
    themePreference: ThemePreference,
    onChangeTheme: (ThemePreference) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val accountsState by viewModel.accountsState.collectAsStateWithLifecycle()
    val workspacesState by viewModel.workspacesState.collectAsStateWithLifecycle()
    val filteredAccounts by viewModel.filteredAccounts.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedWorkspaceId by viewModel.selectedWorkspaceId.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainDestination.HOME) }
    var searchExpanded by remember { mutableStateOf(false) }

    var showAccountSheet by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<ManagedAccount?>(null) }
    var initialPreset by remember { mutableStateOf<PlatformPreset?>(null) }

    var showWorkspaceDialog by remember { mutableStateOf(false) }
    var editingWorkspace by remember { mutableStateOf<Workspace?>(null) }

    val workspaces = (workspacesState as? UiState.Success)?.data ?: emptyList()
    val allAccounts = (accountsState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back handling for secondary tabs and expanded search
    BackHandler(enabled = searchExpanded || currentTab != MainDestination.HOME) {
        when {
            searchExpanded -> {
                searchExpanded = false
                viewModel.updateSearchQuery("")
            }
            currentTab != MainDestination.HOME -> currentTab = MainDestination.HOME
        }
    }

    fun copyToClipboard(account: ManagedAccount) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(account.label, account.handle))
        viewModel.emitMessage("Disalin: ${account.handle}")
    }

    fun openPlatform(account: ManagedAccount) {
        val url = account.loginUrl.ifBlank {
            PlatformCatalog.findPreset(account.platform)?.loginUrl.orEmpty()
        }
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            viewModel.emitMessage("Tambahkan URL platform pada detail akun untuk membuka.")
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
            viewModel.markOpened(account)
        }.onFailure {
            viewModel.emitMessage("Tidak ada browser untuk membuka tautan ini.")
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                when (currentTab) {
                    MainDestination.HOME, MainDestination.CATALOG -> {
                        ExtendedFloatingActionButton(
                            onClick = {
                                editingAccount = null
                                initialPreset = null
                                showAccountSheet = true
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                )
                            },
                            text = { Text(stringResource(R.string.action_add_account)) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_account"),
                        )
                    }
                    MainDestination.WORKSPACES -> {
                        ExtendedFloatingActionButton(
                            onClick = {
                                editingWorkspace = null
                                showWorkspaceDialog = true
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                )
                            },
                            text = { Text(stringResource(R.string.action_add_workspace)) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_workspace"),
                        )
                    }
                    MainDestination.PROFILE -> Unit
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                    ) {
                        MainDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.height(12.dp))
                        MainDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize(),
                    ) {
                        when (currentTab) {
                            MainDestination.HOME -> HomeAccountsContent(
                                userDisplayName = userDisplayName,
                                stats = stats,
                                accountsState = accountsState,
                                filteredAccounts = filteredAccounts,
                                workspaces = workspaces,
                                searchExpanded = searchExpanded,
                                searchQuery = searchQuery,
                                selectedFilter = selectedFilter,
                                selectedWorkspaceId = selectedWorkspaceId,
                                onToggleSearch = {
                                    searchExpanded = !searchExpanded
                                    if (!searchExpanded) viewModel.updateSearchQuery("")
                                },
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectFilter = viewModel::selectFilter,
                                onSelectWorkspace = viewModel::selectWorkspaceFilter,
                                onAddAccount = {
                                    editingAccount = null
                                    initialPreset = null
                                    showAccountSheet = true
                                },
                                onEditAccount = { acc ->
                                    editingAccount = acc
                                    initialPreset = null
                                    showAccountSheet = true
                                },
                                onTogglePin = viewModel::togglePin,
                                onCopyHandle = ::copyToClipboard,
                                onOpenPlatform = ::openPlatform,
                            )

                            MainDestination.WORKSPACES -> WorkspaceTab(
                                workspaces = workspaces,
                                accounts = allAccounts,
                                onOpenWorkspace = { ws ->
                                    viewModel.selectWorkspaceFilter(ws.id)
                                    viewModel.selectFilter(AccountFilter.ALL)
                                    currentTab = MainDestination.HOME
                                },
                                onCreateWorkspace = {
                                    editingWorkspace = null
                                    showWorkspaceDialog = true
                                },
                                onEditWorkspace = { ws ->
                                    editingWorkspace = ws
                                    showWorkspaceDialog = true
                                },
                                onDeleteWorkspace = { ws ->
                                    viewModel.deleteWorkspace(ws)
                                },
                            )

                            MainDestination.CATALOG -> CatalogTab(
                                accounts = allAccounts,
                                onSelectPreset = { preset ->
                                    editingAccount = null
                                    initialPreset = preset
                                    showAccountSheet = true
                                },
                            )

                            MainDestination.PROFILE -> ProfileTab(
                                displayName = userDisplayName,
                                email = userEmail,
                                stats = stats,
                                workspaceCount = workspaces.size,
                                themePreference = themePreference,
                                onChangeTheme = onChangeTheme,
                                onSignOut = onSignOut,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAccountSheet) {
        AccountEditorSheet(
            editingAccount = editingAccount,
            initialPreset = initialPreset,
            workspaces = workspaces,
            isSaving = isSaving,
            onDismiss = {
                showAccountSheet = false
                editingAccount = null
                initialPreset = null
            },
            onSave = { input ->
                viewModel.saveAccount(
                    editingId = editingAccount?.id,
                    input = input,
                ) {
                    showAccountSheet = false
                    editingAccount = null
                    initialPreset = null
                }
            },
            onDelete = if (editingAccount != null) {
                { acc ->
                    viewModel.deleteAccount(acc) {
                        showAccountSheet = false
                        editingAccount = null
                        initialPreset = null
                    }
                }
            } else {
                null
            },
        )
    }

    if (showWorkspaceDialog) {
        WorkspaceEditorDialog(
            editingWorkspace = editingWorkspace,
            isSaving = isSaving,
            onDismiss = {
                showWorkspaceDialog = false
                editingWorkspace = null
            },
            onSave = { input ->
                viewModel.saveWorkspace(
                    editingId = editingWorkspace?.id,
                    input = input,
                ) {
                    showWorkspaceDialog = false
                    editingWorkspace = null
                }
            },
        )
    }
}

@Composable
private fun HomeAccountsContent(
    userDisplayName: String,
    stats: AccountStats,
    accountsState: UiState<List<ManagedAccount>>,
    filteredAccounts: List<ManagedAccount>,
    workspaces: List<Workspace>,
    searchExpanded: Boolean,
    searchQuery: String,
    selectedFilter: AccountFilter,
    selectedWorkspaceId: String?,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (AccountFilter) -> Unit,
    onSelectWorkspace: (String?) -> Unit,
    onAddAccount: () -> Unit,
    onEditAccount: (ManagedAccount) -> Unit,
    onTogglePin: (ManagedAccount) -> Unit,
    onCopyHandle: (ManagedAccount) -> Unit,
    onOpenPlatform: (ManagedAccount) -> Unit,
) {
    val firstName = remember(userDisplayName) {
        userDisplayName.trim().substringBefore(" ").ifEmpty { "Pengguna" }
    }

    val emptyPreviewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_accounts)
    } else {
        null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Halo, $firstName",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier.testTag("toggle_search_button"),
                ) {
                    Icon(
                        imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = stringResource(
                            if (searchExpanded) R.string.cd_clear_search else R.string.cd_search
                        ),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Collapsible Search Bar
        item {
            AnimatedVisibility(visible = searchExpanded) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Cari nama, @handle, platform, ruang...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_accounts_input"),
                )
            }
        }

        // Hero Summary Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(DeepHubNavy, Color(0xFF1E2656), Color(0xFF0E3A5E))
                        )
                    )
                    .padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Total Akun Terkelola",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                            )
                            Text(
                                text = "${stats.total}",
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = AmberBackup,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "${stats.pinnedCount} favorit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HeroMiniMetric(
                            icon = Icons.Rounded.Public,
                            accent = RoseAccentDark,
                            label = "Sosmed",
                            value = "${stats.socialCount}",
                            modifier = Modifier.weight(1f),
                        )
                        HeroMiniMetric(
                            icon = Icons.Rounded.AutoAwesome,
                            accent = CyanAccentDark,
                            label = "Platform AI",
                            value = "${stats.aiCount}",
                            modifier = Modifier.weight(1f),
                        )
                        HeroMiniMetric(
                            icon = Icons.Rounded.Folder,
                            accent = IndigoPrimaryDark,
                            label = "Ruang",
                            value = "${workspaces.size}",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Category & Status Filter Chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(AccountFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        // Workspace Quick-Filter Row (only when workspaces exist)
        if (workspaces.isNotEmpty()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = selectedWorkspaceId == null,
                            onClick = { onSelectWorkspace(null) },
                            label = { Text("Semua Ruang") },
                        )
                    }
                    items(workspaces, key = { it.id }) { ws ->
                        FilterChip(
                            selected = selectedWorkspaceId == ws.id,
                            onClick = {
                                onSelectWorkspace(if (selectedWorkspaceId == ws.id) null else ws.id)
                            },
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
        }

        // Content States
        when (accountsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = accountsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            is UiState.Success -> {
                if (accountsState.data.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                AsyncImage(
                                    model = R.drawable.img_empty_accounts,
                                    contentDescription = stringResource(R.string.cd_empty_accounts),
                                    placeholder = emptyPreviewPainter,
                                    error = emptyPreviewPainter,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(4f / 3f)
                                        .clip(RoundedCornerShape(18.dp)),
                                )
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    text = stringResource(R.string.empty_accounts_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.empty_accounts_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = onAddAccount,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("empty_add_account_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Tambah Akun Pertama")
                                }
                            }
                        }
                    }
                } else if (filteredAccounts.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "Tidak ada akun yang cocok dengan filter.",
                                    style = MaterialTheme.typography.titleSmall,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(8.dp))
                                TextButton(
                                    onClick = {
                                        onSearchQueryChange("")
                                        onSelectFilter(AccountFilter.ALL)
                                        onSelectWorkspace(null)
                                    },
                                ) {
                                    Text("Reset Filter")
                                }
                            }
                        }
                    }
                } else {
                    items(filteredAccounts, key = { it.id }) { account ->
                        AccountCard(
                            account = account,
                            onClick = { onEditAccount(account) },
                            onTogglePin = { onTogglePin(account) },
                            onCopyHandle = { onCopyHandle(account) },
                            onOpenPlatform = { onOpenPlatform(account) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMiniMetric(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.White.copy(alpha = 0.09f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                )
            }
        }
    }
}
