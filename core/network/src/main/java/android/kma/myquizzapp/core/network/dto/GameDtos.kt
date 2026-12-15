package android.kma.myquizzapp.core.network.dto

import android.kma.myquizzapp.core.common.model.CreateGameSessionParams
import android.kma.myquizzapp.core.common.model.CreateGameSessionResult
import android.kma.myquizzapp.core.common.model.GameConfig
import android.kma.myquizzapp.core.common.model.GameConfigConstraint
import android.kma.myquizzapp.core.common.model.GameConfigFieldSpec
import android.kma.myquizzapp.core.common.model.GameConfigKey
import android.kma.myquizzapp.core.common.model.GameConfigValue
import android.kma.myquizzapp.core.common.model.GameHistoryItem
import android.kma.myquizzapp.core.common.model.GameHistoryQuiz
import android.kma.myquizzapp.core.common.model.GameHistorySummary
import android.kma.myquizzapp.core.common.model.GameHistoryViewer
import android.kma.myquizzapp.core.common.model.GameMode
import android.kma.myquizzapp.core.common.model.GameModeDescriptor
import android.kma.myquizzapp.core.common.model.GameResults
import android.kma.myquizzapp.core.common.model.GameReview
import android.kma.myquizzapp.core.common.model.GameReviewItem
import android.kma.myquizzapp.core.common.model.GameSession
import android.kma.myquizzapp.core.common.model.GuestSessionRotation
import android.kma.myquizzapp.core.common.model.IgnoredGameConfigField
import android.kma.myquizzapp.core.common.model.IgnoredGameConfigReason
import android.kma.myquizzapp.core.common.model.JoinRoomResult
import android.kma.myquizzapp.core.common.model.JoinedPlayer
import android.kma.myquizzapp.core.common.model.Pacing
import android.kma.myquizzapp.core.common.model.PublicAnswerOption
import android.kma.myquizzapp.core.common.model.RoomLookup
import android.kma.myquizzapp.core.common.model.SessionStatus
import android.kma.myquizzapp.core.common.model.ShowLeaderboard
import android.kma.myquizzapp.core.network.socket.dto.LeaderboardRowDto
import android.kma.myquizzapp.core.network.socket.dto.LobbyPlayerDto
import android.kma.myquizzapp.core.network.socket.dto.QuestionStatDto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

@Serializable
data class GameModesResponseDto(val gameModes: List<GameModeDescriptorDto>)

@Serializable
data class GameModeDescriptorDto(
    val mode: GameMode,
    val pacing: Pacing,
    val scored: Boolean,
    val defaultConfig: GameConfig,
    val editable: Map<String, GameConfigFieldSpecDto>,
    val locked: Map<String, JsonElement>
) {
    fun toDomain(): GameModeDescriptor {
        val editableFields = editable.mapNotNull { (path, dto) ->
            val key = path.toConfigKey() ?: return@mapNotNull null
            dto.toDomain(key)?.let { key to it }
        }.toMap()
        val lockedFields = locked.mapNotNull { (path, value) ->
            val key = path.toConfigKey() ?: return@mapNotNull null
            value.toDomainValue(key)?.let { key to it }
        }.toMap()
        // Backend currently reports allowAnswerLate in both collections; locked always wins.
        return GameModeDescriptor(
            mode,
            pacing,
            scored,
            defaultConfig,
            editableFields.filterKeys { it !in lockedFields },
            lockedFields
        )
    }
}

@Serializable
data class GameConfigFieldSpecDto(
    val kind: GameConfigFieldKindDto,
    val values: List<String> = emptyList(),
    val min: Int? = null,
    val max: Int? = null,
    val nullable: Boolean = false,
    val note: String? = null,
    val default: JsonElement = JsonNull
) {
    fun toDomain(key: GameConfigKey): GameConfigFieldSpec? {
        val constraint = when (kind) {
            GameConfigFieldKindDto.BOOLEAN -> GameConfigConstraint.BooleanConstraint
            GameConfigFieldKindDto.ENUM -> GameConfigConstraint.ChoiceConstraint(values)
            GameConfigFieldKindDto.NUMBER -> GameConfigConstraint.NumberConstraint(
                min,
                max,
                nullable,
                note
            )
        }
        val defaultValue = default.toDomainValue(key) ?: return null
        return GameConfigFieldSpec(key, constraint, defaultValue)
    }
}

