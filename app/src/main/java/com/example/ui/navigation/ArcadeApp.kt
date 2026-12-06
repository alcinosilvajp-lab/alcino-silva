package com.example.ui.navigation

import android.app.Application
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.firebase.ArcadeRepository
import com.example.data.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOut
import com.example.ui.screens.ArenaLabScreen
import com.example.ui.screens.LobbiesScreen
import com.example.ui.screens.LobbyDetailScreen
import com.example.ui.screens.NetcodeAndProfileScreen
import com.example.ui.screens.RomLibraryScreen
import com.example.ui.viewmodel.ArcadeViewModel
import com.example.ui.viewmodel.ControlsLabViewModel
import com.example.ui.viewmodel.LobbyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_LOBBIES = "lobbies"
const val ROUTE_ARENA = "arena"
const val ROUTE_LIBRARY = "library"
const val ROUTE_NETCODE = "netcode"
const val ROUTE_LOBBY_DETAIL = "lobby_detail"

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topDestinations = listOf(
    TopDestination(ROUTE_LOBBIES, R.string.nav_lobbies, Icons.Filled.Public, Icons.Outlined.Public, "nav_lobbies"),
    TopDestination(ROUTE_ARENA, R.string.nav_arena, Icons.Filled.Gamepad, Icons.Outlined.Gamepad, "nav_arena"),
    TopDestination(ROUTE_LIBRARY, R.string.nav_library, Icons.Filled.FolderZip, Icons.Outlined.FolderZip, "nav_library"),
    TopDestination(ROUTE_NETCODE, R.string.nav_netcode, Icons.Filled.Speed, Icons.Outlined.Speed, "nav_netcode")
)

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val authPrefs = remember(context) {
        context.getSharedPreferences("arcade_auth_prefs", Context.MODE_PRIVATE)
    }
    var skipAuthForTesting by remember {
        mutableStateOf(authPrefs.getBoolean("skip_auth_for_testing", true))
    }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null && !skipAuthForTesting) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onContinueAsGuest = {
                authPrefs.edit().putBoolean("skip_auth_for_testing", true).apply()
                skipAuthForTesting = true
            }
        )
    } else {
        key(user?.uid ?: "guest_local") {
            val resolvedTag = user?.displayName?.takeIf { it.isNotBlank() }
                ?: user?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Jogador Local"
            ArcadeAuthenticatedShell(
                currentUserId = user?.uid.orEmpty(),
                defaultDisplayName = resolvedTag,
                googlePhotoUrl = user?.photoUrl?.toString(),
                isGuestMode = user == null,
                onAuthChanged = { currentUser = Firebase.auth.currentUser },
                onReturnToAuthScreen = {
                    authPrefs.edit().putBoolean("skip_auth_for_testing", false).apply()
                    skipAuthForTesting = false
                }
            )
        }
    }
}

