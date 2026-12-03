package android.kma.myquizzapp.navigation

import android.kma.myquizzapp.feature.home.presentation.HomeScreen
import android.kma.myquizzapp.feature.home.presentation.discover.DiscoverScreen
import android.kma.myquizzapp.feature.home.presentation.search.SearchScreen
import android.kma.myquizzapp.feature.leaderboard.presentation.historydetail.GameHistoryDetailScreen
import android.kma.myquizzapp.feature.lobby.presentation.joinroom.JoinRoomCard
import android.kma.myquizzapp.presentation.activity.ActivityScreen
import android.kma.myquizzapp.presentation.profile.AccountSecurityScreen
import android.kma.myquizzapp.presentation.profile.ProfileScreen
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute

/**
 * Main application navigation graph.
 * Contains public routes for both account and guest; only Library is gated before navigation.
 *
 * @param onCurrentUserChanged gọi khi phiên đăng nhập vừa đổi (hiện tại: đăng xuất)
 *   để bottom nav nạp lại avatar. Bottom bar sống NGOÀI NavHost nên không tự biết
 *   những thay đổi xảy ra bên trong graph.
 */
fun NavGraphBuilder.mainGraph(
    navController: NavHostController,
    onCurrentUserChanged: () -> Unit,
    sessionRecovery: StateFlow<SessionRecoveryState>,
    onRetrySession: () -> Unit,
    pendingJoinCode: () -> String? = { null },
    onPendingJoinCodeConsumed: () -> Unit = {},
    onDeepLinkJoinSettled: () -> Unit = {}
) {
    // ----- PUBLIC ROUTES (accessible to everyone) -----
    composable<Route.Home> { entry ->
        // Trang chủ là màn còn sống sau khi lobby bị pop, nên từ N19.6 nó nhận và
        // hiển thị lý do bị buộc rời phòng (xem KEY_LOBBY_EXIT_MESSAGE ở
        // GameNavGraph) — trước đây việc này do màn Join đảm nhiệm.
        val exitMessage by entry.savedStateHandle
            .getStateFlow<String?>(KEY_LOBBY_EXIT_MESSAGE, null)
            .collectAsState()

        HomeScreen(
            onNavigateToSearch = { navController.navigate(Route.Search) },
            onNavigateToAuth = {
                navController.navigate(Route.AuthGraph) {
                    popUpTo<Route.MainGraph> { inclusive = false }
                }
            },
            onNavigateToQuizDetail = { quizId ->
                navController.navigate(Route.QuizDetail(quizId))
            },
            onNavigateToDiscover = { sectionKey, sectionType, title, topic ->
                navController.navigate(Route.Discover(sectionKey, sectionType, title, topic))
            },
            noticeMessage = exitMessage,
            onNoticeShown = {
                entry.savedStateHandle[KEY_LOBBY_EXIT_MESSAGE] = null
            },
            // Ô nhập mã phòng — trước N19.6 là cả một màn riêng (Route.JoinRoom).
            // Tầng navigation nối thế của feature:lobby vào Home để hai feature
            // không phải biết nhau.
            roomCodeCard = {
                JoinRoomCard(
                    onNavigateToPlayerLobby = { gameId, playerId, socketToken ->
                        navController.navigate(
                            Route.PlayerLobby(gameId, playerId, socketToken)
                        )
                    },
                    onNavigateToGuestNickname = { sessionCode ->
                        navController.navigate(Route.GuestNickname(sessionCode))
                    },
                    onNavigateToLogin = {
                        navController.navigate(Route.AuthGraph) {
                            popUpTo<Route.MainGraph> { inclusive = false }
                        }
                    },
                    pendingJoinCode = pendingJoinCode(),
                    onPendingJoinCodeConsumed = onPendingJoinCodeConsumed,
                    onDeepLinkJoinSettled = onDeepLinkJoinSettled
                )
            }
            // Avatar ở top bar đã bỏ — lối vào Hồ sơ giờ là tab cuối bottom nav,
            // nơi chính avatar đó được dùng làm icon.
        )
    }

    composable<Route.Search> {
        SearchScreen(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToQuizDetail = { quizId ->
                navController.navigate(Route.QuizDetail(quizId))
            }
        )
    }

    composable<Route.Discover> { entry ->
        val route = entry.toRoute<Route.Discover>()
        DiscoverScreen(
            sectionType = route.sectionType,
            title = route.title,
            topic = route.topic,
            onNavigateBack = { navController.popBackStack() },
            onNavigateToQuizDetail = { quizId ->
                navController.navigate(Route.QuizDetail(quizId))
            }
        )
    }

    // ----- TOP-LEVEL ACCOUNT/GUEST ROUTES -----
    composable<Route.Activity> {
        val recovery by sessionRecovery.collectAsStateWithLifecycle()
        // N38: user có Đã chơi/Đã tổ chức; guest xem Đã chơi bằng UUID thiết bị.
        ActivityScreen(
            recoveryState = recovery,
            onRetrySession = onRetrySession,
            onOpenHistory = { sessionId ->
                navController.navigate(Route.GameHistoryDetail(sessionId))
            }
        )
    }

    composable<Route.GameHistoryDetail> {
        GameHistoryDetailScreen(onBack = { navController.popBackStack() })
    }

    composable<Route.AccountSecurity> {
        AccountSecurityScreen(
            onBack = { navController.popBackStack() },
            onSessionEnded = { message ->
                navController.resetMainGraphAfterSessionEnd(message)
            }
        )
    }

    composable<Route.Profile> {
        val recovery by sessionRecovery.collectAsStateWithLifecycle()
        // Tab Hồ sơ — từ N19.5 chỉ còn thông tin người dùng + Đăng xuất; lối vào
        // "Quiz của tôi" đã thành tab Thư viện. Là tab nên không có nút back.
        // Đăng xuất xong quay về tab Trang chủ (trước đây popBackStack sẽ thoát app).
        ProfileScreen(
            recoveryState = recovery,
            onRetrySession = onRetrySession,
            onOpenSecurity = { navController.navigate(Route.AccountSecurity) },
            // Khách vẫn vào được tab này — không gác bằng hộp thoại, vì một tab của
            // bottom nav bị chặn ngay khi bấm thì không còn là tab nữa. Màn tự hiện
            // empty state có nút đăng nhập (N19.6).
            onNavigateToAuth = {
                navController.navigate(Route.AuthGraph) {
                    popUpTo<Route.MainGraph> { inclusive = false }
                }
            },
            onLoggedOut = {
                // Local credentials were cleared; server revocation is best-effort.
                onCurrentUserChanged()
                navController.resetMainGraphAfterSessionEnd("Đã đăng xuất trên thiết bị")
            }
        )
    }
}