@Serializable
enum class GameConfigFieldKindDto {
    @SerialName("boolean")
    BOOLEAN,
    @SerialName("enum")
    ENUM,
    @SerialName("number")
    NUMBER
}

@Serializable
data class CreateGameRequestDto(
    @SerialName("quiz_id") val quizId: Long,
    @SerialName("session_name") val sessionName: String,
    val mode: GameMode,
    val config: JsonObject? = null
)

fun CreateGameSessionParams.toRequestDto(): CreateGameRequestDto {
    val config = configPatch.toWireJsonObject()
    return CreateGameRequestDto(
        quizId = quizId,
        sessionName = sessionName,
        mode = mode,
        config = config.takeIf { it.isNotEmpty() }
    )
}

@Serializable
data class CreateGameResponseDto(
    val data: CreateGameDataDto,
    val ignored: List<IgnoredGameConfigFieldDto> = emptyList()
) {
    fun toDomain() = CreateGameSessionResult(
        session = data.session.toDomain(),
        ignored = ignored.map { it.toDomain() }
    )
}

@Serializable
data class CreateGameDataDto(val session: GameSessionDto)

@Serializable
data class GameSessionDto(
    val id: Long,
    @SerialName("quiz_snapshot_id") val quizSnapshotId: Long,
    @SerialName("session_name") val sessionName: String,
    @SerialName("session_code") val sessionCode: String,
    @SerialName("session_host") val sessionHost: Long,
    @SerialName("total_players") val totalPlayers: Int,
    @SerialName("total_questions") val totalQuestions: Int,
    @SerialName("session_status") val sessionStatus: SessionStatus,
    @SerialName("game_mode") val gameMode: GameMode,
    val config: GameConfig,
    @SerialName("current_question_index") val currentQuestionIndex: Int,
    @SerialName("current_phase") val currentPhase: String,
    @SerialName("phase_ends_at") val phaseEndsAt: String? = null,
    @SerialName("quiz_id") val quizId: Long? = null
) {
    fun toDomain() = GameSession(
        id = id,
        quizSnapshotId = quizSnapshotId,
        sessionName = sessionName,
        sessionCode = sessionCode,
        sessionHost = sessionHost,
        totalPlayers = totalPlayers,
        totalQuestions = totalQuestions,
        sessionStatus = sessionStatus,
        gameMode = gameMode,
        config = config,
        currentQuestionIndex = currentQuestionIndex,
        currentPhase = currentPhase,
        phaseEndsAt = phaseEndsAt,
        quizId = quizId
    )
}

@Serializable
data class IgnoredGameConfigFieldDto(
    val path: String,
    val value: JsonElement,
    val reason: IgnoredGameConfigReasonDto
) {
    fun toDomain() = IgnoredGameConfigField(
        rawPath = path,
        reason = when (reason) {
            IgnoredGameConfigReasonDto.UNKNOWN -> IgnoredGameConfigReason.UNKNOWN
            IgnoredGameConfigReasonDto.LOCKED -> IgnoredGameConfigReason.LOCKED
            IgnoredGameConfigReasonDto.INVALID -> IgnoredGameConfigReason.INVALID
        }
    )
}

@Serializable
enum class IgnoredGameConfigReasonDto {
    @SerialName("unknown")
    UNKNOWN,
    @SerialName("locked")
    LOCKED,
    @SerialName("invalid")
    INVALID
}

@Serializable
data class HostTokenResponseDto(val hostToken: HostTokenDto)

@Serializable
data class HostTokenDto(val socketToken: String)