@Composable
private fun ArcadeAuthenticatedShell(
    currentUserId: String,
    defaultDisplayName: String,
    googlePhotoUrl: String?,
    isGuestMode: Boolean,
    onAuthChanged: () -> Unit,
    onReturnToAuthScreen: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModelKey = currentUserId.ifBlank { "guest_local" }

    val viewModel: ArcadeViewModel = viewModel(
        key = viewModelKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ArcadeViewModel(
                    repository = ArcadeRepository(db),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName,
                    appContext = app,
                    googlePhotoUrl = googlePhotoUrl
                )
            }
        }
    )

    val lobbyViewModel: LobbyViewModel = viewModel(
        key = "lobby_$viewModelKey",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LobbyViewModel(
                    lobbyDataSource = ArcadeRepository(db),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName
                )
            }
        }
    )

    val controlsLabViewModel: ControlsLabViewModel = viewModel(
        key = "controls_$viewModelKey",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ControlsLabViewModel(
                    profileDataSource = ArcadeRepository(db),
                    currentUserId = currentUserId,
                    appContext = app
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_LOBBIES
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val lobbiesState by lobbyViewModel.lobbiesState.collectAsStateWithLifecycle()
    val romLibraryState by viewModel.romLibraryState.collectAsStateWithLifecycle()
    val allowedRomsState by viewModel.allowedRomsState.collectAsStateWithLifecycle()
    val romVerificationState by viewModel.romVerificationState.collectAsStateWithLifecycle()
    val romFolderConfig by viewModel.romFolderConfig.collectAsStateWithLifecycle()
    val folderRomsState by viewModel.folderRomsState.collectAsStateWithLifecycle()
    val installedEmulators by viewModel.installedEmulators.collectAsStateWithLifecycle()
    val selectedEmulatorPackage by viewModel.selectedEmulatorPackage.collectAsStateWithLifecycle()
    val missingEmulatorRom by viewModel.missingEmulatorRom.collectAsStateWithLifecycle()
    val activeTrainingGameTitle by viewModel.activeTrainingGameTitle.collectAsStateWithLifecycle()
    val jsonCatalogState by viewModel.jsonCatalogState.collectAsStateWithLifecycle()
    val romDownloadState by viewModel.romDownloadState.collectAsStateWithLifecycle()
    val matchLogsState by viewModel.matchLogsState.collectAsStateWithLifecycle()
    val activeLobbyState by lobbyViewModel.activeLobbyState.collectAsStateWithLifecycle()
    val activeLobbyMessagesState by lobbyViewModel.activeLobbyMessagesState.collectAsStateWithLifecycle()
    val pingState by viewModel.pingState.collectAsStateWithLifecycle()
    val isImportingRom by viewModel.isImportingRom.collectAsStateWithLifecycle()
    val connectedGamepads by viewModel.connectedGamepads.collectAsStateWithLifecycle()

    val currentGamerTag = (profileState as? UiState.Success)?.data?.gamerTag ?: defaultDisplayName

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(lobbyViewModel) {
        lobbyViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(controlsLabViewModel) {
        controlsLabViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isDetailRoute = currentRoute == ROUTE_LOBBY_DETAIL

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail && !isDetailRoute) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && !isDetailRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                val triggerGoogleSignIn: () -> Unit = {
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = onAuthChanged,
                        onAuthError = { _ -> onReturnToAuthScreen() },
                        scope = scope
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (isGuestMode) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("guest_mode_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Modo Teste Local (sem login)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = triggerGoogleSignIn,
                                    modifier = Modifier.testTag("guest_connect_google_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Login,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Entrar com Google")
                                }
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_LOBBIES,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(ROUTE_LOBBIES) {
                            LobbiesScreen(
                                lobbiesState = lobbiesState,
                                profileState = profileState,
                                currentUserId = currentUserId,
                                onOpenLobby = { lobbyId ->
                                    lobbyViewModel.selectLobby(lobbyId)
                                    navController.navigate(ROUTE_LOBBY_DETAIL)
                                },
                                onCreateLobby = { title, system, region, rollback, maxPing, notes, onCreated ->
                                    lobbyViewModel.createLobby(
                                        hostTag = currentGamerTag,
                                        gameTitle = title,
                                        system = system,
                                        region = region,
                                        rollbackFrames = rollback,
                                        maxPingMs = maxPing,
                                        notes = notes
                                    ) { newId ->
                                        onCreated(newId)
                                    }
                                },
                                onQuickChallenge = { lobby ->
                                    lobbyViewModel.joinLobby(lobby, currentGamerTag) {
                                        navController.navigate(ROUTE_LOBBY_DETAIL)
                                    }
                                },
                                onOpenPingLab = { navigateTop(ROUTE_NETCODE) },
                                onConnectGoogle = triggerGoogleSignIn
                            )
                        }

                        composable(ROUTE_LOBBY_DETAIL) {
                            BackHandler {
                                lobbyViewModel.selectLobby(null)
                                navController.popBackStack()
                            }
                            LobbyDetailScreen(
                                lobby = activeLobbyState,
                                messagesState = activeLobbyMessagesState,
                                currentUserId = currentUserId,
                                onBack = {
                                    lobbyViewModel.selectLobby(null)
                                    navController.popBackStack()
                                },
                                onChallenge = { lobbyViewModel.joinLobby(it, currentGamerTag) },
                                onUpdateStatus = { lobby, status, winner, clear ->
                                    lobbyViewModel.updateLobbyStatus(lobby, currentGamerTag, status, winner, clear)
                                },
                                onToggleSpectate = { lobby, entering ->
                                    lobbyViewModel.toggleSpectate(lobby, entering)
                                },
                                onDeleteLobby = { lobbyId ->
                                    lobbyViewModel.deleteLobby(lobbyId) {
                                        navController.popBackStack()
                                    }
                                },
                                onSendMessage = { lobby, text ->
                                    lobbyViewModel.sendChatMessage(lobby, currentGamerTag, text)
                                },
                                onOpenArenaTraining = {
                                    navigateTop(ROUTE_ARENA)
                                }
                            )
                        }

                        composable(ROUTE_ARENA) {
                            ArenaLabScreen(
                                controlsViewModel = controlsLabViewModel,
                                connectedGamepads = connectedGamepads,
                                activeTrainingGame = activeTrainingGameTitle
                            )
                        }

                        composable(ROUTE_LIBRARY) {
                            RomLibraryScreen(
                                romLibraryState = romLibraryState,
                                allowedRomsState = allowedRomsState,
                                romVerificationState = romVerificationState,
                                romFolderConfig = romFolderConfig,
                                folderRomsState = folderRomsState,
                                installedEmulators = installedEmulators,
                                selectedEmulatorPackage = selectedEmulatorPackage,
                                missingEmulatorRom = missingEmulatorRom,
                                jsonCatalogState = jsonCatalogState,
                                romDownloadState = romDownloadState,
                                isImporting = isImportingRom,
                                onImportRomUri = { uri -> viewModel.importRomFromUri(context, uri) },
                                onPickRomFolderUri = { uri -> viewModel.setRomFolderUri(context, uri) },
                                onClearRomFolder = { viewModel.clearRomFolderUri(context) },
                                onRefreshFolderRoms = { viewModel.refreshFolderRoms(context) },
                                onSelectEmulatorPackage = { pkg -> viewModel.selectEmulatorPackage(pkg) },
                                onPlayRomFile = { uriStr, fileName ->
                                    viewModel.launchRomInEmulator(context, uriStr, fileName)
                                },
                                onDismissMissingEmulator = { viewModel.dismissMissingEmulatorDialog() },
                                onOpenArena = {
                                    missingEmulatorRom?.second?.let { romName ->
                                        viewModel.setActiveTrainingGameTitle(romName)
                                    }
                                    navigateTop(ROUTE_ARENA)
                                },
                                onForceSystemChooser = { uriStr, fileName ->
                                    viewModel.forceOpenWithSystemChooser(context, uriStr, fileName)
                                },
                                onInstallEmulatorFromStore = { pkg ->
                                    viewModel.openEmulatorStorePage(context, pkg)
                                },
                                onVerifyFolderRom = { rom ->
                                    viewModel.importRomFromUri(context, android.net.Uri.parse(rom.documentUriString))
                                },
                                onLoadJsonCatalogUrl = { url -> viewModel.loadJsonCatalogFromUrl(context, url) },
                                onImportJsonCatalogUri = { uri -> viewModel.loadJsonCatalogFromUri(context, uri) },
                                onDownloadCatalogRom = { item -> viewModel.downloadCatalogRom(context, item) },
                                onDismissDownloadStatus = { viewModel.clearDownloadStatus() },
                                onClearVerificationResult = { viewModel.clearVerificationResult() },
                                onToggleFavorite = { viewModel.toggleRomFavorite(it) },
                                onDeleteRom = { viewModel.deleteRomEntry(it) }
                            )
                        }

                        composable(ROUTE_NETCODE) {
                            NetcodeAndProfileScreen(
                                profileState = profileState,
                                pingState = pingState,
                                matchLogsState = matchLogsState,
                                onRunPingTest = { viewModel.runPingDiagnostics() },
                                onUpdateProfile = { tag, region, sys, bio, delay ->
                                    viewModel.updateProfile(tag, region, sys, bio, delay)
                                },
                                onRecordMatch = { opp, game, sys, res, ping, delay, jitter ->
                                    viewModel.recordMatchLog(opp, game, sys, res, ping, delay, jitter)
                                },
                                onSignOut = {
                                    signOut(credentialManager, scope) {
                                        onReturnToAuthScreen()
                                    }
                                },
                                isGuestMode = isGuestMode,
                                onConnectGoogle = triggerGoogleSignIn
                            )
                        }
                    }
                }
            }
        }
    }
}
