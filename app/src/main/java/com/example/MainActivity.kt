package com.example

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.bluetooth.BluetoothPermissions
import com.example.bluetooth.ConnectionState
import com.example.data.local.UserPreferencesRepository
import com.example.firebase.WaslaFirestoreRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.hasConfiguredFirebaseApp
import com.example.ui.BlueChatViewModel
import com.example.ui.WaslaAiViewModel
import com.example.ui.WaslaCloudViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutWithCleanup
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.BotChatScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FriendProfileScreen
import com.example.ui.screens.OnlineChatScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BlueChatTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

object Routes {
  const val CHATS = "chats"
  const val DISCOVER = "discover"
  const val AI = "ai"
  const val SETTINGS = "settings"
  const val BT_CHAT = "bt_chat/{address}/{name}"
  const val ONLINE_CHAT = "online_chat/{chatId}/{name}"
  const val FRIEND_PROFILE = "friend_profile/{uid}/{name}/{waslaId}"
  const val BOT_CHAT = "bot_chat/{botId}"

  fun btChatRoute(address: String, name: String): String {
    return "bt_chat/${Uri.encode(address)}/${Uri.encode(name)}"
  }

  fun onlineChatRoute(chatId: String, name: String): String {
    return "online_chat/${Uri.encode(chatId)}/${Uri.encode(name)}"
  }

  fun friendProfileRoute(uid: String, name: String, waslaId: String): String {
    return "friend_profile/${Uri.encode(uid)}/${Uri.encode(name.ifBlank { "مستخدم وصلة" })}/${Uri.encode(waslaId.ifBlank { "-" })}"
  }

  fun botChatRoute(botId: String): String {
    return "bot_chat/${Uri.encode(botId)}"
  }
}

private data class TopLevelTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure Firebase App Check with launch intent BEFORE Compose UI or ViewModels
    configureAppCheck(this, intent)

    enableEdgeToEdge()
    setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        WaslaRoot()
      }
    }
  }
}

@Composable
fun WaslaRoot() {
  val context = LocalContext.current
  val firebaseConfigured = remember { hasConfiguredFirebaseApp(context) }
  if (!firebaseConfigured) {
    FirebaseSetupRequiredScreen()
    return
  }

  WaslaConfiguredRoot()
}

@Composable
private fun WaslaConfiguredRoot(btViewModel: BlueChatViewModel = viewModel()) {
  val btUiState by btViewModel.uiState.collectAsStateWithLifecycle()
  val auth = Firebase.auth
  val currentUser by
    auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

  BlueChatTheme(themeMode = btUiState.themeMode) {
    val user = currentUser
    if (user == null) {
      AuthScreen(onAuthSuccess = {})
    } else {
      key(user.uid) {
        WaslaAuthenticatedApp(
          currentUserId = user.uid,
          defaultDisplayName = user.displayName ?: user.email?.substringBefore("@") ?: "مستخدم وصلة",
          btViewModel = btViewModel,
        )
      }
    }
  }
}