/**
 * Response của `GET /games/{code}`.
 *
 * ⚠ LỒNG BA CẤP `data.session.session` — KHÔNG phải `data.session` như design doc ghi.
 * Nguyên nhân nằm ở backend (game.controller.ts):
 *
 * ```ts
 * const session = await gameService.getLobby(code)  // trả { session, players, config }
 * return success(res, { session })                   // → data.session = { session, players, config }
 * ```
 *
 * Biến bị đặt tên `session` nhưng thực chất là cả cụm lobby, nên object bị bọc thêm
 * một lớp. Đây là bug backend do N19 phát hiện; client vẫn phải chạy được với server
 * đang deploy nên DTO mô tả đúng payload THẬT. Khi backend sửa thành
 * `success(res, lobby)` thì chỉ cần trỏ Retrofit sang [LobbySnapshotDto] và xóa lớp này.
 *
 * Dấu hiệu nhận biết nếu lỗi tái xuất hiện: kotlinx báo thiếu toàn bộ field của
 * GameSessionDto tại `$.data.session` NHƯNG không báo thiếu `config` — vì `config`
 * là field duy nhất tồn tại ở cả hai cấp.
 */
@Serializable
data class RoomLookupResponseDto(val session: LobbySnapshotDto) {
    fun toDomain(): RoomLookup = session.toDomain()
}

/**
 * Ảnh chụp lobby công khai: session + danh sách người chơi đang có mặt.
 *
 * `config` xuất hiện hai lần trong payload (`session.config` và một bản sao ở cấp
 * ngoài). Chỉ đọc `session.config` để không phải quyết định bên nào thắng — hai bản
 * này luôn là cùng một object ở backend (`getLobby` trả `config: session.config`).
 *
 * `players` khi đọc từ Postgres là bản Pick (id, player_name, player_score, status),
 * còn khi Redis còn nóng là full row. LobbyPlayerDto đã có default cho mọi field
 * ngoài `id`/`player_name` nên cả hai dạng đều parse được — dùng lại đúng DTO của
 * socket `lobby:updated` để lobby REST và lobby socket không lệch schema.
 */
/**
 * Public session projection returned by `GET /games/{code}` (`publicSession` in backend).
 * Unlike [GameSessionDto] used by `POST /games`, public lookup omits `quiz_snapshot_id` (BUG-ANDROID-01).
 */
@Serializable
data class PublicGameSessionDto(
    val id: Long,
    @SerialName("quiz_snapshot_id") val quizSnapshotId: Long? = null,
    @SerialName("session_name") val sessionName: String,
    @SerialName("session_code") val sessionCode: String,
    @SerialName("session_host") val sessionHost: Long? = null,
    @SerialName("total_players") val totalPlayers: Int = 0,
    @SerialName("total_questions") val totalQuestions: Int,
    @SerialName("session_status") val sessionStatus: SessionStatus,
    @SerialName("game_mode") val gameMode: GameMode,
    val config: GameConfig,
    @SerialName("current_question_index") val currentQuestionIndex: Int = -1,
    @SerialName("current_phase") val currentPhase: String = "lobby",
    @SerialName("phase_ends_at") val phaseEndsAt: String? = null,
    @SerialName("quiz_id") val quizId: Long? = null
)

@Serializable
data class LobbySnapshotDto(
    val session: PublicGameSessionDto,
    val players: List<LobbyPlayerDto> = emptyList()
) {
    fun toDomain(): RoomLookup = with(session) {
        RoomLookup(
            gameId = id,
            sessionCode = sessionCode,
            sessionName = sessionName,
            mode = gameMode,
            status = sessionStatus,
            allowGuests = config.lobby.allowGuests,
            allowLateJoin = config.lobby.allowLateJoin,
            maxPlayers = config.lobby.maxPlayers,
            // `players` là nguồn tươi nhất (cache/DB tại thời điểm gọi), trong khi
            // `total_players` trên row chỉ được cập nhật khi ván kết thúc → nếu tin
            // vào nó thì kiểm tra "phòng đã đầy" sẽ luôn sai.
            totalPlayers = players.size,
            questionCount = totalQuestions,
            lives = config.flow.lives
        )
    }
}

