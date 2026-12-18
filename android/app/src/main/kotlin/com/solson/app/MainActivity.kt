package com.solson.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.solson.core.localization.LocaleController
import com.solson.core.localization.R
import com.solson.core.ui.SolSonTheme
import com.solson.feature.chat.ChatScreen
import com.solson.feature.chat.SolSonDrawerContent
import com.solson.feature.media.MediaLibraryScreen
import com.solson.feature.memory.MemoryScreen
import com.solson.feature.modelmanager.ModelManagerScreen
import com.solson.feature.settings.SettingsScreen
import kotlinx.coroutines.launch

private object SolSonRoutes {
    const val CHAT = "chat"
    const val MODELS = "models"
    const val MEMORY = "memory"
    const val MEDIA = "media"
    const val SETTINGS = "settings"
}

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: SolSonViewModel = viewModel()
            SolSonRootApp(vm = vm)
        }
    }
}

@Composable
private fun SolSonRootApp(vm: SolSonViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val models by vm.models.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val chatSession by vm.chatSession.collectAsStateWithLifecycle()
    val messages by vm.activeMessages.collectAsStateWithLifecycle()
    val memoryProfile by vm.memoryProfile.collectAsStateWithLifecycle()
    val memoryNotes by vm.memoryNotes.collectAsStateWithLifecycle()
    val benchmarkRunning by vm.benchmarkRunning.collectAsStateWithLifecycle()
    val benchmarkResult by vm.benchmarkResult.collectAsStateWithLifecycle()

    LaunchedEffect(settings.language) {
        LocaleController.applyLanguage(settings.language)
    }

    SolSonTheme(themeMode = settings.themeMode) {
        val navController = rememberNavController()
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        val scope = rememberCoroutineScope()

        val activeConv = conversations.firstOrNull { it.id == chatSession.activeConversationId }
        val activeModelState = models.firstOrNull { it.spec.id == settings.inference.activeModelId }
        val chatTitle = activeConv?.title ?: stringResource(R.string.app_name)

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                SolSonDrawerContent(
                    conversations = conversations,
                    activeConversationId = chatSession.activeConversationId,
                    onNewChatClick = {
                        vm.chatCoordinator.startNewChat()
                        scope.launch { drawerState.close() }
                        navController.popBackStack(SolSonRoutes.CHAT, inclusive = false)
                    },
                    onMediaClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate(SolSonRoutes.MEDIA) { launchSingleTop = true }
                    },
                    onMemoryClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate(SolSonRoutes.MEMORY) { launchSingleTop = true }
                    },
                    onModelsClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate(SolSonRoutes.MODELS) { launchSingleTop = true }
                    },
                    onSettingsClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate(SolSonRoutes.SETTINGS) { launchSingleTop = true }
                    },
                    onSelectConversation = { convId ->
                        vm.chatCoordinator.selectConversation(convId)
                        scope.launch { drawerState.close() }
                        navController.popBackStack(SolSonRoutes.CHAT, inclusive = false)
                    },
                    onRenameConversation = { id, title ->
                        vm.chatCoordinator.renameConversation(id, title)
                    },
                    onDeleteConversation = { id ->
                        vm.chatCoordinator.deleteConversation(id)
                    }
                )
            }
        ) {
            NavHost(
                navController = navController,
                startDestination = SolSonRoutes.CHAT
            ) {
                composable(SolSonRoutes.CHAT) {
                    ChatScreen(
                        title = chatTitle,
                        messages = messages,
                        session = chatSession,
                        settings = settings,
                        activeModelState = activeModelState,
                        onOpenMenu = { scope.launch { drawerState.open() } },
                        onOpenModels = {
                            navController.navigate(SolSonRoutes.MODELS) { launchSingleTop = true }
                        },
                        onNewChatClick = { vm.chatCoordinator.startNewChat() },
                        onSend = { prompt, useWeb -> vm.sendChatPrompt(prompt, useWeb) },
                        onStop = { vm.stopGeneration() },
                        onRegenerate = { msg, useWeb -> vm.regenerateMessage(msg, useWeb) },
                        onFeedback = { id, fb -> vm.setFeedback(id, fb) },
                        onDismissNotice = { vm.chatCoordinator.clearNotice() }
                    )
                }

                composable(SolSonRoutes.MODELS) {
                    ModelManagerScreen(
                        models = models,
                        activeModelId = settings.inference.activeModelId,
                        availableStorageBytes = vm.availableStorageBytes(),
                        estimatedFreeRamMb = vm.estimatedFreeRamMb(),
                        onBackClick = { navController.popBackStack() },
                        onDownloadClick = { vm.downloadModel(it) },
                        onPauseClick = { vm.pauseDownload(it) },
                        onCancelClick = { vm.cancelDownload(it) },
                        onDeleteClick = { vm.deleteModel(it) },
                        onSelectActive = { vm.selectActiveModel(it) },
                        onImportLocalGguf = { id, uri -> vm.importLocalGguf(id, uri) },
                        onReconcile = { vm.reconcileModels() }
                    )
                }

                composable(SolSonRoutes.MEMORY) {
                    MemoryScreen(
                        profile = memoryProfile,
                        notes = memoryNotes,
                        onBackClick = { navController.popBackStack() },
                        onSaveProfile = { vm.saveMemoryProfile(it) },
                        onUpsertNote = { id, title, content -> vm.upsertMemoryNote(id, title, content) },
                        onDeleteNote = { vm.deleteMemoryNote(it) },
                        onClearAll = { vm.clearAllMemory() }
                    )
                }

                composable(SolSonRoutes.MEDIA) {
                    MediaLibraryScreen(
                        onBackClick = { navController.popBackStack() }
                    )
                }

                composable(SolSonRoutes.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        models = models,
                        benchmarkRunning = benchmarkRunning,
                        benchmarkResult = benchmarkResult,
                        onBackClick = { navController.popBackStack() },
                        onOpenModelManager = {
                            navController.navigate(SolSonRoutes.MODELS) { launchSingleTop = true }
                        },
                        onThemeChange = { vm.setThemeMode(it) },
                        onLanguageChange = { vm.setLanguage(it) },
                        onInferenceChange = { vm.updateInference(it) },
                        onApplyRmxPreset = { vm.applyRmx3834Preset() },
                        onRunBenchmark = { vm.runBenchmark() },
                        onWebSearchToggle = { vm.setWebSearchEnabled(it) },
                        onBraveKeySave = { vm.saveBraveKey(it) }
                    )
                }
            }
        }
    }
}