@Composable
private fun FirebaseSetupRequiredScreen() {
  Column(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = stringResource(R.string.firebase_setup_required_title),
      style = MaterialTheme.typography.headlineSmall,
      textAlign = TextAlign.Center,
    )
    Text(
      text = stringResource(R.string.firebase_setup_required_message),
      modifier = Modifier.padding(top = 12.dp),
      style = MaterialTheme.typography.bodyLarge,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
fun WaslaAuthenticatedApp(
  currentUserId: String,
  defaultDisplayName: String,
  btViewModel: BlueChatViewModel,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val cloudViewModel: WaslaCloudViewModel =
    viewModel(
      key = currentUserId,
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            WaslaCloudViewModel(
              repository = WaslaFirestoreRepository(db),
              preferencesRepository = UserPreferencesRepository(app),
              currentUserId = currentUserId,
              defaultDisplayName = defaultDisplayName,
            )
          }
        },
    )

  val aiViewModel: WaslaAiViewModel =
    viewModel(
      key = "ai_$currentUserId",
      factory = viewModelFactory { initializer { WaslaAiViewModel() } },
    )

  val btUiState by btViewModel.uiState.collectAsStateWithLifecycle()
  val userProfileState by cloudViewModel.userProfileState.collectAsStateWithLifecycle()
  val friendsState by cloudViewModel.friendsState.collectAsStateWithLifecycle()
  val cloudChatsState by cloudViewModel.chatsState.collectAsStateWithLifecycle()
  val cloudSyncState by cloudViewModel.syncState.collectAsStateWithLifecycle()
  val friendSearchState by cloudViewModel.friendSearchState.collectAsStateWithLifecycle()
  val savedBotsState by cloudViewModel.savedBotsState.collectAsStateWithLifecycle()
  val botSearchState by cloudViewModel.botSearchState.collectAsStateWithLifecycle()
  val cloudActionError by cloudViewModel.actionError.collectAsStateWithLifecycle()

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route

  var pendingAutoOpenAddress by remember { mutableStateOf<String?>(null) }

  val permissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions(),
      onResult = { btViewModel.refreshBluetoothState() },
    )

  val enableBtLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult(),
      onResult = { btViewModel.refreshBluetoothState() },
    )

  val discoverableLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult(),
      onResult = { btViewModel.refreshBluetoothState() },
    )

  LaunchedEffect(btUiState.engineState.connectionState) {
    val conn = btUiState.engineState.connectionState
    if (conn is ConnectionState.Connected && pendingAutoOpenAddress == conn.address) {
      pendingAutoOpenAddress = null
      navController.navigate(Routes.btChatRoute(conn.address, conn.name))
    }
  }

  val tabs = remember {
    listOf(
      TopLevelTab(
        route = Routes.CHATS,
        labelRes = R.string.nav_chats,
        selectedIcon = Icons.AutoMirrored.Filled.Chat,
        unselectedIcon = Icons.AutoMirrored.Outlined.Chat,
        testTag = "nav_tab_chats",
      ),
      TopLevelTab(
        route = Routes.DISCOVER,
        labelRes = R.string.nav_discover,
        selectedIcon = Icons.Default.Group,
        unselectedIcon = Icons.Outlined.Group,
        testTag = "nav_tab_discover",
      ),
      TopLevelTab(
        route = Routes.AI,
        labelRes = R.string.nav_ai,
        selectedIcon = Icons.Default.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_ai",
      ),
      TopLevelTab(
        route = Routes.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Default.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings",
      ),
    )
  }

  val isTopLevelRoute =
    currentRoute == Routes.CHATS ||
      currentRoute == Routes.DISCOVER ||
      currentRoute == Routes.AI ||
      currentRoute == Routes.SETTINGS

  val navigateToTab: (String) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  val requestBluetoothPermissions = {
    permissionLauncher.launch(BluetoothPermissions.requiredPermissions())
  }

  val requestEnableBluetooth = {
    enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
  }

  val requestDiscoverable = {
    val intent =
      Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
        putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
      }
    discoverableLauncher.launch(intent)
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      bottomBar = {
        if (isTopLevelRoute && !useNavRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            tabs.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                modifier = Modifier.testTag(tab.testTag),
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = { Text(text = stringResource(tab.labelRes), maxLines = 1) },
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (isTopLevelRoute && useNavRail) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            tabs.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                modifier = Modifier.testTag(tab.testTag),
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = { Text(text = stringResource(tab.labelRes), maxLines = 1) },
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = Routes.CHATS,
          modifier = Modifier.weight(1f).fillMaxSize(),
        ) {
          composable(Routes.CHATS) {
            ChatsScreen(
              uiState = btUiState,
              currentUserId = currentUserId,
              cloudChatsState = cloudChatsState,
              friendsState = friendsState,
              savedBotsState = savedBotsState,
              friendSearchState = friendSearchState,
              syncState = cloudSyncState,
              onSyncNow = cloudViewModel::syncNow,
              onSearchNetwork = cloudViewModel::searchNetwork,
              onResetSearch = cloudViewModel::resetFriendSearch,
              onAddFriendAndOpenChat = { entry, alias ->
                cloudViewModel.addFriendAndOpenChat(entry, alias) { chatId, name ->
                  navController.navigate(Routes.onlineChatRoute(chatId, name))
                }
              },
              onSaveFriendToHome = { entry, alias ->
                cloudViewModel.saveFriendToHome(entry, alias)
              },
              onUpdateFriendAlias = cloudViewModel::updateFriendAlias,
              onRemoveFriend = cloudViewModel::removeFriend,
              onOpenBotChat = { bot ->
                aiViewModel.openBotSession(bot)
                navController.navigate(Routes.botChatRoute(bot.id))
              },
              onRemoveSavedBot = cloudViewModel::removeSavedBot,
              onRequestPermissions = requestBluetoothPermissions,
              onEnableBluetooth = requestEnableBluetooth,
              onToggleListening = {
                btViewModel.setListening(!btUiState.engineState.isListening)
              },
              onNavigateToDiscover = { navigateToTab(Routes.DISCOVER) },
              onNavigateToAi = { navigateToTab(Routes.AI) },
              onOpenOnlineChat = { chatId, peerName ->
                navController.navigate(Routes.onlineChatRoute(chatId, peerName))
              },
              onOpenPeerProfile = { peerUid, peerName, waslaId ->
                navController.navigate(Routes.friendProfileRoute(peerUid, peerName, waslaId))
              },
              onOpenBluetoothChat = { address, name ->
                navController.navigate(Routes.btChatRoute(address, name))
              },
              onRenamePeer = btViewModel::renamePeer,
              onDeletePeer = btViewModel::deletePeer,
            )
          }

          composable(Routes.DISCOVER) {
            DiscoverScreen(
              uiState = btUiState,
              userProfileState = userProfileState,
              friendsState = friendsState,
              friendSearchState = friendSearchState,
              savedBotsState = savedBotsState,
              botSearchState = botSearchState,
              cloudError = cloudActionError,
              onSearchNetwork = cloudViewModel::searchNetwork,
              onAddFriendAndOpenChat = { entry, alias ->
                cloudViewModel.addFriendAndOpenChat(entry, alias) { chatId, name ->
                  navController.navigate(Routes.onlineChatRoute(chatId, name))
                }
              },
              onSaveFriendToHome = { entry, alias ->
                cloudViewModel.saveFriendToHome(entry, alias)
              },
              onUpdateFriendAlias = cloudViewModel::updateFriendAlias,
              onOpenOnlineChat = { chatId, name ->
                navController.navigate(Routes.onlineChatRoute(chatId, name))
              },
              onOpenPeerProfile = { peerUid, peerName, waslaId ->
                navController.navigate(Routes.friendProfileRoute(peerUid, peerName, waslaId))
              },
              onSearchBots = cloudViewModel::searchBots,
              onBrowseLatestBots = cloudViewModel::browseLatestBots,
              onSaveBotToHome = { bot -> cloudViewModel.saveBotToHome(bot) },
              onRemoveSavedBot = cloudViewModel::removeSavedBot,
              onOpenBotChat = { bot ->
                aiViewModel.openBotSession(bot)
                navController.navigate(Routes.botChatRoute(bot.id))
              },
              onClearCloudError = cloudViewModel::clearActionError,
              onRequestPermissions = requestBluetoothPermissions,
              onEnableBluetooth = requestEnableBluetooth,
              onMakeDiscoverable = requestDiscoverable,
              onStartScan = btViewModel::startScan,
              onStopScan = btViewModel::stopScan,
              onToggleListening = btViewModel::setListening,
              onConnectDevice = { address, name ->
                pendingAutoOpenAddress = address
                btViewModel.connectToDevice(address, name)
              },
              onOpenBluetoothChat = { address, name ->
                navController.navigate(Routes.btChatRoute(address, name))
              },
              onClearBtError = btViewModel::clearError,
            )
          }

          composable(Routes.AI) {
            AiAssistantScreen(
              viewModel = aiViewModel,
              cloudViewModel = cloudViewModel,
              onOpenBotChat = { bot ->
                aiViewModel.openBotSession(bot)
                navController.navigate(Routes.botChatRoute(bot.id))
              },
            )
          }

          composable(Routes.SETTINGS) {
            SettingsScreen(
              uiState = btUiState,
              userProfileState = userProfileState,
              syncState = cloudSyncState,
              onSyncNow = cloudViewModel::syncNow,
              onSelectTheme = cloudViewModel::setThemeMode,
              onSaveNickname = { newName ->
                btViewModel.setNickname(newName)
                cloudViewModel.updateDisplayName(newName)
              },
              onToggleAutoListen = btViewModel::setListening,
              onRequestPermissions = requestBluetoothPermissions,
              onClearAllChats = btViewModel::clearAllChats,
              onSignOut = {
                btViewModel.disconnect()
                signOutWithCleanup(credentialManager, scope)
              },
            )
          }

          composable(
            route = Routes.BT_CHAT,
            arguments =
              listOf(
                navArgument("address") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType },
              ),
          ) { entry ->
            val address = Uri.decode(entry.arguments?.getString("address").orEmpty())
            val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
            ChatScreen(
              peerAddress = address,
              initialPeerName = name,
              viewModel = btViewModel,
              aiViewModel = aiViewModel,
              onNavigateBack = { navController.popBackStack() },
            )
          }

          composable(
            route = Routes.ONLINE_CHAT,
            arguments =
              listOf(
                navArgument("chatId") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType },
              ),
          ) { entry ->
            val chatId = Uri.decode(entry.arguments?.getString("chatId").orEmpty())
            val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
            OnlineChatScreen(
              chatId = chatId,
              initialPeerName = name,
              viewModel = cloudViewModel,
              aiViewModel = aiViewModel,
              onNavigateBack = { navController.popBackStack() },
              onOpenPeerProfile = { peerUid, peerName, waslaId ->
                navController.navigate(Routes.friendProfileRoute(peerUid, peerName, waslaId))
              },
            )
          }

          composable(
            route = Routes.FRIEND_PROFILE,
            arguments =
              listOf(
                navArgument("uid") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType },
                navArgument("waslaId") { type = NavType.StringType },
              ),
          ) { entry ->
            val uid = Uri.decode(entry.arguments?.getString("uid").orEmpty())
            val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
            val rawWaslaId = Uri.decode(entry.arguments?.getString("waslaId").orEmpty())
            val cleanWaslaId = if (rawWaslaId == "-") "" else rawWaslaId
            FriendProfileScreen(
              friendUid = uid,
              initialName = name,
              initialWaslaId = cleanWaslaId,
              viewModel = cloudViewModel,
              onNavigateBack = { navController.popBackStack() },
              onOpenChat = { chatId, displayName ->
                navController.navigate(Routes.onlineChatRoute(chatId, displayName)) {
                  launchSingleTop = true
                }
              },
            )
          }

          composable(
            route = Routes.BOT_CHAT,
            arguments = listOf(navArgument("botId") { type = NavType.StringType }),
          ) { entry ->
            val botId = Uri.decode(entry.arguments?.getString("botId").orEmpty())
            BotChatScreen(
              botId = botId,
              cloudViewModel = cloudViewModel,
              aiViewModel = aiViewModel,
              onNavigateBack = { navController.popBackStack() },
            )
          }
        }
      }
    }
  }
}