/**
 * Body của `POST /games/{code}/join`.
 *
 * Cả hai field đều nullable và Json dùng `explicitNulls = false`, nên người đã
 * đăng nhập gửi `JoinGameRequestDto()` sẽ thành body rỗng `{}` — đúng thiết
 * kế backend (controller tự dựng payload từ `req.user`, bỏ qua body).
 *
 * Tên field snake_case phải khai báo tường minh vì Retrofit/Json của games API
 * dùng @PreserveCase (không có namingStrategy) — bẫy đã gặp ở N15/N16.
 */
@Serializable
data class JoinGameRequestDto(
    @SerialName("player_name") val playerName: String? = null,
    @SerialName("player_guest_id") val playerGuestId: String? = null
)

/**
 * Response của join (HTTP 201).
 *
 * `socketToken` và `guestToken` nằm PHẲNG ngay trong `data`, không lồng như `hostToken.socketToken`.
 */
@Serializable
data class JoinGameResponseDto(
    val player: JoinedPlayerDto,
    val socketToken: String,
    val guestToken: String? = null
) {
    fun toDomain() = JoinRoomResult(
        player = player.toDomain(),
        socketToken = socketToken,
        guestToken = guestToken
    )
}

@Serializable
data class JoinedPlayerDto(
    val id: Long,
    @SerialName("player_name") val playerName: String,
    @SerialName("player_avatar") val playerAvatar: String? = null,
    val lives: Int? = null,
    @SerialName("player_guest_id") val playerGuestId: String? = null
) {
    fun toDomain() = JoinedPlayer(
        id = id,
        playerName = playerName,
        playerAvatar = playerAvatar,
        lives = lives,
        playerGuestId = playerGuestId
    )
}

@Serializable
data class GuestSessionRotateResponseDto(
    val guestToken: String,
    val expiresAt: String
) {
    fun toDomain() = GuestSessionRotation(guestToken = guestToken, expiresAt = expiresAt)
}

@Serializable
data class GuestSessionRevokeResponseDto(
    val revoked: Boolean
)

@Serializable
data class GameResultsResponseDto(val results: GameResultsDto)

@Serializable
data class GameResultsDto(
    val session: GameResultsSessionDto,
    val leaderboard: List<LeaderboardRowDto> = emptyList(),
    val perQuestion: List<QuestionStatDto> = emptyList()
) {
    fun toDomain() = GameResults(
        mode = session.gameMode,
        sessionStatus = session.sessionStatus,
        showLeaderboard = session.config.flow.showLeaderboard,
        reviewEnabled = session.config.flow.reviewMode,
        leaderboard = leaderboard.map { it.toDomain() },
        perQuestion = perQuestion.map { it.toDomain() }
    )
}

@Serializable
data class GameResultsSessionDto(
    @SerialName("game_mode") val gameMode: GameMode? = null,
    @SerialName("session_status") val sessionStatus: SessionStatus? = null,
    val config: GameConfig = GameConfig()
)

@Serializable
data class GameReviewResponseDto(val review: GameReviewDto)

@Serializable
data class GameReviewDto(
    @SerialName("player_score") val playerScore: Int = 0,
    @SerialName("correct_answers_count") val correctAnswersCount: Int = 0,
    @SerialName("total_questions") val totalQuestions: Int = 0,
    @SerialName("answered_count") val answeredCount: Int = 0,
    val items: List<GameReviewItemDto> = emptyList(),
    val serverTime: String? = null
) {
    fun toDomain() = GameReview(
        playerScore = playerScore,
        correctAnswersCount = correctAnswersCount,
        totalQuestions = totalQuestions,
        answeredCount = answeredCount,
        items = items.map { it.toDomain() },
        serverTime = serverTime
    )
}

