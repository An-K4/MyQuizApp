package android.kma.myquizzapp.feature.game_player.domain

import android.kma.myquizzapp.core.common.model.GameEnded
import android.kma.myquizzapp.core.common.model.GameMode
import android.kma.myquizzapp.core.common.model.PlayerAnswer
import android.kma.myquizzapp.core.common.repository.GameResultRepository
import android.kma.myquizzapp.core.common.repository.PlayerGameSocketRepository
import android.kma.myquizzapp.core.common.repository.StoredGameResult
import javax.inject.Inject

/** Boundary duy nhất giữa GameViewModel và socket repository. */
class PlayerGameSessionUseCase @Inject constructor(
    private val repository: PlayerGameSocketRepository,
    private val gameResults: GameResultRepository
) {
    fun events(socketToken: String) = repository.events(socketToken)
    suspend fun joinAndSync() {
        repository.joinLobby()
        repository.sync()
    }

    suspend fun submit(answer: PlayerAnswer, questionIndex: Int) =
        repository.submitAnswer(answer, questionIndex)
    suspend fun requestNext() = repository.requestNextQuestion()
    fun saveResult(
        gameId: Long,
        playerId: Long,
        result: GameEnded,
        mode: GameMode?,
        socketToken: String,
        reviewQuestionTypes: Map<Long, String> = emptyMap()
    ) {
        gameResults.save(
            StoredGameResult(
                gameId, playerId, result, mode, socketToken,
                reviewQuestionTypes = reviewQuestionTypes.toMap()
            )
        )
    }

    suspend fun sync() = repository.sync()
    suspend fun disconnect() = repository.disconnect()
}
