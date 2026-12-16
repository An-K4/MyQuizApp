package android.kma.myquizzapp.core.common.repository

import android.kma.myquizzapp.core.common.error.AppError
import android.kma.myquizzapp.core.common.model.CreateGameSessionParams
import android.kma.myquizzapp.core.common.model.CreateGameSessionResult
import android.kma.myquizzapp.core.common.model.GameHistoryItem
import android.kma.myquizzapp.core.common.model.GameHistoryRole
import android.kma.myquizzapp.core.common.model.GameHistorySummary
import android.kma.myquizzapp.core.common.model.GameModeDescriptor
import android.kma.myquizzapp.core.common.model.GameResults
import android.kma.myquizzapp.core.common.model.GameReview
import android.kma.myquizzapp.core.common.model.GuestSessionRotation
import android.kma.myquizzapp.core.common.model.JoinRoomResult
import android.kma.myquizzapp.core.common.model.RoomLookup
import android.kma.myquizzapp.core.common.result.Result

/** Shared REST contract dùng bởi room setup, lobby và lịch sử trận. */
interface GameSessionRepository {
    suspend fun getGameModes(): Result<List<GameModeDescriptor>>
    suspend fun createGameSession(params: CreateGameSessionParams): Result<CreateGameSessionResult>
    suspend fun getHostToken(gameId: Long): Result<String>

    /**
     * Tra thông tin phòng theo mã (`GET /games/{code}`) — endpoint PUBLIC.
     */
    suspend fun lookupRoom(sessionCode: String): Result<RoomLookup>

    /**
     * Vào phòng (`POST /games/{code}/join`, optionalAuth) và lấy socket token (cùng guestToken cho khách).
     *
     * @param playerName chỉ truyền cho GUEST. Người đã đăng nhập phải truyền null.
     * @param guestId tùy chọn (backend tự sinh UUID mới nếu bỏ trống). Không gửi lại UUID cũ khi thiếu `guestToken`.
     * @param guestToken token phiên khách đã lưu trên thiết bị (gửi qua header `x-guest-token`).
     */
    suspend fun joinRoom(
        sessionCode: String,
        playerName: String? = null,
        guestId: String? = null,
        guestToken: String? = null
    ): Result<JoinRoomResult>

    /** Lịch sử đấu trên server; `guestToken` gửi qua header `x-guest-token` khi không có phiên đăng nhập. */
    suspend fun getGameHistory(
        role: GameHistoryRole,
        cursor: String? = null,
        limit: Int = 20,
        guestToken: String? = null,
        includeTotal: Boolean = false
    ): Result<List<GameHistoryItem>>

    /** Tổng quan một trận cũ; `guestToken` gửi qua header `x-guest-token` khi không có phiên đăng nhập. */
    suspend fun getGameHistorySummary(
        gameId: Long,
        guestToken: String? = null
    ): Result<GameHistorySummary>

    /** Answer sheet lịch sử của chính viewer, không phụ thuộc socket token. */
    suspend fun getGameHistoryAnswers(gameId: Long, guestToken: String? = null): Result<GameReview>

    /** Xoay vòng token phiên khách (`POST /v1/games/guest-session/rotate`). */
    suspend fun rotateGuestSession(guestToken: String): Result<GuestSessionRotation> =
        Result.Error(AppError.Unknown(UnsupportedOperationException("rotateGuestSession not implemented")))

    /** Thu hồi token phiên khách (`POST /v1/games/guest-session/revoke`). */
    suspend fun revokeGuestSession(guestToken: String): Result<Boolean> =
        Result.Error(AppError.Unknown(UnsupportedOperationException("revokeGuestSession not implemented")))

    /** Kết quả công khai dùng để khôi phục màn tổng kết sau khi process bị hủy. */
    suspend fun getGameResults(gameId: Long): Result<GameResults>

    /** Bảng xem lại của chính Player; token chỉ truyền bằng header, không nằm trong URL. */
    suspend fun getGameReview(gameId: Long, socketToken: String): Result<GameReview>
}
