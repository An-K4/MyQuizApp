package android.kma.myquizzapp.core.network.repository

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
import android.kma.myquizzapp.core.common.repository.GameSessionRepository
import android.kma.myquizzapp.core.common.result.Result
import android.kma.myquizzapp.core.common.result.map
import android.kma.myquizzapp.core.network.api.GameApiService
import android.kma.myquizzapp.core.network.di.PublicGameApiService
import android.kma.myquizzapp.core.network.dto.JoinGameRequestDto
import android.kma.myquizzapp.core.network.dto.toRequestDto
import javax.inject.Inject

class GameSessionRepositoryImpl @Inject constructor(
    private val gameApi: GameApiService,
    @PublicGameApiService private val publicApi: GameApiService
) : GameSessionRepository {

    override suspend fun getGameModes(): Result<List<GameModeDescriptor>> =
        gameApi.getGameModes().map { response -> response.gameModes.map { it.toDomain() } }

    override suspend fun createGameSession(
        params: CreateGameSessionParams
    ): Result<CreateGameSessionResult> =
        gameApi.createGame(params.toRequestDto()).map { it.toDomain() }

    override suspend fun getHostToken(gameId: Long): Result<String> =
        gameApi.getHostToken(gameId).map { it.hostToken.socketToken }

    override suspend fun lookupRoom(sessionCode: String): Result<RoomLookup> =
        gameApi.lookupRoom(sessionCode.trim().uppercase()).map { it.toDomain() }

    /**
     * Người đã đăng nhập: body `{}` và không kèm header khách, server tự điền từ cookie.
     * Guest: tên + optional `x-guest-token` (khách mới có thể bỏ qua `player_guest_id` để backend tự sinh).
     */
    override suspend fun joinRoom(
        sessionCode: String,
        playerName: String?,
        guestId: String?,
        guestToken: String?
    ): Result<JoinRoomResult> =
        gameApi.joinRoom(
            sessionCode = sessionCode.trim().uppercase(),
            body = JoinGameRequestDto(
                playerName = playerName?.trim(),
                playerGuestId = guestId
            ),
            guestToken = guestToken
        ).map { it.toDomain() }

    override suspend fun getGameHistory(
        role: GameHistoryRole,
        cursor: String?,
        limit: Int,
        guestToken: String?,
        includeTotal: Boolean
    ): Result<List<GameHistoryItem>> =
        gameApi.getGameHistory(
            role = role.apiValue,
            cursor = cursor,
            limit = limit,
            includeTotal = includeTotal,
            guestToken = guestToken
        ).map { response -> response.sessions.map { it.toDomain() } }

    override suspend fun getGameHistorySummary(
        gameId: Long,
        guestToken: String?
    ): Result<GameHistorySummary> =
        gameApi.getGameHistorySummary(gameId, guestToken).map { it.summary.toDomain() }

    override suspend fun getGameHistoryAnswers(
        gameId: Long,
        guestToken: String?
    ): Result<GameReview> =
        gameApi.getGameHistoryAnswers(gameId, guestToken).map { it.review.toDomain() }

    override suspend fun rotateGuestSession(guestToken: String): Result<GuestSessionRotation> =
        gameApi.rotateGuestSession(guestToken).map { it.toDomain() }

    override suspend fun revokeGuestSession(guestToken: String): Result<Boolean> =
        gameApi.revokeGuestSession(guestToken).map { it.revoked }

    override suspend fun getGameResults(gameId: Long): Result<GameResults> =
        publicApi.getGameResults(gameId).map { it.results.toDomain() }

    override suspend fun getGameReview(gameId: Long, socketToken: String): Result<GameReview> =
        publicApi.getGameReview(gameId, socketToken).map { it.review.toDomain() }
}
