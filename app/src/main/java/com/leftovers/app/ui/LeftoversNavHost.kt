package com.leftovers.app.ui

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.leftovers.app.R
import com.leftovers.app.ui.components.Haptics
import com.leftovers.app.ui.components.AddButton
import com.leftovers.app.ui.components.AddChoice
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.rememberCoroutineScope
import com.leftovers.app.ui.components.LocalUndo
import com.leftovers.app.ui.components.drawAurora
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.Capsule
import com.leftovers.app.ui.components.UndoBar
import com.leftovers.app.ui.components.UndoRequest
import com.leftovers.app.ui.components.UndoState
import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.animateFloat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.LocalNavAnimatedScope
import com.leftovers.app.ui.components.LocalSharedTransitionScope
import com.leftovers.app.ui.components.frosted
import com.leftovers.app.ui.components.glassBorder
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.screens.AccountsScreen
import com.leftovers.app.ui.screens.AssistantScreen
import com.leftovers.app.ui.screens.BudgetPlanScreen
import com.leftovers.app.ui.screens.BudgetsScreen
import com.leftovers.app.ui.screens.CategoriesScreen
import com.leftovers.app.ui.screens.ActivityRequest
import com.leftovers.app.ui.screens.DebtsScreen
import com.leftovers.app.ui.screens.NoticesScreen
import com.leftovers.app.ui.screens.TypeFilter
import com.leftovers.app.data.TxType
import com.leftovers.app.ui.screens.DeletedScreen
import com.leftovers.app.ui.screens.EditorScreen
import com.leftovers.app.ui.screens.GoalDetailScreen
import com.leftovers.app.ui.screens.GoalsScreen
import com.leftovers.app.ui.screens.HistoryScreen
import com.leftovers.app.ui.screens.HomeScreen
import com.leftovers.app.ui.screens.PlanScreen
import com.leftovers.app.ui.screens.RecapScreen
import com.leftovers.app.ui.screens.SettingsScreen
import com.leftovers.app.ui.screens.StatsScreen
import com.leftovers.app.ui.screens.SubscriptionsScreen
import com.leftovers.app.ui.theme.LocalAppColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map

private object Routes {
    const val HOME = "home"
    const val ACTIVITY = "activity"
    const val INSIGHTS = "insights"
    const val PLAN = "plan"
    const val DEBTS = "debts"
    const val DELETED = "deleted"
    const val ADD = "add?day={day}&amount={amount}&note={note}&sms={sms}&text={text}&income={income}&transfer={transfer}&editTransfer={editTransfer}&speak={speak}&photo={photo}&paidBy={paidBy}"
    const val EDIT = "edit/{id}"
    const val BUDGET = "budget"
    const val BUDGET_PLAN = "budget/plan"
    const val SUBSCRIPTIONS = "subscriptions?income={income}&open={open}"
    /** [open] is a subscription to show straight away, or -1. */
    fun subscriptions(income: Boolean = false, open: Long = -1) = "subscriptions?income=$income&open=$open"
    const val GOALS = "goals"
    const val SHOPPING = "shopping"
    const val DETECTED = "detected"
    const val GOAL = "goals/{id}"
    const val ACCOUNTS = "accounts"
    const val RECAP = "recap/{month}"
    const val SETTINGS = "settings"
    /** Settings opened at one of its pages ([SettingsIndex]'s titles). */
    const val SETTINGS_PAGE = "settings-page/{page}"
    fun settingsPage(page: String) = "settings-page/" + android.net.Uri.encode(page)
    const val NOTICES = "notices"
    const val CATEGORIES = "categories"
    const val HELP = "help?focus={focus}"
    /** Help & features; a page's intro key as [focus] opens it on that page's steps. */
    fun help(focus: String = "") = "help?focus=$focus"
    const val ASSISTANT = "assistant?ask={ask}"
    /** Opens the assistant; a non-empty [ask] is sent as the first question. */
    fun assistant(ask: String = "") = "assistant?ask=" + android.net.Uri.encode(ask)

    /** [transfer]: opens on the Transfer page, from (or to) that account; 0 for no account in particular. */
    fun add(day: Long = -1L, amount: Long = -1L, note: String = "", sms: Long = -1L, text: String = "", income: Boolean = false, transfer: Long = -1L, editTransfer: Long = -1L, speak: Boolean = false, photo: Boolean = false, paidBy: String = "") =
        "add?day=$day&amount=$amount&note=${Uri.encode(note)}&sms=$sms&text=${Uri.encode(text.take(2000))}&income=$income&transfer=$transfer&editTransfer=$editTransfer&speak=$speak&photo=$photo&paidBy=${Uri.encode(paidBy)}"

    /** A saved transfer, opened on the Transfer page to change or delete it. */
    fun editTransfer(id: Long) = add(editTransfer = id)
    fun edit(id: Long) = "edit/$id"
    fun goal(id: Long) = "goals/$id"
    fun recap(month: String) = "recap/$month"

    /** In dock order, left to right; a sideways swipe moves to the neighbour. */
    val tabOrder = listOf(HOME, ACTIVITY, INSIGHTS, PLAN)
    val tabs = tabOrder.toSet()
}

private data class Tab(val route: String, val icon: ImageVector, @StringRes val labelRes: Int)

