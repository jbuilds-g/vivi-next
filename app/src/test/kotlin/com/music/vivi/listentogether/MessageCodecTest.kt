package com.music.vivi.listentogether

import com.music.vivi.listentogether.proto.Listentogether
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class MessageCodecTest {
    private val joinRoom = JoinRoomPayload(roomCode = "ABCD", username = "Listener")

    @Test
    fun jsonKeepsExistingJoinRoomFieldNames() {
        val codec = MessageCodec(MessageFormat.JSON)
        val (type, payload) = codec.decode(codec.encode(MessageTypes.JOIN_ROOM, joinRoom))

        assertEquals("join_room", type)
        assertEquals(
            Json.parseToJsonElement("""{"room_code":"ABCD","username":"Listener"}"""),
            Json.parseToJsonElement(payload.decodeToString()),
        )
    }

    @Test
    fun protobufKeepsExistingJoinRoomFields() {
        val codec = MessageCodec(MessageFormat.PROTOBUF)
        val (type, payload) = codec.decode(codec.encode(MessageTypes.JOIN_ROOM, joinRoom))
        val message = Listentogether.JoinRoomPayload.parseFrom(payload)

        assertEquals("join_room", type)
        assertEquals(joinRoom.roomCode, message.roomCode)
        assertEquals(joinRoom.username, message.username)
    }
}