@Serializable
data class GameReviewItemDto(
    @SerialName("question_index") val questionIndex: Int = 0,
    @SerialName("question_id") val questionId: Long? = null,
    @SerialName("question_text") val questionText: String? = null,
    @SerialName("question_image") val questionImage: String? = null,
    @SerialName("answer_options") val answerOptions: List<JsonElement>? = null,
    val explanation: String? = null,
    val answered: Boolean = false,
    @SerialName("your_answer") val yourAnswer: JsonElement? = null,
    @SerialName("correct_answer") val correctAnswer: JsonElement? = null,
    @SerialName("is_correct") val isCorrect: Boolean = false,
    @SerialName("is_late") val isLate: Boolean = false,
    @SerialName("score_earned") val scoreEarned: Int = 0,
    @SerialName("time_taken") val timeTaken: Double? = null
) {
    fun toDomain() = GameReviewItem(
        questionIndex = questionIndex,
        questionId = questionId,
        questionText = questionText,
        questionImage = questionImage,
        answerOptions = answerOptions.orEmpty()
            .mapIndexed { index, raw -> raw.toReviewOption(index) },
        explanation = explanation,
        answered = answered,
        yourAnswers = yourAnswer.toReviewKeys(),
        correctAnswers = correctAnswer.toReviewKeys(),
        isCorrect = isCorrect,
        isLate = isLate,
        scoreEarned = scoreEarned,
        timeTakenSeconds = timeTaken
    )
}

private fun JsonElement?.toReviewKeys(): List<String> = when (this) {
    null, JsonNull -> emptyList()
    is JsonArray -> mapNotNull { element -> element.toReviewKey().takeIf { it.isNotBlank() } }
    else -> listOfNotNull(toReviewKey().takeIf { it.isNotBlank() })
}

private fun JsonElement.toReviewKey(): String =
    if (this is JsonPrimitive) content else toString()

private fun JsonElement.toReviewOption(index: Int): PublicAnswerOption {
    if (this !is JsonObject) return PublicAnswerOption(index.toString(), toReviewKey())
    val id = this["id"]?.toReviewKey()?.takeIf { it.isNotBlank() } ?: index.toString()
    val text = (this["option_text"] ?: this["text"])
        ?.let { value -> (value as? JsonPrimitive)?.content }
        ?.takeIf { it.isNotBlank() }
    return PublicAnswerOption(id = id, text = text)
}

internal fun String.toConfigKey(): GameConfigKey? = when (this) {
    "timing.perQuestionSeconds" -> GameConfigKey.PER_QUESTION_SECONDS
    "timing.autoAdvance" -> GameConfigKey.AUTO_ADVANCE
    "timing.totalMatchSeconds" -> GameConfigKey.TOTAL_MATCH_SECONDS
    "lobby.maxPlayers" -> GameConfigKey.MAX_PLAYERS
    "lobby.allowLateJoin" -> GameConfigKey.ALLOW_LATE_JOIN
    "lobby.allowGuests" -> GameConfigKey.ALLOW_GUESTS
    "flow.showCorrectAnswer" -> GameConfigKey.SHOW_CORRECT_ANSWER
    "flow.showLeaderboard" -> GameConfigKey.SHOW_LEADERBOARD
    "flow.lives" -> GameConfigKey.LIVES
    "flow.allowAnswerLate" -> GameConfigKey.ALLOW_ANSWER_LATE
    "flow.shuffleQuestions" -> GameConfigKey.SHUFFLE_QUESTIONS
    "flow.shuffleOptions" -> GameConfigKey.SHUFFLE_OPTIONS
    "flow.showHint" -> GameConfigKey.SHOW_HINT
    "flow.reviewMode" -> GameConfigKey.REVIEW_MODE
    "scoring.speedBonus" -> GameConfigKey.SPEED_BONUS
    "scoring.negativeMarking" -> GameConfigKey.NEGATIVE_MARKING
    else -> null
}

