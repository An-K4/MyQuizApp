package android.kma.myquizzapp.core.network.api

import android.kma.myquizzapp.core.common.result.Result
import android.kma.myquizzapp.core.network.dto.CreateGameRequestDto
import android.kma.myquizzapp.core.network.dto.CreateGameResponseDto
import android.kma.myquizzapp.core.network.dto.GameHistoryResponseDto
import android.kma.myquizzapp.core.network.dto.GameHistorySummaryResponseDto
import android.kma.myquizzapp.core.network.dto.GameModesResponseDto
import android.kma.myquizzapp.core.network.dto.GameResultsResponseDto
import android.kma.myquizzapp.core.network.dto.GameReviewResponseDto
import android.kma.myquizzapp.core.network.dto.GuestSessionRevokeResponseDto
import android.kma.myquizzapp.core.network.dto.GuestSessionRotateResponseDto
import android.kma.myquizzapp.core.network.dto.HostTokenResponseDto
import android.kma.myquizzapp.core.network.dto.JoinGameRequestDto
import android.kma.myquizzapp.core.network.dto.JoinGameResponseDto
import android.kma.myquizzapp.core.network.dto.RoomLookupResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Games REST API dùng PreserveCaseRetrofit vì payload trộn snake_case và camelCase. */
interface GameApiService {
    @GET("games/game-modes")
    suspend fun getGameModes(): Result<GameModesResponseDto>

    @POST("games")
    suspend fun createGame(@Body body: CreateGameRequestDto): Result<CreateGameResponseDto>

    @POST("games/{id}/host-token")
    suspend fun getHostToken(@Path("id") gameId: Long): Result<HostTokenResponseDto>

    /**
     * Tra phòng theo mã. Endpoint PUBLIC — guest chưa đăng nhập vẫn gọi được.
     *
     * Path là `{code}` (mã 6 ký tự), KHÔNG phải id số — khác với các endpoint
     * `games/{id}/...` bên trên.
     */
    @GET("games/{code}")
    suspend fun lookupRoom(@Path("code") sessionCode: String): Result<RoomLookupResponseDto>

    /**
     * Vào phòng. optionalAuth: có cookie thì server dùng danh tính phiên đăng nhập
     * và bỏ qua body; không có cookie thì gửi `player_name` và kèm header `x-guest-token` nếu đã có phiên khách.
     * Trả về 201 kèm `socketToken` và `guestToken` (nếu là khách).
     */
    @POST("games/{code}/join")
    suspend fun joinRoom(
        @Path("code") sessionCode: String,
        @Body body: JoinGameRequestDto,
        @Header("x-guest-token") guestToken: String? = null
    ): Result<JoinGameResponseDto>

    /** Optional-auth history: client có cookie cho user, header `x-guest-token` cho guest. */
    @GET("games/history")
    suspend fun getGameHistory(
        @Query("role") role: String,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 20,
        @Query("include_total") includeTotal: Boolean = false,
        @Header("x-guest-token") guestToken: String? = null
    ): Result<GameHistoryResponseDto>

    /** Tổng quan một trận cũ; cookie user thắng header guest nếu cả hai cùng có. */
    @GET("games/{id}/summary")
    suspend fun getGameHistorySummary(
        @Path("id") gameId: Long,
        @Header("x-guest-token") guestToken: String? = null
    ): Result<GameHistorySummaryResponseDto>

    /** Answer sheet lịch sử dùng cookie/guest token thay cho socket token đã mất. */
    @GET("games/{id}/my-answers")
    suspend fun getGameHistoryAnswers(
        @Path("id") gameId: Long,
        @Header("x-guest-token") guestToken: String? = null
    ): Result<GameReviewResponseDto>

    /** Xoay vòng guest token hiện tại, trả về `{ guestToken, expiresAt }`. */
    @POST("games/guest-session/rotate")
    suspend fun rotateGuestSession(
        @Header("x-guest-token") guestToken: String
    ): Result<GuestSessionRotateResponseDto>

    /** Thu hồi guest token ngay lập tức, trả về `{ revoked: true }`. */
    @POST("games/guest-session/revoke")
    suspend fun revokeGuestSession(
        @Header("x-guest-token") guestToken: String
    ): Result<GuestSessionRevokeResponseDto>

    /** Kết quả công khai; chỉ dùng làm fallback khi payload `game:ended` không còn trong RAM. */
    @GET("games/{id}/results")
    suspend fun getGameResults(@Path("id") gameId: Long): Result<GameResultsResponseDto>

    /** Answer sheet của chính Player; backend chỉ cho đọc sau khi trận kết thúc. */
    @GET("games/{id}/review")
    suspend fun getGameReview(
        @Path("id") gameId: Long,
        @Header("x-socket-token") socketToken: String
    ): Result<GameReviewResponseDto>
}
