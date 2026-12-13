package com.example.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionDetailUiState
import com.example.data.model.JoinActionState
import com.example.data.model.SelectedArtworkFile
import com.example.data.model.SelectedAudioFile
import com.example.data.notifications.FcmNavigationTarget
import com.example.ui.screens.AudioSubmissionScreen
import com.example.ui.screens.CompetitionDetailStateHost
import com.example.ui.screens.CompetitionRegistrationScreen
import com.example.ui.screens.DrawingCompetitionDetailScreen
import com.example.ui.screens.DrawingSubmissionScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PremiumMembershipScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SingingCompetitionDetailScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StorytellingCompetitionDetailScreen
import com.example.ui.screens.VoiceoverCompetitionDetailScreen
import com.example.ui.screens.WinnersGalleryScreen
import com.example.ui.screens.admin.AdminCompetitionEditorScreen
import com.example.ui.screens.admin.AdminDashboardScreen
import com.example.viewmodel.TalentVerseUiState
import com.example.viewmodel.TalentVerseViewModel

object TalentVerseRoutes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val WINNERS = "winners"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"

    const val DRAWING_DETAIL = "drawing_detail/{competitionId}"
    const val SINGING_DETAIL = "singing_detail/{competitionId}"
    const val STORYTELLING_DETAIL = "storytelling_detail/{competitionId}"
    const val VOICEOVER_DETAIL = "voiceover_detail/{competitionId}"
    const val COMPETITION_DETAIL = "competition_detail/{competitionId}"
    const val REGISTRATION = "registration/{competitionId}"
    const val SUBMISSION = "submission/{competitionId}"
    const val PREMIUM_MEMBERSHIP = "premium_membership"
    const val ADMIN_DASHBOARD = "admin_dashboard"
    const val ADMIN_COMPETITION_EDITOR = "admin_competition_editor?competitionId={competitionId}"

    fun detailRouteFor(competition: Competition): String = when (competition.category) {
        CompetitionCategory.DRAWING -> "drawing_detail/${competition.id}"
        CompetitionCategory.SINGING -> "singing_detail/${competition.id}"
        CompetitionCategory.STORYTELLING -> "storytelling_detail/${competition.id}"
        CompetitionCategory.VOICEOVER -> "voiceover_detail/${competition.id}"
    }

    fun competitionDetailRoute(competitionId: String): String = "competition_detail/$competitionId"

    fun registrationRoute(competitionId: String): String = "registration/$competitionId"

    fun submissionRoute(competitionId: String): String = "submission/$competitionId"

    fun adminCompetitionEditorRoute(competitionId: String? = null): String =
        if (competitionId.isNullOrBlank()) {
            "admin_competition_editor"
        } else {
            "admin_competition_editor?competitionId=$competitionId"
        }
}

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = TalentVerseRoutes.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    TopLevelDestination(
        route = TalentVerseRoutes.EXPLORE,
        labelRes = R.string.nav_explore,
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_explore"
    ),
    TopLevelDestination(
        route = TalentVerseRoutes.WINNERS,
        labelRes = R.string.nav_winners,
        selectedIcon = Icons.Rounded.EmojiEvents,
        unselectedIcon = Icons.Outlined.EmojiEvents,
        testTag = "nav_winners"
    ),
    TopLevelDestination(
        route = TalentVerseRoutes.NOTIFICATIONS,
        labelRes = R.string.nav_notifications,
        selectedIcon = Icons.Rounded.Notifications,
        unselectedIcon = Icons.Outlined.Notifications,
        testTag = "nav_notifications"
    ),
    TopLevelDestination(
        route = TalentVerseRoutes.PROFILE,
        labelRes = R.string.nav_profile,
        selectedIcon = Icons.Rounded.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_profile"
    )
)