private val tabs = listOf(
    Tab(Routes.HOME, Lucide.House, R.string.tab_home),
    Tab(Routes.ACTIVITY, Lucide.ReceiptText, R.string.tab_activity),
    Tab(Routes.INSIGHTS, Lucide.ChartPie, R.string.tab_insights),
    Tab(Routes.PLAN, Lucide.Target, R.string.tab_plan),
)

/**
 * Fixed-length easing for screen changes. A back swipe scrubs these animations with the finger
 * (predictive back), which works smoothly with tweens but makes spring animations jump.
 */
private val navTween = tween<IntOffset>(340, easing = FastOutSlowInEasing)

private fun NavBackStackEntry.route() = destination.route.orEmpty()
private fun NavBackStackEntry.isTab() = route() in Routes.tabs
private fun NavBackStackEntry.isAdd() = route().startsWith("add") || route().startsWith("edit")
private fun NavBackStackEntry.isSheet() = route().startsWith("recap")

/** Moving right along the dock, which slides like going forward; left slides like going back. */
private fun forward(from: NavBackStackEntry, to: NavBackStackEntry) =
    Routes.tabOrder.indexOf(to.route()) > Routes.tabOrder.indexOf(from.route())

/** Registers a screen and hands its animation scope to shared-element modifiers. */
private fun NavGraphBuilder.screen(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(route, arguments) { entry ->
    CompositionLocalProvider(LocalNavAnimatedScope provides this) { content(entry) }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LeftoversNavHost(
    openAdd: Boolean = false,
    onOpenAddHandled: () -> Unit = {},
    shortcutScreen: String? = null,
    onShortcutHandled: () -> Unit = {},
    sharedOwed: com.leftovers.app.util.SharedOwed.Shared? = null,
    onSharedHandled: () -> Unit = {},
    sharedEntries: com.leftovers.app.util.SharedEntries.Shared? = null,
    onSharedEntriesHandled: () -> Unit = {},
    /** Text shared into Leftovers from another app, like a bank message (#76). */
    sharedText: String? = null,
    onSharedTextHandled: () -> Unit = {},
) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    // Only while there is a screen to go back to: a quick second tap on a back arrow used to remove Home itself,
    // leaving an empty screen with just the tab bar.
    val back: () -> Unit = { if (nav.previousBackStackEntry != null) nav.popBackStack() }
    val idArg = listOf(navArgument("id") { type = NavType.LongType })
    var toast by remember { mutableStateOf<String?>(null) }
    // A filter Home asked Activity to open with.
    var activityRequest by remember { mutableStateOf<ActivityRequest?>(null) }
    val appScope = rememberCoroutineScope()
    val undo = remember { UndoState(appScope) }
    val onTab = currentRoute in Routes.tabs
    val view = androidx.compose.ui.platform.LocalView.current
    val colors = LocalAppColors.current
    // The tab bar is liquid glass on Android 13 and newer (it bends the picture behind it with a GPU shader),
    // while glass effects are on; otherwise it's the frosted bar.
    val liquid = android.os.Build.VERSION.SDK_INT >= 33 && colors.glass.alpha < 0.9f
    // What the tab bar bends: the aurora and the screen above it, recorded apart from what's shown.
    val onDrawBackdrop = remember(colors) { { scope: androidx.compose.ui.graphics.drawscope.ContentDrawScope -> scope.drawAurora(colors); scope.drawContent() } }
    val backdrop = rememberLayerBackdrop(onDraw = onDrawBackdrop)
    val popups = remember { com.leftovers.app.ui.components.PopupLayer() }

    // A newer version found while the app is in use: said once at the top, on whatever screen is open.
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val appSettings by remember { (appContext as com.leftovers.app.LeftoversApp).container.settings.settings }
        .collectAsStateWithLifecycle(null)
    var updateBanner by remember { mutableStateOf<com.leftovers.app.util.UpdateCheck.Release?>(null) }
    LaunchedEffect(appSettings?.updateAvailable, appSettings?.updateSeen) {
        val found = appSettings?.updateAvailable?.takeIf { it != appSettings?.updateSeen } ?: return@LaunchedEffect
        val release = com.leftovers.app.util.UpdateCheck.decode(found)
            ?.takeIf { com.leftovers.app.util.UpdateCheck.isNewerThanInstalled(appContext, it) } ?: return@LaunchedEffect
        if (!com.leftovers.app.util.UpdateCheck.bannerOnce(appContext, found)) return@LaunchedEffect
        updateBanner = release
        delay(8000)
        updateBanner = null
    }
    // A page a new user hasn't opened before gets its intro once they've arrived, not over the way in.
    var pageIntro by remember { mutableStateOf<com.leftovers.app.util.PageIntros.Intro?>(null) }
    LaunchedEffect(currentRoute, appSettings?.pageIntros) {
        pageIntro = null
        val s = appSettings ?: return@LaunchedEffect
        val due = com.leftovers.app.util.PageIntros.due(currentRoute, s.pageIntros, s.introsSeen) ?: return@LaunchedEffect
        delay(650)
        pageIntro = due
    }
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2400)
            toast = null
        }
    }
    // Each Undo stays for its full time, whichever tab the user moves to.
    LaunchedEffect(undo.current) {
        val shown = undo.current ?: return@LaunchedEffect
        delay(UndoState.VISIBLE_MS)
        undo.dismiss(shown)
    }
    LaunchedEffect(openAdd) {
        if (openAdd) {
            nav.navigate(Routes.add())
            onOpenAddHandled()
        }
    }
    // A long press on the app icon: straight to adding income, or to the shopping list.
    LaunchedEffect(shortcutScreen) {
        when (shortcutScreen) {
            com.leftovers.app.util.AppShortcuts.SCREEN_INCOME -> nav.navigate(Routes.add(income = true))
            com.leftovers.app.util.AppShortcuts.SCREEN_SHOPPING -> nav.navigate(Routes.SHOPPING)
            com.leftovers.app.util.AppShortcuts.SCREEN_SUBSCRIPTIONS -> nav.navigate(Routes.subscriptions()) { launchSingleTop = true }
            // From the notification that a new version is out.
            com.leftovers.app.util.AppShortcuts.SCREEN_UPDATES -> nav.navigate(Routes.NOTICES) { launchSingleTop = true }
            else -> return@LaunchedEffect
        }
        onShortcutHandled()
    }

    val swipeThreshold = with(LocalDensity.current) { 72.dp.toPx() }

    SharedTransitionLayout(Modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalSharedTransitionScope provides this,
            LocalUndo provides undo,
            com.leftovers.app.ui.components.LocalScreenBackdrop provides if (liquid) backdrop else null,
            com.leftovers.app.ui.components.LocalPopupLayer provides popups,
        ) {
            Box(Modifier.fillMaxSize()) {
                NavHost(
                    navController = nav,
                    startDestination = Routes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (liquid) Modifier.layerBackdrop(backdrop) else Modifier)
                        // Swipe sideways on a tab to move to the next one. Anything inside that handles its own
                        // sideways drag (swipeable rows, scrolling card rows, the chart) gets it first.
                        .pointerInput(currentRoute) {
                            val index = Routes.tabOrder.indexOf(currentRoute)
                            if (index < 0) return@pointerInput
                            var dx = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { dx = 0f },
                                onDragEnd = {
                                    val next = when {
                                        dx < -swipeThreshold -> index + 1
                                        dx > swipeThreshold -> index - 1
                                        else -> index
                                    }
                                    if (next != index && next in Routes.tabOrder.indices) nav.switchTab(Routes.tabOrder[next])
                                },
                            ) { _, amount -> dx += amount }
                        },
                    enterTransition = {
                        when {
                            // Add and edit slide up like a sheet: moving a finished layout is cheap and never stretches text.
                            targetState.isAdd() -> slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 5 } + fadeIn(tween(220))
                            targetState.isSheet() -> slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200))
                            // Tabs move like going forward and back (Activity back to Home was the one that felt right):
                            // the page that leaves slides all the way off, the one that arrives glides in from a quarter
                            // of the way, in the direction of the dock.
                            targetState.isTab() && initialState.isTab() -> if (forward(initialState, targetState)) {
                                slideIntoContainer(SlideDirection.Start, navTween) + fadeIn(tween(220))
                            } else {
                                slideIntoContainer(SlideDirection.End, navTween) { it / 4 } + fadeIn(tween(220))
                            }
                            else -> slideIntoContainer(SlideDirection.Start, navTween) + fadeIn(tween(220))
                        }
                    },
                    exitTransition = {
                        when {
                            // Scaling the screen behind would re-render its frosted blur every frame.
                            targetState.isAdd() -> fadeOut(tween(220))
                            targetState.isSheet() -> fadeOut(tween(300))
                            targetState.isTab() && initialState.isTab() -> if (forward(initialState, targetState)) {
                                slideOutOfContainer(SlideDirection.Start, navTween) { it / 4 } + fadeOut(tween(220))
                            } else {
                                slideOutOfContainer(SlideDirection.End, navTween) + fadeOut(tween(220))
                            }
                            else -> slideOutOfContainer(SlideDirection.Start, navTween) { it / 4 } + fadeOut(tween(220))
                        }
                    },
                    popEnterTransition = {
                        when {
                            initialState.isAdd() -> fadeIn(tween(220))
                            initialState.isSheet() -> fadeIn(tween(300))
                            targetState.isTab() && initialState.isTab() && forward(initialState, targetState) ->
                                slideIntoContainer(SlideDirection.Start, navTween) + fadeIn(tween(220))
                            else -> slideIntoContainer(SlideDirection.End, navTween) { it / 4 } + fadeIn(tween(220))
                        }
                    },
                    popExitTransition = {
                        when {
                            initialState.isAdd() -> slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { it / 5 } + fadeOut(tween(200))
                            initialState.isSheet() -> slideOutVertically(tween(360, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(260))
                            targetState.isTab() && initialState.isTab() && forward(initialState, targetState) ->
                                slideOutOfContainer(SlideDirection.Start, navTween) { it / 4 } + fadeOut(tween(220))
                            else -> slideOutOfContainer(SlideDirection.End, navTween) + fadeOut(tween(220))
                        }
                    },
                ) {
                    screen(Routes.HOME) {
                        HomeScreen(
                            onOpenBudget = { nav.navigate(Routes.BUDGET) },
                            onOpenActivity = { type, accountId ->
                                val filter = when (type) {
                                    TxType.EXPENSE -> TypeFilter.EXPENSE
                                    TxType.INCOME -> TypeFilter.INCOME
                                    null -> TypeFilter.ALL
                                }
                                activityRequest = ActivityRequest(filter, accountId)
                                nav.switchTab(Routes.ACTIVITY)
                            },
                            onOpenBag = {
                                activityRequest = ActivityRequest(TypeFilter.ALL, bag = it)
                                nav.switchTab(Routes.ACTIVITY)
                            },
                            onOpenSubscriptions = { income -> nav.navigate(Routes.subscriptions(income)) },
                            onOpenGoal = { nav.navigate(Routes.goal(it)) },
                            onOpenGoals = { nav.navigate(Routes.GOALS) },
                            onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                            onOpenNotices = { nav.navigate(Routes.NOTICES) },
                            onOpenTransaction = { nav.navigate(Routes.edit(it)) },
                            onEditTransfer = { nav.navigate(Routes.editTransfer(it)) },
                            onReviewSms = { s -> nav.navigate(Routes.add(s.epochDay, s.amountMinor, s.merchant, s.id)) },
                            onOpenDetected = { nav.navigate(Routes.DETECTED) },
                            onOpenRecap = { nav.navigate(Routes.recap(it.toString())) },
                            onOpenAccounts = { nav.navigate(Routes.ACCOUNTS) },
                            onOpenDetection = { nav.navigate(Routes.settingsPage(com.leftovers.app.ui.screens.SettingsIndex.DETECTION)) },
                            onTransfer = { nav.navigate(Routes.add(transfer = it ?: 0L)) },
                            onOpenAssistant = { nav.navigate(Routes.assistant()) },
                            onOpenDebts = { nav.navigate(Routes.DEBTS) },
                            onPaidFor = { nav.navigate(Routes.add(paidBy = it)) },
                            onOpenShopping = { nav.navigate(Routes.SHOPPING) },
                            onOpenSubscription = { r -> nav.navigate(Routes.subscriptions(r.type == TxType.INCOME, r.id)) },
                        )
                    }
                    screen(Routes.ASSISTANT, listOf(navArgument("ask") { type = NavType.StringType; defaultValue = "" })) { entry ->
                        AssistantScreen(onBack = back, ask = entry.arguments?.getString("ask").orEmpty(), onOpen = { target ->
                            // A tab opens as if tapped in the tab bar, leaving the chat behind, so the app is just the app
                            // again (the chat is kept by the activity and is there on coming back). Other pages open over
                            // the chat, so back returns to it.
                            val place = when (target) {
                                is com.leftovers.app.ai.OpenTarget.Page -> target.place
                                is com.leftovers.app.ai.OpenTarget.Entry -> { nav.navigate(Routes.edit(target.id)); return@AssistantScreen }
                                is com.leftovers.app.ai.OpenTarget.Goal -> { nav.navigate(Routes.goal(target.id)); return@AssistantScreen }
                                is com.leftovers.app.ai.OpenTarget.Subscription -> { nav.navigate(Routes.subscriptions(target.income, target.id)); return@AssistantScreen }
                                is com.leftovers.app.ai.OpenTarget.Recap -> { nav.navigate(Routes.recap(target.period)); return@AssistantScreen }
                                com.leftovers.app.ai.OpenTarget.Help -> { nav.navigate(Routes.help()); return@AssistantScreen }
                                com.leftovers.app.ai.OpenTarget.Detected -> { nav.navigate(Routes.DETECTED); return@AssistantScreen }
                                com.leftovers.app.ai.OpenTarget.AddIncome -> { nav.navigate(Routes.add(income = true)); return@AssistantScreen }
                                com.leftovers.app.ai.OpenTarget.Transfer -> { nav.navigate(Routes.add(transfer = 0L)); return@AssistantScreen }
                            }
                            when (place) {
                                com.leftovers.app.util.HelpGuide.Place.HOME -> nav.switchTab(Routes.HOME)
                                com.leftovers.app.util.HelpGuide.Place.ACTIVITY -> nav.switchTab(Routes.ACTIVITY)
                                com.leftovers.app.util.HelpGuide.Place.INSIGHTS -> nav.switchTab(Routes.INSIGHTS)
                                com.leftovers.app.util.HelpGuide.Place.PLAN -> nav.switchTab(Routes.PLAN)
                                com.leftovers.app.util.HelpGuide.Place.ADD -> nav.navigate(Routes.add())
                                com.leftovers.app.util.HelpGuide.Place.ACCOUNTS -> nav.navigate(Routes.ACCOUNTS)
                                com.leftovers.app.util.HelpGuide.Place.BUDGET -> nav.navigate(Routes.BUDGET)
                                com.leftovers.app.util.HelpGuide.Place.BUDGET_PLAN -> nav.navigate(Routes.BUDGET_PLAN)
                                com.leftovers.app.util.HelpGuide.Place.SUBSCRIPTIONS -> nav.navigate(Routes.subscriptions())
                                com.leftovers.app.util.HelpGuide.Place.GOALS -> nav.navigate(Routes.GOALS)
                                com.leftovers.app.util.HelpGuide.Place.DEBTS -> nav.navigate(Routes.DEBTS)
                                com.leftovers.app.util.HelpGuide.Place.CATEGORIES -> nav.navigate(Routes.CATEGORIES)
                                com.leftovers.app.util.HelpGuide.Place.SETTINGS -> nav.navigate(Routes.SETTINGS)
                                com.leftovers.app.util.HelpGuide.Place.DELETED -> nav.navigate(Routes.DELETED)
                                com.leftovers.app.util.HelpGuide.Place.NOTICES -> nav.navigate(Routes.NOTICES)
                                com.leftovers.app.util.HelpGuide.Place.SHOPPING -> nav.navigate(Routes.SHOPPING)
                                com.leftovers.app.util.HelpGuide.Place.ASSISTANT -> {}
                            }
                        })
                    }
                    screen(Routes.ACTIVITY) {
                        HistoryScreen(
                            onOpenTransaction = { nav.navigate(Routes.edit(it)) },
                            onEditTransfer = { nav.navigate(Routes.editTransfer(it)) },
                            onAddForDay = { nav.navigate(Routes.add(day = it.toEpochDay())) },
                            onOpenSubscriptions = { income -> nav.navigate(Routes.subscriptions(income)) },
                            onOpenDebts = { nav.navigate(Routes.DEBTS) },
                            requestedFilter = activityRequest,
                            onRequestHandled = { activityRequest = null },
                        )
                    }
                    screen(Routes.INSIGHTS) {
                        StatsScreen(
                            onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                            onOpenRecap = { nav.navigate(Routes.recap(it.toString())) },
                            onOpenYear = { nav.navigate(Routes.recap(it.toString())) },
                            onOpenTransaction = { nav.navigate(Routes.edit(it)) },
                            onEditTransfer = { nav.navigate(Routes.editTransfer(it)) },
                            onOpenBag = {
                                activityRequest = ActivityRequest(TypeFilter.ALL, bag = it)
                                nav.switchTab(Routes.ACTIVITY)
                            },
                            onAskAi = { nav.navigate(Routes.assistant(it)) },
                        )
                    }
                    screen(Routes.PLAN) {
                        PlanScreen(
                            onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                            onOpenBudget = { nav.navigate(Routes.BUDGET) },
                            onEditPlan = { nav.navigate(Routes.BUDGET_PLAN) },
                            onOpenSubscriptions = { nav.navigate(Routes.subscriptions()) },
                            onOpenGoals = { nav.navigate(Routes.GOALS) },
                            onOpenGoal = { nav.navigate(Routes.goal(it)) },
                            onOpenCategories = { nav.navigate(Routes.CATEGORIES) },
                            onOpenDebts = { nav.navigate(Routes.DEBTS) },
                            onOpenShopping = { nav.navigate(Routes.SHOPPING) },
                        )
                    }
                    screen(Routes.NOTICES) { NoticesScreen(onBack = back) }
                    screen(Routes.DEBTS) { DebtsScreen(onBack = back, onOpenBill = { nav.navigate(Routes.edit(it)) }, onPaidFor = { nav.navigate(Routes.add(paidBy = it)) }) }
                    screen(Routes.DELETED) { DeletedScreen(onBack = back) }
                    screen(
                        Routes.ADD,
                        listOf(
                            navArgument("day") { type = NavType.LongType; defaultValue = -1L },
                            navArgument("amount") { type = NavType.LongType; defaultValue = -1L },
                            navArgument("note") { type = NavType.StringType; defaultValue = "" },
                            navArgument("sms") { type = NavType.LongType; defaultValue = -1L },
                            // A bank message shared into Leftovers (#76): the add screen reads it and fills itself in.
                            navArgument("text") { type = NavType.StringType; defaultValue = "" },
                            navArgument("income") { type = NavType.BoolType; defaultValue = false },
                            navArgument("transfer") { type = NavType.LongType; defaultValue = -1L },
                            navArgument("editTransfer") { type = NavType.LongType; defaultValue = -1L },
                            // Speak it, from a long press on the add button (#98).
                            navArgument("speak") { type = NavType.BoolType; defaultValue = false },
                            navArgument("photo") { type = NavType.BoolType; defaultValue = false },
                            // From Money owed: something that person bought you.
                            navArgument("paidBy") { type = NavType.StringType; defaultValue = "" },
                        ),
                    ) {
                        EditorScreen(
                            onClose = back,
                            onSaved = {
                                toast = it
                                Haptics.confirm(view)
                                back()
                            },
                            onManageCategories = { nav.navigate(Routes.CATEGORIES) },
                        )
                    }
                    screen(Routes.EDIT, idArg) {
                        EditorScreen(
                            onClose = back,
                            onSaved = {
                                toast = it
                                Haptics.confirm(view)
                                back()
                            },
                            onManageCategories = { nav.navigate(Routes.CATEGORIES) },
                        )
                    }
                    screen(Routes.BUDGET) {
                        BudgetsScreen(
                            onBack = back,
                            onEditPlan = { nav.navigate(Routes.BUDGET_PLAN) },
                            onOpenSubscriptions = { nav.navigate(Routes.subscriptions()) },
                            onOpenGoals = { nav.navigate(Routes.GOALS) },
                            onAdd = { note -> nav.navigate(Routes.add(note = note)) },
                            onSeeEntries = { tag ->
                                activityRequest = ActivityRequest(TypeFilter.EXPENSE, tag = tag)
                                nav.switchTab(Routes.ACTIVITY)
                            },
                            onOpenEntry = { nav.navigate(Routes.edit(it)) },
                        )
                    }
                    screen(Routes.BUDGET_PLAN) { BudgetPlanScreen(onBack = back) }
                    screen(
                        Routes.SUBSCRIPTIONS,
                        listOf(
                            navArgument("income") { type = NavType.BoolType; defaultValue = false },
                            navArgument("open") { type = NavType.LongType; defaultValue = -1L },
                        ),
                    ) { entry ->
                        SubscriptionsScreen(
                            onBack = back,
                            startOnIncome = entry.arguments?.getBoolean("income") == true,
                            openId = entry.arguments?.getLong("open") ?: -1L,
                        )
                    }
                    screen(Routes.GOALS) { GoalsScreen(onBack = back, onOpenGoal = { nav.navigate(Routes.goal(it)) }) }
                    screen(Routes.SHOPPING) { com.leftovers.app.ui.screens.ShoppingListScreen(onBack = back) }
                    screen(Routes.DETECTED) {
                        com.leftovers.app.ui.screens.DetectedPaymentsScreen(
                            onBack = back,
                            onReviewSms = { s -> nav.navigate(Routes.add(s.epochDay, s.amountMinor, s.merchant, s.id)) },
                        )
                    }
                    screen(Routes.GOAL, idArg) { GoalDetailScreen(onBack = back) }
                    screen(Routes.ACCOUNTS) {
                        AccountsScreen(
                            onBack = back,
                            onOpenTransaction = { nav.navigate(Routes.edit(it)) },
                            onTransfer = { nav.navigate(Routes.add(transfer = it ?: 0L)) },
                            onOpenDebts = { nav.navigate(Routes.DEBTS) },
                        )
                    }
                    screen(Routes.RECAP, listOf(navArgument("month") { type = NavType.StringType })) { RecapScreen(onClose = back) }
                    screen(Routes.SETTINGS) {
                        SettingsScreen(
                            onBack = back,
                            onManageCategories = { nav.navigate(Routes.CATEGORIES) },
                            onOpenAccounts = { nav.navigate(Routes.ACCOUNTS) },
                            onOpenDeleted = { nav.navigate(Routes.DELETED) },
                            onOpenHelp = { nav.navigate(Routes.help()) },
                        )
                    }
                    screen(Routes.SETTINGS_PAGE, listOf(navArgument("page") { type = NavType.StringType })) { entry ->
                        SettingsScreen(
                            onBack = back,
                            onManageCategories = { nav.navigate(Routes.CATEGORIES) },
                            onOpenAccounts = { nav.navigate(Routes.ACCOUNTS) },
                            onOpenDeleted = { nav.navigate(Routes.DELETED) },
                            onOpenHelp = { nav.navigate(Routes.help()) },
                            startPage = entry.arguments?.getString("page"),
                        )
                    }
                    screen(Routes.HELP, listOf(navArgument("focus") { type = NavType.StringType; defaultValue = "" })) { entry ->
                        com.leftovers.app.ui.screens.HelpScreen(
                            onBack = back,
                            focus = entry.arguments?.getString("focus").orEmpty(),
                            onAsk = { nav.navigate(Routes.assistant()) },
                        ) { place ->
                            when (place) {
                                // A tab opens as if tapped in the tab bar, leaving Settings and the guide behind, so
                                // the app works as usual from there. Opened on top of the guide, a tab was a second
                                // copy of it, and the tab bar and back went the wrong way after. Other pages open over
                                // the guide, and back returns to it.
                                com.leftovers.app.util.HelpGuide.Place.HOME -> nav.switchTab(Routes.HOME)
                                com.leftovers.app.util.HelpGuide.Place.ACTIVITY -> nav.switchTab(Routes.ACTIVITY)
                                com.leftovers.app.util.HelpGuide.Place.INSIGHTS -> nav.switchTab(Routes.INSIGHTS)
                                com.leftovers.app.util.HelpGuide.Place.PLAN -> nav.switchTab(Routes.PLAN)
                                com.leftovers.app.util.HelpGuide.Place.ADD -> nav.navigate(Routes.add())
                                com.leftovers.app.util.HelpGuide.Place.ACCOUNTS -> nav.navigate(Routes.ACCOUNTS)
                                com.leftovers.app.util.HelpGuide.Place.BUDGET -> nav.navigate(Routes.BUDGET)
                                com.leftovers.app.util.HelpGuide.Place.BUDGET_PLAN -> nav.navigate(Routes.BUDGET_PLAN)
                                com.leftovers.app.util.HelpGuide.Place.SUBSCRIPTIONS -> nav.navigate(Routes.subscriptions())
                                com.leftovers.app.util.HelpGuide.Place.GOALS -> nav.navigate(Routes.GOALS)
                                com.leftovers.app.util.HelpGuide.Place.DEBTS -> nav.navigate(Routes.DEBTS)
                                com.leftovers.app.util.HelpGuide.Place.CATEGORIES -> nav.navigate(Routes.CATEGORIES)
                                com.leftovers.app.util.HelpGuide.Place.SETTINGS -> back()
                                com.leftovers.app.util.HelpGuide.Place.DELETED -> nav.navigate(Routes.DELETED)
                                com.leftovers.app.util.HelpGuide.Place.ASSISTANT -> nav.navigate(Routes.assistant())
                                com.leftovers.app.util.HelpGuide.Place.NOTICES -> nav.navigate(Routes.NOTICES)
                                com.leftovers.app.util.HelpGuide.Place.SHOPPING -> nav.navigate(Routes.SHOPPING)
                            }
                        }
                    }
                    screen(Routes.CATEGORIES) { CategoriesScreen(onBack = back) }
                }

                AnimatedVisibility(
                    visible = currentRoute in Routes.tabs,
                    enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { it * 2 } + fadeIn(),
                    exit = slideOutVertically(tween(220)) { it * 2 } + fadeOut(tween(160)),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                        // Once a few entries are in, Home points out that + can be held, once (#98).
                        val container = (appContext as com.leftovers.app.LeftoversApp).container
                        val entryCount by remember { container.repository.allTransactions.map { it.size } }.collectAsStateWithLifecycle(0)
                        val holdTip = currentRoute == Routes.HOME &&
                            appSettings?.let { com.leftovers.app.data.Tips.showHoldAdd(it.tipsSeen, entryCount) } == true
                        FloatingDock(
                            backdrop = if (liquid) backdrop else null,
                            current = currentRoute,
                            onTab = { nav.switchTab(it) },
                            onAdd = { nav.navigate(Routes.add()) },
                            onAddAs = { nav.navigate(it) },
                            holdTip = holdTip,
                            onHoldTipSeen = { appScope.launch { container.settings.tipSeen(com.leftovers.app.data.Tips.HOLD_ADD) } },
                        )
                    }
                }

                // Sits just above the tab bar, or at the bottom on screens without one.
                val undoLift by animateDpAsState((if (onTab) 92.dp else 16.dp) + undo.lift, label = "undoLift")
                var lastUndo by remember { mutableStateOf<UndoRequest?>(null) }
                undo.current?.let { lastUndo = it }
                AnimatedVisibility(
                    visible = undo.current != null,
                    enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(),
                    exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(160)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = undoLift),
                ) {
                    lastUndo?.let { request ->
                        UndoBar(request, onUndo = { Haptics.tick(view); undo.undo(request) }, onDismiss = { undo.dismiss(request) })
                    }
                }

                AnimatedVisibility(
                    visible = toast != null,
                    enter = slideInVertically(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) { -it * 2 } + fadeIn(),
                    exit = slideOutVertically(tween(260)) { -it * 2 } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 8.dp),
                ) {
                    Toast(toast.orEmpty())
                }

                var lastBanner by remember { mutableStateOf<com.leftovers.app.util.UpdateCheck.Release?>(null) }
                updateBanner?.let { lastBanner = it }
                AnimatedVisibility(
                    visible = updateBanner != null && currentRoute != Routes.NOTICES,
                    // Drops in from the top edge and settles, a little slower than a toast: it's news, not a reply.
                    enter = slideInVertically(spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow)) { -it * 2 } + fadeIn(tween(240)),
                    exit = slideOutVertically(tween(240)) { -it * 2 } + fadeOut(tween(180)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 8.dp, start = 16.dp, end = 16.dp),
                ) {
                    lastBanner?.let { release ->
                        UpdateBanner(release) {
                            updateBanner = null
                            nav.navigate(Routes.NOTICES) { launchSingleTop = true }
                        }
                    }
                }

                // Money owed sent from a friend's Leftovers, from the link the app was opened with.
                sharedOwed?.let { com.leftovers.app.ui.screens.SharedOwedSheet(it, onDismiss = onSharedHandled) }
                sharedEntries?.let { com.leftovers.app.ui.screens.SharedEntriesSheet(it, onDismiss = onSharedEntriesHandled) }
                // A message shared in: the add screen opens with it read, for a look before adding.
                LaunchedEffect(sharedText) {
                    sharedText?.let { text ->
                        nav.navigate(Routes.add(text = text))
                        onSharedTextHandled()
                    }
                }

                // A new user's first visit to a page: what it is, what it can do and how, said once.
                pageIntro?.let { shown ->
                    fun seen() {
                        pageIntro = null
                        appScope.launch { (appContext as com.leftovers.app.LeftoversApp).container.settings.introSeen(shown.key) }
                    }
                    com.leftovers.app.ui.screens.PageIntroSheet(
                        shown,
                        onDone = ::seen,
                        onMore = { seen(); nav.navigate(Routes.help(shown.key)) },
                        onAsk = { seen(); nav.navigate(Routes.assistant("How do I use the ${shown.title} page?")) },
                    )
                }

                // Pop-up cards, above the tab bar and everything else.
                popups.Content()
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) {
    // A tab opened on top of other screens (Help's Open puts Activity over Settings and Help): those are a detour,
    // left behind when moving to a tab, not kept. Kept, they were what came back on going to Home, so Home showed
    // Activity again and couldn't be reached.
    val detour = currentBackStack.value.any { e -> e.destination.route.let { it != null && it !in Routes.tabs && it != graph.route } }
    if (detour) {
        // Start again from Home alone. Popping only back to Home could stop at a second Home further up, leaving the
        // screens under it (Settings, Help) for back to return to.
        navigate(Routes.HOME) { popUpTo(graph.id) { inclusive = true } }
        if (route != Routes.HOME) navigate(route) { launchSingleTop = true }
        return
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Floating frosted tab bar with the add button in the middle; the active tab shows its name. */
@Composable
private fun FloatingDock(
    backdrop: LayerBackdrop?,
    current: String?,
    onTab: (String) -> Unit,
    onAdd: () -> Unit,
    onAddAs: (String) -> Unit = {},
    holdTip: Boolean = false,
    onHoldTipSeen: () -> Unit = {},
) {
    val c = LocalAppColors.current
    // On narrow phones the selected tab's name is dropped and items sit closer, so every tab fits.
    val compact = LocalConfiguration.current.screenWidthDp < 400
    Row(
        Modifier
            .navigationBarsPadding()
            .padding(bottom = 14.dp)
            .then(
                if (backdrop != null) {
                    // Liquid glass: what's behind bends at the bar's rounded edges, a little colour splits at the
                    // rim, and a bright edge catches the light.
                    Modifier.drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            vibrancy()
                            blur(6.dp.toPx())
                            lens(18.dp.toPx(), 36.dp.toPx(), chromaticAberration = true)
                        },
                        onDrawSurface = { drawRect(if (c.isDark) Color(0xFF0E0E13).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.32f)) },
                    )
                } else {
                    Modifier
                        .clip(CircleShape)
                        // Light mode: a lighter tint than the headers, so the bar is glass like the cards, not milky white.
                        .frosted(if (c.isDark) c else c.copy(barTint = Color.White.copy(alpha = 0.18f)))
                        // A soft top-lit sheen, so the bar reads as glass in both themes.
                        .background(Brush.verticalGradient(listOf(c.glassStrong, c.glass.copy(alpha = c.glass.alpha * 0.4f))))
                        .border(1.dp, glassBorder(c), CircleShape)
                },
            )
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        tabs.take(2).forEach { DockItem(it, current == it.route, compact) { onTab(it.route) } }
        // Tapped, it adds; held, the ways to add fan out above it to glide onto (#98).
        AddButton(
            onAdd = onAdd,
            choices = listOf(
                AddChoice(Lucide.Mic, stringResource(R.string.add_choice_speak)) { onAddAs(Routes.add(speak = true)) },
                AddChoice(Lucide.Camera, stringResource(R.string.add_choice_photo)) { onAddAs(Routes.add(photo = true)) },
                AddChoice(Lucide.ArrowDownLeft, stringResource(R.string.add_choice_income)) { onAddAs(Routes.add(income = true)) },
                AddChoice(Lucide.ArrowRightLeft, stringResource(R.string.add_choice_transfer)) { onAddAs(Routes.add(transfer = 0)) },
            ),
            modifier = Modifier.padding(horizontal = if (compact) 4.dp else 6.dp),
            tip = holdTip,
            onTipSeen = onHoldTipSeen,
        )
        tabs.drop(2).forEach { DockItem(it, current == it.route, compact) { onTab(it.route) } }
    }
}