private fun GameConfigKey.toWirePath(): String = when (this) {
    GameConfigKey.PER_QUESTION_SECONDS -> "timing.perQuestionSeconds"
    GameConfigKey.AUTO_ADVANCE -> "timing.autoAdvance"
    GameConfigKey.TOTAL_MATCH_SECONDS -> "timing.totalMatchSeconds"
    GameConfigKey.MAX_PLAYERS -> "lobby.maxPlayers"
    GameConfigKey.ALLOW_LATE_JOIN -> "lobby.allowLateJoin"
    GameConfigKey.ALLOW_GUESTS -> "lobby.allowGuests"
    GameConfigKey.SHOW_CORRECT_ANSWER -> "flow.showCorrectAnswer"
    GameConfigKey.SHOW_LEADERBOARD -> "flow.showLeaderboard"
    GameConfigKey.LIVES -> "flow.lives"
    GameConfigKey.ALLOW_ANSWER_LATE -> "flow.allowAnswerLate"
    GameConfigKey.SHUFFLE_QUESTIONS -> "flow.shuffleQuestions"
    GameConfigKey.SHUFFLE_OPTIONS -> "flow.shuffleOptions"
    GameConfigKey.SHOW_HINT -> "flow.showHint"
    GameConfigKey.REVIEW_MODE -> "flow.reviewMode"
    GameConfigKey.SPEED_BONUS -> "scoring.speedBonus"
    GameConfigKey.NEGATIVE_MARKING -> "scoring.negativeMarking"
}

private fun JsonElement.toDomainValue(key: GameConfigKey): GameConfigValue? = when (key) {
    GameConfigKey.SHOW_LEADERBOARD ->
        (this as? JsonPrimitive)?.content?.let { GameConfigValue.ChoiceValue(it) }

    GameConfigKey.PER_QUESTION_SECONDS,
    GameConfigKey.TOTAL_MATCH_SECONDS,
    GameConfigKey.MAX_PLAYERS,
    GameConfigKey.LIVES -> when (this) {
        JsonNull -> GameConfigValue.NumberValue(null)
        is JsonPrimitive -> intOrNull?.let { GameConfigValue.NumberValue(it) }
        else -> null
    }

    else -> (this as? JsonPrimitive)?.booleanOrNull?.let { GameConfigValue.BooleanValue(it) }
}

/**
 * Gấp map typed thành JSON lồng theo dotted path của backend.
 *
 * `internal` (không còn `private`) vì N20 dùng lại cho `lobby:config-update` ở
 * package socket — hai đường REST và socket phải dùng CÙNG một bảng ánh xạ,
 * nếu copy sang chỗ khác thì sớm muộn lệch nhau.
 */
internal fun Map<GameConfigKey, GameConfigValue>.toWireJsonObject(): JsonObject {
    val root = linkedMapOf<String, Any>()
    forEach { (key, value) -> putDottedPath(root, key.toWirePath(), value.toJsonElement()) }
    return root.toJsonObject()
}

private fun GameConfigValue.toJsonElement(): JsonElement = when (this) {
    is GameConfigValue.BooleanValue -> JsonPrimitive(value)
    is GameConfigValue.NumberValue -> value?.let { JsonPrimitive(it) } ?: JsonNull
    is GameConfigValue.ChoiceValue -> JsonPrimitive(value)
}

private fun putDottedPath(target: MutableMap<String, Any>, path: String, value: JsonElement) {
    val keys = path.split('.')
    var cursor = target
    keys.dropLast(1).forEach { key ->
        @Suppress("UNCHECKED_CAST")
        val child = cursor.getOrPut(key) { linkedMapOf<String, Any>() } as MutableMap<String, Any>
        cursor = child
    }
    cursor[keys.last()] = value
}

private fun Map<String, Any>.toJsonObject(): JsonObject = JsonObject(
    mapValues { (_, value) ->
        when (value) {
            is JsonElement -> value
            is Map<*, *> -> {
                @Suppress("UNCHECKED_CAST")
                (value as Map<String, Any>).toJsonObject()
            }

            else -> error("Unsupported game config value: $value")
        }
    }
)

@Serializable
data class GameHistorySummaryResponseDto(val summary: GameHistorySummaryDto)