@Composable
fun TalentVerseApp(
    uiState: TalentVerseUiState,
    isDarkTheme: Boolean,
    viewModel: TalentVerseViewModel,
    navController: NavHostController = rememberNavController(),
    startDestination: String = TalentVerseRoutes.SPLASH,
    pendingFcmNavigation: FcmNavigationTarget? = null,
    onConsumeFcmNavigation: () -> Unit = {},
    onPushPermissionGranted: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onPickArtworkOverride: (((SelectedArtworkFile) -> Unit) -> Unit)? = null,
    onPickAudioOverride: (((SelectedAudioFile) -> Unit) -> Unit)? = null
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showChrome = currentRoute in TopLevelDestinations.map { it.route }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openExploreWithCategory(category: CompetitionCategory?) {
        viewModel.selectExploreCategory(category)
        viewModel.selectExploreStatus(null)
        navigateTopLevel(TalentVerseRoutes.EXPLORE)
    }

    fun openCompetitionDetail(competition: Competition) {
        navController.navigate(TalentVerseRoutes.detailRouteFor(competition))
    }

    // Consume push notification tap deep links once the NavHost is active
    LaunchedEffect(pendingFcmNavigation) {
        val target = pendingFcmNavigation ?: return@LaunchedEffect
        target.notificationId?.let { id ->
            viewModel.markNotificationRead(id)
        }
        when {
            target.opensWinnersGallery -> {
                navigateTopLevel(TalentVerseRoutes.WINNERS)
            }
            target.opensPremiumScreen -> {
                navController.navigate(TalentVerseRoutes.PREMIUM_MEMBERSHIP) {
                    launchSingleTop = true
                }
            }
            target.opensProfileTab != null -> {
                viewModel.selectProfileTab(target.opensProfileTab)
                navigateTopLevel(TalentVerseRoutes.PROFILE)
            }
            target.targetCompetitionId != null -> {
                val loadedComp = uiState.competitionById(target.targetCompetitionId)
                val route = if (loadedComp != null) {
                    TalentVerseRoutes.detailRouteFor(loadedComp)
                } else {
                    TalentVerseRoutes.competitionDetailRoute(target.targetCompetitionId)
                }
                navController.navigate(route) {
                    launchSingleTop = true
                }
            }
            target.opensExploreScreen -> {
                openExploreWithCategory(target.targetCategory)
            }
            else -> {
                navigateTopLevel(TalentVerseRoutes.NOTIFICATIONS)
            }
        }
        onConsumeFcmNavigation()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showChrome && !useNavigationRail) {
                    TalentVerseBottomBar(
                        currentRoute = currentRoute,
                        unreadNotifications = uiState.unreadNotificationsCount,
                        onSelectRoute = ::navigateTopLevel
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useNavigationRail) {
                    TalentVerseNavigationRail(
                        currentRoute = currentRoute,
                        unreadNotifications = uiState.unreadNotificationsCount,
                        onSelectRoute = ::navigateTopLevel
                    )
                }

                TalentVerseNavHost(
                    navController = navController,
                    startDestination = startDestination,
                    uiState = uiState,
                    isDarkTheme = isDarkTheme,
                    viewModel = viewModel,
                    onNavigateTopLevel = ::navigateTopLevel,
                    onOpenExploreWithCategory = ::openExploreWithCategory,
                    onOpenCompetitionDetail = ::openCompetitionDetail,
                    onPushPermissionGranted = onPushPermissionGranted,
                    onSignOut = onSignOut,
                    onPickArtworkOverride = onPickArtworkOverride,
                    onPickAudioOverride = onPickAudioOverride,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 920.dp)
                )
            }
        }
    }
}

