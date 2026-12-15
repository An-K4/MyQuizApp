package android.kma.myquizzapp.core.network.socket

import android.kma.myquizzapp.core.common.model.GamePhase
import android.kma.myquizzapp.core.common.model.PlayerAnswer
import android.kma.myquizzapp.core.network.di.NetworkModule
import io.socket.client.Ack
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Regression tests for Socket.IO client -> server wire contracts:
 * - BUG-REG-03A: `question:answer` must include integer `index` alongside `answer`.
 * - BUG-REG-03B: `game:next` must include `{ index, phase }` for valid phases only.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SocketWirePayloadRegressionTest {

    private class CapturingManagedSocket : ManagedSocket {
        val emitted = mutableListOf<Pair<String, String?>>()
        val emittedWithAck = mutableListOf<Pair<String, String>>()
        var ackPayload: String =
            """{"accepted":true,"isLate":false,"lives":null,"eliminated":false,"serverTime":"2026-12-15T00:00:00Z"}"""

        override fun on(event: String, listener: (Array<out Any?>) -> Unit) = Unit
        override fun off() = Unit
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun connected(): Boolean = true

        override fun emit(event: String, payloadJson: String?) {
            emitted += event to payloadJson
        }

        override fun emitWithAck(event: String, payloadJson: String, ack: Ack) {
            emittedWithAck += event to payloadJson
            ack.call(ackPayload)
        }
    }

    private class AlwaysOnlineObserver : SocketNetworkObserver {
        override fun hasValidatedNetwork(): Boolean = true
        override fun register(onValidatedAvailable: () -> Unit): () -> Unit = {}
    }

    @Test
    fun `BUG-REG-03A question answer payload must include integer question index`() = runTest {
        val socket = CapturingManagedSocket()
        val json = NetworkModule.providePreserveCaseJson()
        val client = GameSocketClient(
            networkObserver = AlwaysOnlineObserver(),
            mapper = GameEventMapper(json),
            socketFactory = { _, _ -> socket }
        )
        val repo = PlayerGameSocketRepositoryImpl(client, SocketAckMapper(json))

        val job = launch { repo.events("player-token").collect { } }
        runCurrent()

        repo.submitAnswer(PlayerAnswer.SingleChoice("0"), questionIndex = 2)
        repo.submitAnswer(PlayerAnswer.MultipleSelect(listOf("0", "2")), questionIndex = 3)
        repo.submitAnswer(PlayerAnswer.Text("Ha Noi"), questionIndex = 4)

        val single = Json.parseToJsonElement(socket.emittedWithAck[0].second).jsonObject
        assertEquals(GameSocketEvents.QUESTION_ANSWER, socket.emittedWithAck[0].first)
        assertEquals("0", single["answer"]?.jsonPrimitive?.content)
        assertEquals("2", single["index"]?.jsonPrimitive?.content)

        val multi = Json.parseToJsonElement(socket.emittedWithAck[1].second).jsonObject
        assertEquals(listOf("0", "2"), multi["answer"]?.jsonArray?.map { it.jsonPrimitive.content })
        assertEquals("3", multi["index"]?.jsonPrimitive?.content)

        val text = Json.parseToJsonElement(socket.emittedWithAck[2].second).jsonObject
        assertEquals("Ha Noi", text["answer"]?.jsonPrimitive?.content)
        assertEquals("4", text["index"]?.jsonPrimitive?.content)

        job.cancel()
        runCurrent()
    }

    @Test
    fun `BUG-REG-03B host game next payload must include index and phase`() = runTest {
        val socket = CapturingManagedSocket()
        val json = NetworkModule.providePreserveCaseJson()
        val client = GameSocketClient(
            networkObserver = AlwaysOnlineObserver(),
            mapper = GameEventMapper(json),
            socketFactory = { _, _ -> socket }
        )
        val repo = HostGameSocketRepositoryImpl(client, SocketAckMapper(json))

        val job = launch { repo.events("host-token").collect { } }
        runCurrent()

        repo.nextQuestion(index = 1, phase = GamePhase.QUESTION_ACTIVE)
        repo.nextQuestion(index = 1, phase = GamePhase.SHOWING_RESULTS)
        repo.nextQuestion(index = 1, phase = GamePhase.QUESTION_LOCKED)

        assertEquals(2, socket.emitted.count { it.first == GameSocketEvents.GAME_NEXT })

        val activeRaw = socket.emitted[0].second
        assertNotNull(activeRaw)
        val activeObj = Json.parseToJsonElement(activeRaw!!).jsonObject
        assertEquals("1", activeObj["index"]?.jsonPrimitive?.content)
        assertEquals("question_active", activeObj["phase"]?.jsonPrimitive?.content)

        val resultsObj = Json.parseToJsonElement(socket.emitted[1].second!!).jsonObject
        assertEquals("1", resultsObj["index"]?.jsonPrimitive?.content)
        assertEquals("showing_results", resultsObj["phase"]?.jsonPrimitive?.content)
        assertFalse(socket.emitted.any { it.second?.contains("question_locked") == true })

        job.cancel()
        runCurrent()
    }
}