@Composable
private fun DockItem(tab: Tab, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    val label = stringResource(tab.labelRes)
    val c = LocalAppColors.current
    val bg by animateColorAsState(if (selected) (if (c.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)) else Color.Transparent, label = "dockBg")
    val tint by animateColorAsState(if (selected) c.textPrimary else c.textTertiary, label = "dockTint")
    Row(
        Modifier
            .height(54.dp)
            .pressable(onClick, pressedScale = 0.92f)
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = if (compact) 13.dp else 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(tab.icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        AnimatedVisibility(
            visible = selected && !compact,
            // The name fades out before the pill narrows and in once it has widened, so it's never seen cut off.
            enter = expandHorizontally(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(160, delayMillis = 110)),
            exit = shrinkHorizontally(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) + fadeOut(tween(70)),
        ) {
            Row {
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = c.textPrimary, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** "Leftovers 1.12 is out": a glass pill with a download arrow that gently bobs, tapped to open Updates. */
@Composable
private fun UpdateBanner(release: com.leftovers.app.util.UpdateCheck.Release, onOpen: () -> Unit) {
    val c = LocalAppColors.current
    val bob by androidx.compose.animation.core.rememberInfiniteTransition(label = "bob").animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "bobY",
    )
    Glass(shape = CircleShape, strong = true, modifier = Modifier.clip(CircleShape).frosted().pressable(onOpen, pressedScale = 0.96f)) {
        Row(Modifier.padding(start = 8.dp, end = 18.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                Icon(Lucide.Download, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(18.dp).offset(y = (bob * 2.5f).dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    if (release.version.startsWith("Dev")) stringResource(R.string.update_banner_dev) else stringResource(R.string.update_banner_release, release.version),
                    style = MaterialTheme.typography.labelLarge, color = c.textPrimary, maxLines = 1,
                )
                Text(stringResource(R.string.update_banner_subtitle), style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Toast(text: String) {
    val c = LocalAppColors.current
    // Clip before blurring so the frost follows the pill shape instead of filling a rectangle.
    Glass(shape = CircleShape, strong = true, modifier = Modifier.clip(CircleShape).frosted()) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.CircleCheck, contentDescription = null, tint = c.positive, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = c.textPrimary, maxLines = 1)
        }
    }
}
