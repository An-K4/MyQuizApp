package android.kma.myquizzapp.navigation

import android.kma.myquizzapp.core.common.model.isConfirmedGuest
import android.kma.myquizzapp.core.ui.components.AuthRequiredDialog
import android.kma.myquizzapp.presentation.splash.SplashScreen
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppNavGraph(
    navController: NavHostController = rememberNavController(),
    initialDeepLink: AppDeepLink? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    // Bottom nav: chỉ hiện khi đang đứng ở 1 trong 4 tab cấp cao nhất (N19.6 bỏ
    // tab "Tham gia" — xem [TopLevelTab])
    // (xem TopLevelTab). Màn con (Search, QuizDetail, editor) và toàn bộ màn game
    // đều tự động ẩn bar, nên không cần logic ẩn/hiện riêng ở từng graph.
    val currentDestination = navController.currentBackStackEntryAsState().value?.destination
    val selectedTab = TopLevelTab.entries.firstOrNull { tab ->
        currentDestination?.hasRoute(tab.route::class) == true
    }
    val socketScreenOwnsConnectionUi = currentDestination?.let { destination ->
        destination.hasRoute(Route.HostLobby::class) ||
                destination.hasRoute(Route.PlayerLobby::class) ||
                destination.hasRoute(Route.HostGame::class) ||
                destination.hasRoute(Route.GamePlay::class)
    } == true

    // Avatar cho tab "Hồ sơ". ViewModel scope theo Activity (xem CurrentUserViewModel)
    // vì bottom bar nằm ngoài NavHost, không thuộc back stack entry nào.
    val currentUserViewModel: CurrentUserViewModel = hiltViewModel()
    val avatarUrl by currentUserViewModel.avatarUrl.collectAsStateWithLifecycle()
    val networkStatusViewModel: NetworkStatusViewModel = hiltViewModel()
    val isOnline by networkStatusViewModel.isOnline.collectAsStateWithLifecycle()

    // ===== CHỐT GÁC ĐĂNG NHẬP (N19.6) =====
    // Lời nhắn đang hiện; null = không có hộp thoại nào.
    var authPromptMessage by remember { mutableStateOf<String?>(null) }
    var pendingJoinCode by remember { mutableStateOf<String?>(null) }
    var isJoiningFromDeepLink by remember { mutableStateOf(false) }

    LaunchedEffect(currentDestination) {
        if (currentDestination != null &&
            !currentDestination.hasRoute(Route.Splash::class) &&
            !currentDestination.hasRoute(Route.Home::class)
        ) {
            isJoiningFromDeepLink = false
        }
    }

    val navigateToAuth = {
        navController.navigate(Route.AuthGraph) {
            popUpTo<Route.MainGraph> { inclusive = false }
        }
    }

    // Chỉ chặn khi ĐÃ BIẾT CHẮC là khách.
    //
    // RẤT quan trọng là KHÔNG chặn ở trạng thái "chưa xác định": trong mấy trăm
    // ms đầu sau khi mở app, `GET /users/me` chưa trả về — nếu coi đó là khách
    // thì chính người đã đăng nhập sẽ bị hỏi đăng nhập lại. Cho đi qua khi chưa
    // biết là lựa chọn có tính toán: backend vẫn là chốt chặn thật (401), UI chỉ
    // làm việc giải thích sớm cho người dùng.
    val requireAuth: (String, () -> Unit) -> Unit = { message, action ->
        // Đọc trực tiếp StateFlow thay vì snapshot Compose đã capture. Sau logout,
        // onSignedOut() đổi state đồng bộ nhưng Compose có thể chưa kịp recompose;
        // snapshot cũ sẽ cho lọt vào Thư viện đúng một lần.
        if (currentUserViewModel.session.value.isConfirmedGuest) {
            authPromptMessage = message
        } else {
            action()
        }
    }

    // Wait until NavHost has settled past Splash so SplashScreen.onNavigateToHome()
    // cannot pop the deep-link destination off the back stack.
    val isOnSplash = currentDestination?.hasRoute(Route.Splash::class) == true
    val readyForDeepLink = isReadyToConsumeDeepLink(
        hasPendingDeepLink = initialDeepLink != null,
        hasCurrentDestination = currentDestination != null,
        isOnSplash = isOnSplash
    )
    // Handle validated App Link navigation once per incoming intent.
    LaunchedEffect(initialDeepLink, readyForDeepLink) {
        if (!readyForDeepLink) return@LaunchedEffect
        val deepLink = initialDeepLink ?: return@LaunchedEffect
        // Never hijack or kick a player out of an active live match/lobby via deep link.
        if (socketScreenOwnsConnectionUi && deepLink !is AppDeepLink.ResetPassword) {
            onDeepLinkConsumed()
            return@LaunchedEffect
        }
        when (deepLink) {
            is AppDeepLink.ResetPassword -> {
                navController.navigate(Route.ResetPassword(token = deepLink.token))
            }

            is AppDeepLink.JoinRoom -> {
                isJoiningFromDeepLink = true
                pendingJoinCode = deepLink.code
                if (currentDestination?.hasRoute(Route.Home::class) != true) {
                    navController.navigate(Route.MainGraph) {
                        popUpTo<Route.Splash> { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }

            is AppDeepLink.QuizDetail -> {
                navController.navigate(Route.QuizDetail(deepLink.quizId))
            }

            is AppDeepLink.QuizPreview -> {
                navController.navigate(Route.QuizPreview(deepLink.quizId))
            }

            is AppDeepLink.Discover -> {
                navController.navigate(Route.Discover(topic = deepLink.topic))
            }

            is AppDeepLink.GameHistoryDetail -> {
                navController.navigate(Route.GameHistoryDetail(deepLink.sessionId))
            }

            AppDeepLink.Library -> {
                requireAuth("Đăng nhập để xem và quản lý thư viện quiz của bạn.") {
                    navController.navigateToTab(Route.MyQuizzes)
                }
            }
        }
        onDeepLinkConsumed()
    }

    // Nạp lần đầu, và nạp lại mỗi khi vừa RỜI luồng auth (đăng nhập/đăng ký xong).
    // Key theo inAuthGraph nên effect chỉ chạy ở đúng lằn ranh auth, KHÔNG chạy
    // theo mỗi lần đổi tab — /users/me không có cache nên mỗi lần gọi là 1 request.
    val inAuthGraph = currentDestination?.hierarchy?.any {
        it.hasRoute(Route.AuthGraph::class)
    } == true
    LaunchedEffect(inAuthGraph) {
        if (!inAuthGraph) currentUserViewModel.refresh()
    }

    // App quay lại foreground: user có thể đã đổi avatar ở web trong lúc đó.
    // Lời gọi trùng lúc khởi động được refresh() tự bỏ qua.
    // Không gọi khi đang ở AuthGraph để tránh đụng epoch khi picker bên ngoài (Google Sign-In) đóng lại.
    val currentInAuthGraph by rememberUpdatedState(inAuthGraph)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (shouldRefreshSessionOnResume(inAuthGraph = currentInAuthGraph)) {
            currentUserViewModel.refresh()
        }
    }

    Scaffold(
        // Inset hệ thống để từng màn con tự xử lý (chúng đều có Scaffold riêng);
        // Scaffold ngoài chỉ chừa chỗ cho banner mạng và bottom bar.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (!isOnline && !socketScreenOwnsConnectionUi) OfflineBanner()
        },
        bottomBar = {
            if (selectedTab != null) {
                MainBottomBar(
                    selected = selectedTab.route,
                    onSelect = { route ->
                        // Thư viện là danh sách quiz của chính user nên gác ngay tại
                        // thanh nav, không để vào rồi mới ăn 401 và nhận một màn lỗi
                        // không giải thích được gì.
                        if (route == Route.MyQuizzes) {
                            requireAuth("Đăng nhập để xem và quản lý thư viện quiz của bạn.") {
                                navController.navigateToTab(route)
                            }
                        } else {
                            navController.navigateToTab(route)
                        }
                    },
                    avatarUrl = avatarUrl
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Route.Splash,
            modifier = Modifier
                .padding(innerPadding)
                // NavigationBar đã gồm inset navigation bar của hệ thống; consume để
                // màn con không cộng dồn lần hai. Khi ẩn bar thì innerPadding = 0 nên
                // các màn con (game, editor) vẫn tự áp inset y như trước N19.5.
                .consumeWindowInsets(innerPadding)
        ) {
            // ===== SPLASH SCREEN =====
            composable<Route.Splash> {
                SplashScreen(
                    onNavigateToHome = {
                        navController.navigate(Route.MainGraph) {
                            popUpTo<Route.Splash> { inclusive = true }
                        }
                    },
                )
            }

            // ===== AUTH GRAPH =====
            authGraph(navController)

            // ===== MAIN GRAPH (Unified - Guest + Authenticated) =====
            navigation<Route.MainGraph>(startDestination = Route.Home) {
                mainGraph(
                    navController,
                    onCurrentUserChanged = currentUserViewModel::refresh,
                    sessionRecovery = currentUserViewModel.sessionRecovery,
                    onRetrySession = currentUserViewModel::retrySession,
                    pendingJoinCode = { pendingJoinCode },
                    onPendingJoinCodeConsumed = { pendingJoinCode = null },
                    onDeepLinkJoinSettled = { isJoiningFromDeepLink = false }
                )
                quizManageGraph(navController, requireAuth = requireAuth)
                quizPreviewGraph(navController)
                gameGraph(navController)
            }
        }
    }

    // Hộp thoại nằm ngoài NavHost, cùng cấp với bottom bar: chốt gác chặn TRƯỚC
    // khi điều hướng, nên lúc hộp thoại hiện người dùng vẫn đang đứng ở màn cũ
    // và bỏ qua là ở lại đó — không có màn trụi nào phía sau cần dọn.
    authPromptMessage?.let { message ->
        AuthRequiredDialog(
            message = message,
            onDismiss = { authPromptMessage = null },
            onSignIn = {
                authPromptMessage = null
                navigateToAuth()
            },
        )
    }
    if (isJoiningFromDeepLink || (initialDeepLink is AppDeepLink.JoinRoom && !socketScreenOwnsConnectionUi)) {
        DeepLinkJoinLoadingOverlay()
    }
}

@Composable
private fun DeepLinkJoinLoadingOverlay() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Đang vào phòng...",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
private fun OfflineBanner() {
    Surface(color = MaterialTheme.colorScheme.errorContainer) {
        Text(
            text = "Không có kết nối Internet",
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

internal fun isReadyToConsumeDeepLink(
    hasPendingDeepLink: Boolean,
    hasCurrentDestination: Boolean,
    isOnSplash: Boolean
): Boolean = hasPendingDeepLink && hasCurrentDestination && !isOnSplash

internal fun shouldRefreshSessionOnResume(inAuthGraph: Boolean): Boolean = !inAuthGraph