@Serializable
data class GameHistorySummaryDto(
    val session: GameHistorySummarySessionDto,
    val quiz: GameHistoryQuizDto? = null,
    val leaderboard: List<LeaderboardRowDto> = emptyList(),
    val perQuestion: List<QuestionStatDto>? = null,
    val viewer: GameHistoryViewerDto
) {
    fun toDomain(): GameHistorySummary {
        val rows = leaderboard.map { it.toDomain() }
        val viewerDomain = viewer.toDomain()
        val hidden = !viewerDomain.isHost &&
                session.config.flow.showLeaderboard == ShowLeaderboard.NEVER
        return GameHistorySummary(
            sessionId = session.id,
            sessionName = session.sessionName,
            gameMode = session.gameMode,
            sessionStatus = session.sessionStatus,
            config = session.config,
            totalPlayers = session.totalPlayers,
            totalQuestions = session.totalQuestions,
            finishedAt = session.finishedAt ?: session.createdAt,
            hostName = session.hostName,
            hostAvatar = session.hostAvatar,
            quiz = quiz?.toDomain(),
            leaderboard = if (hidden) emptyList() else rows,
            perQuestion = if (viewerDomain.isHost) perQuestion.orEmpty()
                .map { it.toDomain() } else emptyList(),
            viewer = viewerDomain,
            viewerResult = viewerDomain.playerId?.let { playerId -> rows.firstOrNull { it.id == playerId } },
            leaderboardHiddenByConfig = hidden,
            sessionCode = session.sessionCode
        )
    }
}

@Serializable
data class GameHistorySummarySessionDto(
    val id: Long,
    @SerialName("session_name") val sessionName: String,
    @SerialName("game_mode") val gameMode: GameMode,
    @SerialName("session_status") val sessionStatus: SessionStatus,
    val config: GameConfig = GameConfig(),
    @SerialName("total_players") val totalPlayers: Int = 0,
    @SerialName("total_questions") val totalQuestions: Int = 0,
    @SerialName("finished_at") val finishedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("session_host_name") val hostName: String? = null,
    @SerialName("session_host_avatar") val hostAvatar: String? = null,
    @SerialName("session_code") val sessionCode: String? = null
)

@Serializable
data class GameHistoryQuizDto(
    val id: Long? = null,
    @SerialName("quiz_name") val name: String? = null,
    @SerialName("quiz_description") val description: String? = null,
    @SerialName("quiz_image") val image: String? = null,
    @SerialName("quiz_category") val category: String? = null,
    @SerialName("quiz_language") val language: String? = null
) {
    fun toDomain() = GameHistoryQuiz(id, name, description, image, category, language)
}

@Serializable
data class GameHistoryViewerDto(
    val isHost: Boolean = false,
    val playerId: Long? = null
) {
    fun toDomain() = GameHistoryViewer(isHost = isHost, playerId = playerId)
}

@Serializable
data class GameHistoryResponseDto(val sessions: List<GameHistoryItemDto> = emptyList())

@Serializable
data class GameHistoryItemDto(
    val id: Long,
    @SerialName("session_name") val sessionName: String,
    @SerialName("game_mode") val gameMode: GameMode,
    @SerialName("session_status") val sessionStatus: SessionStatus,
    @SerialName("total_players") val totalPlayers: Int = 0,
    @SerialName("total_questions") val totalQuestions: Int = 0,
    @SerialName("ended_at") val endedAt: String,
    @SerialName("quiz_id") val quizId: Long? = null,
    @SerialName("quiz_name") val quizName: String? = null,
    @SerialName("quiz_image") val quizImage: String? = null,
    @SerialName("host_name") val hostName: String? = null,
    @SerialName("host_avatar") val hostAvatar: String? = null,
    @SerialName("player_score") val playerScore: Int? = null,
    @SerialName("correct_answers_count") val correctAnswersCount: Int? = null,
    val rank: Int? = null
) {
    fun toDomain() = GameHistoryItem(
        sessionId = id,
        sessionName = sessionName,
        gameMode = gameMode,
        sessionStatus = sessionStatus,
        totalPlayers = totalPlayers,
        totalQuestions = totalQuestions,
        endedAt = endedAt,
        quizId = quizId,
        quizName = quizName,
        quizImage = quizImage,
        hostName = hostName,
        hostAvatar = hostAvatar,
        playerScore = playerScore,
        correctAnswersCount = correctAnswersCount,
        rank = rank
    )
}