@Composable
private fun TalentVerseBottomBar(
    currentRoute: String?,
    unreadNotifications: Int,
    onSelectRoute: (String) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        TopLevelDestinations.forEach { destination ->
            val selected = currentRoute == destination.route
            val label = stringResource(id = destination.labelRes)
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectRoute(destination.route) },
                modifier = Modifier.testTag(destination.testTag),
                icon = {
                    if (destination.route == TalentVerseRoutes.NOTIFICATIONS && unreadNotifications > 0) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    modifier = Modifier.testTag("nav_notifications_badge"),
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ) {
                                    Text(unreadNotifications.toString())
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                contentDescription = label
                            )
                        }
                    } else {
                        Icon(
                            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = label
                        )
                    }
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun TalentVerseNavigationRail(
    currentRoute: String?,
    unreadNotifications: Int,
    onSelectRoute: (String) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        TopLevelDestinations.forEach { destination ->
            val selected = currentRoute == destination.route
            val label = stringResource(id = destination.labelRes)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectRoute(destination.route) },
                modifier = Modifier.testTag(destination.testTag),
                icon = {
                    if (destination.route == TalentVerseRoutes.NOTIFICATIONS && unreadNotifications > 0) {
                        BadgedBox(
                            badge = {
                                Badge { Text(unreadNotifications.toString()) }
                            }
                        ) {
                            Icon(
                                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                contentDescription = label
                            )
                        }
                    } else {
                        Icon(
                            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = label
                        )
                    }
                },
                label = { Text(text = label, style = MaterialTheme.typography.labelSmall) }
            )
        }
    }
}

