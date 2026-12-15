package android.kma.myquizzapp.core.network.socket

import android.kma.myquizzapp.core.common.model.GameEvent
import android.kma.myquizzapp.core.common.model.PlayerAnswer
import android.kma.myquizzapp.core.common.repository.PlayerGameSocketRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayerGameSocketRepositoryImpl @Inject constructor(
    private val client: GameSocketClient,
    private val ackMapper: SocketAckMapper
) : PlayerGameSocketRepository {
    override fun events(socketToken: String): Flow<GameEvent> = client.events(socketToken)
    override suspend fun joinLobby() = client.emit(GameSocketEvents.LOBBY_JOIN)
    override suspend fun disconnect() = client.disconnect()
    override suspend fun leaveLobby() = client.emit(GameSocketEvents.LOBBY_LEAVE)
    override suspend fun requestNextQuestion() = client.emit(GameSocketEvents.QUESTION_NEXT)
    override suspend fun sync() = client.emit(GameSocketEvents.PLAYER_SYNC)

    override suspend fun submitAnswer(answer: PlayerAnswer, questionIndex: Int) = ackMapper.toAnswerAck(
        client.emitJsonWithAck(
            event = GameSocketEvents.QUESTION_ANSWER,
            payloadJson = buildJsonObject {
                put("answer", answer.toWireJsonElement())
                put("index", JsonPrimitive(questionIndex))
            }.toString()
        )
    )

    private fun PlayerAnswer.toWireJsonElement(): JsonElement = when (this) {
        is PlayerAnswer.SingleChoice -> JsonPrimitive(optionId)
        is PlayerAnswer.MultipleSelect -> JsonArray(optionIds.map(::JsonPrimitive))
        is PlayerAnswer.Text -> JsonPrimitive(value)
    }
}
