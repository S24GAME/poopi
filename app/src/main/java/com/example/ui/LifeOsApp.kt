package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.core.LocalAppStrings
import com.example.core.VoiceCoachManager
import com.example.core.authStateFlow
import com.example.core.stringsFor
import com.example.data.LifeOsRepository
import com.example.data.ai.GeminiAiService
import com.example.data.local.LifeOsDatabase
import com.example.data.local.PreferencesStore
import com.example.data.local.UserSettings
import com.example.data.remote.FirestoreSyncManager
import com.example.ui.screens.*
import com.example.ui.theme.UpgradingSelfTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object RouteDashboard
@Serializable object RouteCoach
@Serializable object RouteModules
@Serializable object RouteAnalytics
@Serializable object RouteSettings
@Serializable object RouteLearning
@Serializable object RouteCareer
@Serializable object RouteFinance
@Serializable object RouteFitness
@Serializable object RouteSelfDefense
@Serializable object RouteScreenControl
@Serializable object RouteVoiceCoach
@Serializable object RouteDeen
@Serializable object RouteGamification
@Serializable object RouteHabits

@Composable
fun LifeOsApp() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()

    val prefs = remember { PreferencesStore(appContext) }
    val rootSettings by prefs.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
    val firebaseReady = remember {
        try { com.google.firebase.FirebaseApp.getApps(appContext).isNotEmpty() } catch (e: Exception) { false }
    }
    var guestMode by remember { mutableStateOf(!firebaseReady) }
    val user by remember {
        if (firebaseReady) Firebase.auth.authStateFlow()
        else kotlinx.coroutines.flow.flowOf<com.google.firebase.auth.FirebaseUser?>(null)
    }.collectAsStateWithLifecycle(initialValue = if (firebaseReady) Firebase.auth.currentUser else null)

    val strings = remember(rootSettings.language) { stringsFor(rootSettings.language) }
    val layoutDir = if (rootSettings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDir
    ) {
        UpgradingSelfTheme(darkTheme = rootSettings.darkTheme) {
            val currentUser = user
            if (currentUser == null && guestMode) {
                key("guest") {
                    AuthenticatedLifeOsShell(uid = "guest", displayName = "Builder", prefs = prefs)
                }
            } else if (currentUser == null) {
                AuthScreen(
                    selectedLanguage = rootSettings.language,
                    onSelectLanguage = { lang ->
                        scope.launch { prefs.setLanguage(lang) }
                    },
                    onAuthSuccess = { },
                    onGuest = { guestMode = true }
                )
            } else {
                key(currentUser.uid) {
                    AuthenticatedLifeOsShell(
                        uid = currentUser.uid,
                        displayName = currentUser.displayName?.takeIf { it.isNotBlank() }
                            ?: currentUser.email?.substringBefore('@')
                            ?: "Builder",
                        prefs = prefs
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedLifeOsShell(
    uid: String,
    displayName: String,
    prefs: PreferencesStore
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val strings = LocalAppStrings.current

    val voiceManager = remember { VoiceCoachManager(appContext) }
    DisposableEffect(voiceManager) {
        onDispose { voiceManager.shutdown() }
    }

    val repository = remember(uid) {
        val dao = LifeOsDatabase.getInstance(appContext).dao()
        val syncManager = try {
            val dbId = appContext.getString(R.string.firestore_database_id)
            FirestoreSyncManager(FirebaseFirestore.getInstance(dbId))
        } catch (e: Exception) {
            FirestoreSyncManager(null)
        }
        LifeOsRepository(dao, syncManager, prefs)
    }
    val aiService = remember { GeminiAiService() }

    val lifeViewModel: LifeOsViewModel = viewModel(
        key = "life_$uid",
        factory = viewModelFactory {
            initializer {
                LifeOsViewModel(
                    repository = repository,
                    prefs = prefs,
                    aiService = aiService,
                    voiceManager = voiceManager,
                    currentUserId = uid,
                    displayName = displayName
                )
            }
        }
    )

    val modulesViewModel: ModulesViewModel = viewModel(
        key = "modules_$uid",
        factory = viewModelFactory {
            initializer {
                ModulesViewModel(
                    repository = repository,
                    aiService = aiService,
                    currentUserId = uid
                )
            }
        }
    )

    val settings by lifeViewModel.settings.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateBySlug(slug: String) {
        when (slug) {
            "dashboard" -> navigateTopLevel(RouteDashboard)
            "coach" -> navigateTopLevel(RouteCoach)
            "modules" -> navigateTopLevel(RouteModules)
            "analytics" -> navigateTopLevel(RouteAnalytics)
            "settings" -> navigateTopLevel(RouteSettings)
            "learning" -> navController.navigate(RouteLearning) { launchSingleTop = true }
            "career" -> navController.navigate(RouteCareer) { launchSingleTop = true }
            "finance" -> navController.navigate(RouteFinance) { launchSingleTop = true }
            "fitness" -> navController.navigate(RouteFitness) { launchSingleTop = true }
            "self_defense" -> navController.navigate(RouteSelfDefense) { launchSingleTop = true }
            "screen_control" -> navController.navigate(RouteScreenControl) { launchSingleTop = true }
            "voice_coach" -> navController.navigate(RouteVoiceCoach) { launchSingleTop = true }
            "deen" -> navController.navigate(RouteDeen) { launchSingleTop = true }
            "gamification" -> navController.navigate(RouteGamification) { launchSingleTop = true }
            "habits" -> navController.navigate(RouteHabits) { launchSingleTop = true }
            else -> navigateTopLevel(RouteDashboard)
        }
    }

    val topDestinations = listOf(
        Triple(RouteDashboard, strings.navDashboard, Icons.Rounded.SpaceDashboard),
        Triple(RouteCoach, strings.navCoach, Icons.Rounded.Psychology),
        Triple(RouteModules, strings.navModules, Icons.Rounded.Apps),
        Triple(RouteAnalytics, strings.navAnalytics, Icons.Rounded.Insights),
        Triple(RouteSettings, strings.navSettings, Icons.Rounded.Tune)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        topDestinations.forEachIndexed { idx, (routeObj, label, icon) ->
                            val selected = currentDest?.hasRoute(routeObj::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(routeObj) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_bar_item_$idx")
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(Modifier.height(12.dp))
                        topDestinations.forEachIndexed { idx, (routeObj, label, icon) ->
                            val selected = currentDest?.hasRoute(routeObj::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(routeObj) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_rail_item_$idx")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .imePadding()
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = RouteDashboard
                    ) {
                        composable<RouteDashboard> {
                            DashboardScreen(
                                viewModel = lifeViewModel,
                                onOpenRoute = { slug -> navigateBySlug(slug) },
                                onOpenLauncher = { navigateTopLevel(RouteModules) }
                            )
                        }
                        composable<RouteCoach> {
                            AiCoachScreen(viewModel = lifeViewModel)
                        }
                        composable<RouteModules> {
                            ModuleLauncherScreen(
                                deenEnabled = settings.deenEnabled,
                                onNavigate = { slug -> navigateBySlug(slug) }
                            )
                        }
                        composable<RouteAnalytics> {
                            AnalyticsScreen(
                                lifeViewModel = lifeViewModel,
                                modulesViewModel = modulesViewModel
                            )
                        }
                        composable<RouteSettings> {
                            SettingsScreen(
                                viewModel = lifeViewModel,
                                onSignedOut = { }
                            )
                        }
                        composable<RouteLearning> {
                            LearningScreen(
                                viewModel = modulesViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<RouteCareer> {
                            CareerScreen(
                                viewModel = modulesViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<RouteFinance> {
                            FinanceScreen(
                                viewModel = modulesViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<RouteFitness> {
                            FitnessScreen(
                                viewModel = modulesViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<RouteSelfDefense> {
                            SelfDefenseScreen(
                                viewModel = modulesViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<RouteScreenControl> {
                            ScreenControlScreen(
                                viewModel = modulesViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<RouteVoiceCoach> {
                            VoiceCoachScreen(
                                viewModel = lifeViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<RouteDeen> {
                            DeenScreen(
                                viewModel = modulesViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<RouteGamification> {
                            GamificationScreen(
                                viewModel = lifeViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<RouteHabits> {
                            HabitTrackerScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