@Composable
private fun TalentVerseNavHost(
    navController: NavHostController,
    startDestination: String,
    uiState: TalentVerseUiState,
    isDarkTheme: Boolean,
    viewModel: TalentVerseViewModel,
    onNavigateTopLevel: (String) -> Unit,
    onOpenExploreWithCategory: (CompetitionCategory?) -> Unit,
    onOpenCompetitionDetail: (Competition) -> Unit,
    onPushPermissionGranted: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onPickArtworkOverride: (((SelectedArtworkFile) -> Unit) -> Unit)? = null,
    onPickAudioOverride: (((SelectedAudioFile) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier.fillMaxSize(),
        enterTransition = { fadeIn(tween(220)) },
        exitTransition = { fadeOut(tween(180)) }
    ) {
        // 1. Splash Screen
        composable(TalentVerseRoutes.SPLASH) {
            SplashScreen(
                onFinished = {
                    navController.navigate(TalentVerseRoutes.HOME) {
                        popUpTo(TalentVerseRoutes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        // 2. Home Dashboard
        composable(TalentVerseRoutes.HOME) {
            HomeScreen(
                uiState = uiState,
                isDarkTheme = isDarkTheme,
                onToggleTheme = { viewModel.toggleQuickDarkLight(isDarkTheme) },
                onOpenNotifications = { onNavigateTopLevel(TalentVerseRoutes.NOTIFICATIONS) },
                onOpenExplore = onOpenExploreWithCategory,
                onOpenCompetition = onOpenCompetitionDetail,
                onOpenWinnersGallery = { onNavigateTopLevel(TalentVerseRoutes.WINNERS) },
                onToggleBookmark = viewModel::toggleBookmark,
                onToggleReminder = viewModel::toggleReminder,
                onOpenMyCompetitions = {
                    viewModel.selectProfileTab(0)
                    onNavigateTopLevel(TalentVerseRoutes.PROFILE)
                },
                onOpenSubmission = { id ->
                    navController.navigate(TalentVerseRoutes.submissionRoute(id))
                },
                onOpenMySubmissions = {
                    viewModel.selectProfileTab(1)
                    onNavigateTopLevel(TalentVerseRoutes.PROFILE)
                },
                onLikeArtwork = viewModel::likeArtwork
            )
        }

        // 3. Explore Competitions
        composable(TalentVerseRoutes.EXPLORE) {
            ExploreScreen(
                uiState = uiState,
                onQueryChange = viewModel::updateExploreQuery,
                onSelectCategory = viewModel::selectExploreCategory,
                onSelectStatus = viewModel::selectExploreStatus,
                onClearFilters = viewModel::clearExploreFilters,
                onRetryLoad = viewModel::retryLoadCompetitions,
                onOpenCompetition = onOpenCompetitionDetail,
                onToggleBookmark = viewModel::toggleBookmark,
                onToggleReminder = viewModel::toggleReminder
            )
        }

        // 4. Drawing Competition Details
        composable(
            route = TalentVerseRoutes.DRAWING_DETAIL,
            arguments = listOf(navArgument("competitionId") { type = NavType.StringType }),
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(260)
                ) + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(240)
                ) + fadeOut(tween(180))
            }
        ) { entry ->
            val compId = entry.arguments?.getString("competitionId").orEmpty()
            DynamicCompetitionDetailRoute(
                competitionId = compId,
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenRegistration = { id ->
                    navController.navigate(TalentVerseRoutes.registrationRoute(id))
                },
                onOpenSubmission = { id ->
                    navController.navigate(TalentVerseRoutes.submissionRoute(id))
                },
                onOpenWinnersGallery = {
                    onNavigateTopLevel(TalentVerseRoutes.WINNERS)
                }
            )
        }

        // 5. Singing Competition Details
        composable(
            route = TalentVerseRoutes.SINGING_DETAIL,
            arguments = listOf(navArgument("competitionId") { type = NavType.StringType }),
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(260)
                ) + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(240)
                ) + fadeOut(tween(180))
            }
        ) { entry ->
            val compId = entry.arguments?.getString("competitionId").orEmpty()
            DynamicCompetitionDetailRoute(
                competitionId = compId,
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenRegistration = { id ->
                    navController.navigate(TalentVerseRoutes.registrationRoute(id))
                },
                onOpenSubmission = { id ->
                    navController.navigate(TalentVerseRoutes.submissionRoute(id))
                },
                onOpenWinnersGallery = {
                    onNavigateTopLevel(TalentVerseRoutes.WINNERS)
                }
            )
        }

        // 6. Storytelling Competition Details
        composable(
            route = TalentVerseRoutes.STORYTELLING_DETAIL,
            arguments = listOf(navArgument("competitionId") { type = NavType.StringType }),
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(260)
                ) + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(240)
                ) + fadeOut(tween(180))
            }
        ) { entry ->
            val compId = entry.arguments?.getString("competitionId").orEmpty()
            DynamicCompetitionDetailRoute(
                competitionId = compId,
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenRegistration = { id ->
                    navController.navigate(TalentVerseRoutes.registrationRoute(id))
                },
                onOpenSubmission = { id ->
                    navController.navigate(TalentVerseRoutes.submissionRoute(id))
                },
                onOpenWinnersGallery = {
                    onNavigateTopLevel(TalentVerseRoutes.WINNERS)
                }
            )
        }

        // Voiceover Competition Details (Category #4)
        composable(
            route = TalentVerseRoutes.VOICEOVER_DETAIL,
            arguments = listOf(navArgument("competitionId") { type = NavType.StringType }),
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(260)
                ) + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(240)
                ) + fadeOut(tween(180))
            }
        ) { entry ->
            val compId = entry.arguments?.getString("competitionId").orEmpty()
            DynamicCompetitionDetailRoute(
                competitionId = compId,
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenRegistration = { id ->
                    navController.navigate(TalentVerseRoutes.registrationRoute(id))
                },
                onOpenSubmission = { id ->
                    navController.navigate(TalentVerseRoutes.submissionRoute(id))
                },
                onOpenWinnersGallery = {
                    onNavigateTopLevel(TalentVerseRoutes.WINNERS)
                }
            )
        }

        // Generic Competition Detail Route (deep-link & Firestore ID-first ready)
        composable(
            route = TalentVerseRoutes.COMPETITION_DETAIL,
            arguments = listOf(navArgument("competitionId") { type = NavType.StringType }),
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(260)
                ) + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(240)
                ) + fadeOut(tween(180))
            }
        ) { entry ->
            val compId = entry.arguments?.getString("competitionId").orEmpty()
            DynamicCompetitionDetailRoute(
                competitionId = compId,
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenRegistration = { id ->
                    navController.navigate(TalentVerseRoutes.registrationRoute(id))
                },
                onOpenSubmission = { id ->
                    navController.navigate(TalentVerseRoutes.submissionRoute(id))
                },
                onOpenWinnersGallery = {
                    onNavigateTopLevel(TalentVerseRoutes.WINNERS)
                }
            )
        }

        // Competition Registration Screen
        composable(
            route = TalentVerseRoutes.REGISTRATION,
            arguments = listOf(navArgument("competitionId") { type = NavType.StringType }),
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Up,
                    animationSpec = tween(260)
                ) + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Down,
                    animationSpec = tween(240)
                ) + fadeOut(tween(180))
            }
        ) { entry ->
            val compId = entry.arguments?.getString("competitionId").orEmpty()
            val detailFlow = remember(compId, viewModel) {
                viewModel.observeCompetitionDetail(compId)
            }
            val detailState by detailFlow.collectAsStateWithLifecycle(
                initialValue = CompetitionDetailUiState.Loading
            )
            CompetitionDetailStateHost(
                detailState = detailState,
                onBack = { navController.popBackStack() },
                onRetry = viewModel::retryLoadCompetitions
            ) { competition ->
                CompetitionRegistrationScreen(
                    competition = competition,
                    existingRegistration = uiState.registrationFor(competition.id),
                    onBack = { navController.popBackStack() },
                    onSubmitRegistration = viewModel::registerForCompetition,
                    onOpenMyCompetitions = {
                        viewModel.selectProfileTab(0)
                        navController.popBackStack(TalentVerseRoutes.HOME, inclusive = false)
                        onNavigateTopLevel(TalentVerseRoutes.PROFILE)
                    },
                    onOpenSubmission = { id ->
                        navController.navigate(TalentVerseRoutes.submissionRoute(id))
                    }
                )
            }
        }

        // 7. Submission Screen
        composable(
            route = TalentVerseRoutes.SUBMISSION,
            arguments = listOf(navArgument("competitionId") { type = NavType.StringType }),
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Up,
                    animationSpec = tween(280)
                ) + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Down,
                    animationSpec = tween(240)
                ) + fadeOut(tween(180))
            }
        ) { entry ->
            val compId = entry.arguments?.getString("competitionId").orEmpty()
            val competition = uiState.competitionById(compId)
                ?: uiState.competitions.firstOrNull { it.resolveJoinActionState() == JoinActionState.CAN_JOIN }
                ?: uiState.competitions.firstOrNull()
            if (competition != null) {
                if (competition.category == CompetitionCategory.DRAWING) {
                    DrawingSubmissionScreen(
                        competition = competition,
                        existingRegistration = uiState.registrationFor(competition.id),
                        existingSubmission = uiState.submissionFor(competition.id),
                        onBack = {
                            viewModel.resetSubmissionUploadState()
                            navController.popBackStack()
                        },
                        onOpenRegistration = {
                            navController.navigate(TalentVerseRoutes.registrationRoute(competition.id))
                        },
                        onSubmitDrawingArtwork = viewModel::submitDrawingArtwork,
                        onOpenMySubmissions = {
                            viewModel.resetSubmissionUploadState()
                            viewModel.selectProfileTab(1)
                            navController.popBackStack(TalentVerseRoutes.HOME, inclusive = false)
                            onNavigateTopLevel(TalentVerseRoutes.PROFILE)
                        },
                        onPickArtworkOverride = onPickArtworkOverride,
                        uploadState = uiState.submissionUploadState,
                        onCancelUpload = { viewModel.cancelActiveSubmissionUpload() }
                    )
                } else {
                    AudioSubmissionScreen(
                        competition = competition,
                        existingRegistration = uiState.registrationFor(competition.id),
                        existingSubmission = uiState.submissionFor(competition.id),
                        onBack = {
                            viewModel.resetSubmissionUploadState()
                            navController.popBackStack()
                        },
                        onOpenRegistration = {
                            navController.navigate(TalentVerseRoutes.registrationRoute(competition.id))
                        },
                        onSubmitAudioEntry = viewModel::submitAudioEntry,
                        onOpenMySubmissions = {
                            viewModel.resetSubmissionUploadState()
                            viewModel.selectProfileTab(1)
                            navController.popBackStack(TalentVerseRoutes.HOME, inclusive = false)
                            onNavigateTopLevel(TalentVerseRoutes.PROFILE)
                        },
                        onPickAudioOverride = onPickAudioOverride,
                        uploadState = uiState.submissionUploadState,
                        onCancelUpload = { viewModel.cancelActiveSubmissionUpload() }
                    )
                }
            }
        }

        // 8. Winners Gallery
        composable(TalentVerseRoutes.WINNERS) {
            WinnersGalleryScreen(
                uiState = uiState,
                onSelectCategory = viewModel::selectWinnersCategory,
                onToggleApplause = viewModel::toggleWinnerApplause,
                onExploreCategory = { category -> onOpenExploreWithCategory(category) }
            )
        }

        // 9. User Profile
        composable(TalentVerseRoutes.PROFILE) {
            ProfileScreen(
                uiState = uiState,
                onSetThemeMode = viewModel::setThemeMode,
                onUpdateProfile = viewModel::updateProfile,
                onUpdateAvatar = viewModel::updateProfileAvatar,
                onOpenCompetition = onOpenCompetitionDetail,
                onToggleBookmark = viewModel::toggleBookmark,
                onToggleReminder = viewModel::toggleReminder,
                onOpenExplore = { onOpenExploreWithCategory(null) },
                onSelectTab = viewModel::selectProfileTab,
                onOpenSubmission = { id ->
                    navController.navigate(TalentVerseRoutes.submissionRoute(id))
                },
                onOpenPremiumMembership = {
                    navController.navigate(TalentVerseRoutes.PREMIUM_MEMBERSHIP)
                },
                onOpenAdminDashboard = {
                    navController.navigate(TalentVerseRoutes.ADMIN_DASHBOARD)
                },
                onSignOut = onSignOut,
                onSelectProfileTheme = viewModel::selectProfileTheme
            )
        }

        // 9b. TalentVerse Premium Membership (₹29/month • Play Billing Ready)
        composable(
            route = TalentVerseRoutes.PREMIUM_MEMBERSHIP,
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(260)
                ) + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(240)
                ) + fadeOut(tween(180))
            }
        ) {
            PremiumMembershipScreen(
                plan = uiState.membershipPlan,
                currentTier = uiState.profile.membershipTier,
                onBack = { navController.popBackStack() },
                onRequestSubscription = viewModel::requestPremiumSubscription,
                membershipStatus = uiState.membershipStatus,
                selectedTheme = uiState.profile.selectedProfileTheme,
                analytics = uiState.creatorAnalytics,
                onSelectProfileTheme = viewModel::selectProfileTheme
            )
        }

        // 10. Notifications
        composable(TalentVerseRoutes.NOTIFICATIONS) {
            NotificationsScreen(
                uiState = uiState,
                onNotificationClick = { notification ->
                    viewModel.markNotificationRead(notification.id)
                    when {
                        notification.opensWinnersGallery -> {
                            onNavigateTopLevel(TalentVerseRoutes.WINNERS)
                        }
                        notification.opensPremiumScreen -> {
                            navController.navigate(TalentVerseRoutes.PREMIUM_MEMBERSHIP)
                        }
                        notification.opensProfileTab != null -> {
                            viewModel.selectProfileTab(notification.opensProfileTab)
                            onNavigateTopLevel(TalentVerseRoutes.PROFILE)
                        }
                        notification.targetCompetitionId != null -> {
                            val target = uiState.competitionById(notification.targetCompetitionId)
                            if (target != null) {
                                onOpenCompetitionDetail(target)
                            } else {
                                onOpenExploreWithCategory(notification.targetCategory)
                            }
                        }
                        notification.opensExploreScreen -> {
                            onOpenExploreWithCategory(notification.targetCategory)
                        }
                    }
                },
                onMarkAllRead = viewModel::markAllNotificationsRead,
                onDeleteNotification = viewModel::deleteNotification,
                onUpdatePreferences = viewModel::updateNotificationPreferences,
                onPushPermissionGranted = onPushPermissionGranted
            )
        }

        // 11. Admin Dashboard (DEVELOPMENT ONLY — Firebase Auth + Admin Role Claims ready)
        composable(
            route = TalentVerseRoutes.ADMIN_DASHBOARD,
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(260)
                ) + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(240)
                ) + fadeOut(tween(180))
            }
        ) {
            if (uiState.authenticatedUser != null && !uiState.adminAccess.isAdminEnabled) {
                CompetitionDetailStateHost(
                    detailState = CompetitionDetailUiState.Error(
                        "Permission denied: Only server-verified TalentVerse admins can access the Admin Dashboard."
                    ),
                    onBack = { navController.popBackStack() },
                    onRetry = { navController.popBackStack() }
                ) {}
            } else {
                AdminDashboardScreen(
                    uiState = uiState,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { viewModel.toggleQuickDarkLight(isDarkTheme) },
                    onBack = { navController.popBackStack() },
                    onCreateCompetition = {
                        navController.navigate(TalentVerseRoutes.adminCompetitionEditorRoute(null))
                    },
                    onEditCompetition = { competitionId ->
                        navController.navigate(TalentVerseRoutes.adminCompetitionEditorRoute(competitionId))
                    },
                    onPreviewCompetition = onOpenCompetitionDetail,
                    onSetCompetitionPublished = viewModel::setCompetitionPublished,
                    onDeleteDraftCompetition = viewModel::deleteDraftCompetition,
                    onReviewSubmission = viewModel::reviewSubmission,
                    onSetGlobalAdsEnabled = viewModel::setGlobalAdsEnabled,
                    onSetAdPlacementEnabled = viewModel::setAdPlacementEnabled,
                    onPublishPlatformAnnouncement = viewModel::publishPlatformAnnouncement,
                    onSendCompetitionAnnouncement = viewModel::sendCompetitionAnnouncement,
                    onPublishWinnerAnnouncement = viewModel::publishWinnerAnnouncement,
                    onSetArtistFeatured = viewModel::setArtistFeatured,
                    onSetArtworkFeatured = viewModel::setArtworkFeatured,
                    onIssueCertificate = viewModel::issueCertificate,
                    onSetCertificateRevoked = viewModel::setCertificateRevoked,
                    onUpsertLeaderboardEntry = { uid, name, handle, category, score, wins ->
                        viewModel.upsertLeaderboardEntry(
                            userId = uid,
                            creatorName = name,
                            creatorHandle = handle,
                            category = category,
                            score = score,
                            competitionsWon = wins
                        )
                    }
                )
            }
        }

        // 12. Admin Competition Create / Edit Screen
        composable(
            route = TalentVerseRoutes.ADMIN_COMPETITION_EDITOR,
            arguments = listOf(
                navArgument("competitionId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            ),
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Up,
                    animationSpec = tween(260)
                ) + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Down,
                    animationSpec = tween(240)
                ) + fadeOut(tween(180))
            }
        ) { entry ->
            val compId = entry.arguments?.getString("competitionId")
            val existingCompetition = compId?.let { uiState.competitionById(it) }
            AdminCompetitionEditorScreen(
                existingCompetition = existingCompetition,
                onBack = { navController.popBackStack() },
                onSaveCompetition = viewModel::saveAdminCompetition,
                onSavedSuccess = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun DynamicCompetitionDetailRoute(
    competitionId: String,
    uiState: TalentVerseUiState,
    viewModel: TalentVerseViewModel,
    onBack: () -> Unit,
    onOpenRegistration: (String) -> Unit,
    onOpenSubmission: (String) -> Unit,
    onOpenWinnersGallery: () -> Unit
) {
    val detailFlow = remember(competitionId, viewModel) {
        viewModel.observeCompetitionDetail(competitionId)
    }
    val detailState by detailFlow.collectAsStateWithLifecycle(
        initialValue = CompetitionDetailUiState.Loading
    )

    CompetitionDetailStateHost(
        detailState = detailState,
        onBack = onBack,
        onRetry = viewModel::retryLoadCompetitions
    ) { competition ->
        val isBookmarked = competition.id in uiState.bookmarkedIds
        val isReminded = competition.id in uiState.remindedIds
        val existingRegistration = uiState.registrationFor(competition.id)
        val existingSubmission = uiState.submissionFor(competition.id)

        when (competition.category) {
            CompetitionCategory.DRAWING -> DrawingCompetitionDetailScreen(
                competition = competition,
                isBookmarked = isBookmarked,
                isReminded = isReminded,
                existingRegistration = existingRegistration,
                existingSubmission = existingSubmission,
                adNetworkConfig = uiState.adNetworkConfig,
                membershipTier = uiState.profile.membershipTier,
                onBack = onBack,
                onToggleBookmark = { viewModel.toggleBookmark(competition.id) },
                onToggleReminder = { viewModel.toggleReminder(competition.id) },
                onOpenRegistration = onOpenRegistration,
                onOpenSubmission = onOpenSubmission,
                onOpenWinnersGallery = onOpenWinnersGallery
            )

            CompetitionCategory.SINGING -> SingingCompetitionDetailScreen(
                competition = competition,
                isBookmarked = isBookmarked,
                isReminded = isReminded,
                existingRegistration = existingRegistration,
                existingSubmission = existingSubmission,
                adNetworkConfig = uiState.adNetworkConfig,
                membershipTier = uiState.profile.membershipTier,
                onBack = onBack,
                onToggleBookmark = { viewModel.toggleBookmark(competition.id) },
                onToggleReminder = { viewModel.toggleReminder(competition.id) },
                onOpenRegistration = onOpenRegistration,
                onOpenSubmission = onOpenSubmission,
                onOpenWinnersGallery = onOpenWinnersGallery
            )

            CompetitionCategory.STORYTELLING -> StorytellingCompetitionDetailScreen(
                competition = competition,
                isBookmarked = isBookmarked,
                isReminded = isReminded,
                existingRegistration = existingRegistration,
                existingSubmission = existingSubmission,
                adNetworkConfig = uiState.adNetworkConfig,
                membershipTier = uiState.profile.membershipTier,
                onBack = onBack,
                onToggleBookmark = { viewModel.toggleBookmark(competition.id) },
                onToggleReminder = { viewModel.toggleReminder(competition.id) },
                onOpenRegistration = onOpenRegistration,
                onOpenSubmission = onOpenSubmission,
                onOpenWinnersGallery = onOpenWinnersGallery
            )

            CompetitionCategory.VOICEOVER -> VoiceoverCompetitionDetailScreen(
                competition = competition,
                isBookmarked = isBookmarked,
                isReminded = isReminded,
                existingRegistration = existingRegistration,
                existingSubmission = existingSubmission,
                adNetworkConfig = uiState.adNetworkConfig,
                membershipTier = uiState.profile.membershipTier,
                onBack = onBack,
                onToggleBookmark = { viewModel.toggleBookmark(competition.id) },
                onToggleReminder = { viewModel.toggleReminder(competition.id) },
                onOpenRegistration = onOpenRegistration,
                onOpenSubmission = onOpenSubmission,
                onOpenWinnersGallery = onOpenWinnersGallery
            )
        }
    }
}
