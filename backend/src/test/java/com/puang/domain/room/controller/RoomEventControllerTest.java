package com.puang.domain.room.controller;

import com.puang.domain.room.dto.event.PlayerMovedPayload;
import com.puang.domain.room.dto.event.Position;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.service.RoomService;
import com.puang.global.security.util.JwtProvider;
import com.puang.global.sse.GameEvent;
import com.puang.global.sse.GameEventType;
import com.puang.global.sse.SseHub;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RoomEventControllerTest {

    private static final long MEMBER_ID = 1L;
    private static final long OTHER_MEMBER_ID = 2L;
    private static final long STRANGER_ID = 99L;

    @Autowired MockMvc mockMvc;
    @Autowired RoomService roomService;
    @Autowired SseHub sseHub;
    @Autowired JwtProvider jwtProvider;

    private GameRoom room;

    @BeforeEach
    void setUp() {
        room = roomService.getRoom(roomService.createRoom().code());
        room.join(MEMBER_ID, "member");          // slot 0, (0, 0)
        room.join(OTHER_MEMBER_ID, "other");     // slot 1, (15, 0)
    }

    @AfterEach
    void tearDown() {
        sseHub.closeRoom(room.getCode());
        roomService.deleteRoom(room.getCode());
    }

    @Test
    void member_gets_snapshot_first_and_then_room_events() throws Exception {
        MvcResult result = subscribe(MEMBER_ID);
        MockHttpServletResponse response = result.getResponse();

        assertThat(response.getContentType()).startsWith(MediaType.TEXT_EVENT_STREAM_VALUE);
        assertThat(response.getHeader("X-Accel-Buffering")).isEqualTo("no");

        String first = awaitContent(response, c -> c.contains("event:SNAPSHOT"));
        assertThat(first).contains("\"type\":\"SNAPSHOT\"", "\"roomCode\":\"" + room.getCode() + "\"", "\"map\":[[0,");

        sseHub.sendToRoom(GameEvent.of(GameEventType.PLAYER_MOVED, room.getCode(), 1,
                new PlayerMovedPayload(OTHER_MEMBER_ID, new Position(15, 0), new Position(15, 9))));

        // The "event:" line can be written before its "data:" line, so wait for the data itself.
        String content = awaitContent(response, c -> c.contains("\"to\":{\"x\":15,\"y\":9}"));
        assertThat(content.indexOf("event:SNAPSHOT")).isLessThan(content.indexOf("event:PLAYER_MOVED"));
        assertThat(content).contains("\"to\":{\"x\":15,\"y\":9}");
    }

    @Test
    void reconnecting_replaces_the_old_connection() throws Exception {
        MockHttpServletResponse first = subscribe(MEMBER_ID).getResponse();
        awaitContent(first, c -> c.contains("event:SNAPSHOT"));

        MockHttpServletResponse second = subscribe(MEMBER_ID).getResponse();
        awaitContent(second, c -> c.contains("event:SNAPSHOT"));

        assertThat(sseHub.connectionCount(room.getCode())).isEqualTo(1);

        sseHub.sendToRoom(GameEvent.of(GameEventType.ROUND_ENDED, room.getCode(), 1, null));
        awaitContent(second, c -> c.contains("event:ROUND_ENDED"));
        assertThat(first.getContentAsString()).doesNotContain("event:ROUND_ENDED");
    }

    @Test
    void send_to_user_reaches_only_that_user() throws Exception {
        MockHttpServletResponse member = subscribe(MEMBER_ID).getResponse();
        MockHttpServletResponse other = subscribe(OTHER_MEMBER_ID).getResponse();
        awaitContent(member, c -> c.contains("event:SNAPSHOT"));
        awaitContent(other, c -> c.contains("event:SNAPSHOT"));

        sseHub.sendToUser(OTHER_MEMBER_ID, GameEvent.of(GameEventType.ROUND_STARTED, room.getCode(), 1, null));
        // A room-wide event queued afterwards proves the user-only one was already handled.
        sseHub.sendToRoom(GameEvent.of(GameEventType.ROUND_ENDED, room.getCode(), 1, null));

        awaitContent(member, c -> c.contains("event:ROUND_ENDED"));
        awaitContent(other, c -> c.contains("event:ROUND_ENDED"));
        assertThat(member.getContentAsString()).doesNotContain("event:ROUND_STARTED");
        assertThat(other.getContentAsString()).contains("event:ROUND_STARTED");
    }

    @Test
    void non_member_gets_403_with_sse_only_accept_header() throws Exception {
        // The app (okhttp-sse) sends only "Accept: text/event-stream".
        mockMvc.perform(get("/api/rooms/{code}/events", room.getCode())
                        .header(HttpHeaders.AUTHORIZATION, bearer(STRANGER_ID))
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ROOM403"));
    }

    @Test
    void unknown_room_gets_404_with_sse_only_accept_header() throws Exception {
        mockMvc.perform(get("/api/rooms/{code}/events", "NOPE00")
                        .header(HttpHeaders.AUTHORIZATION, bearer(MEMBER_ID))
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROOM404"));
    }

    @Test
    void non_member_gets_403() throws Exception {
        mockMvc.perform(get("/api/rooms/{code}/events", room.getCode())
                        .header(HttpHeaders.AUTHORIZATION, bearer(STRANGER_ID))
                        .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("ROOM403"));
    }

    @Test
    void unknown_room_gets_404() throws Exception {
        mockMvc.perform(get("/api/rooms/{code}/events", "NOPE00")
                        .header(HttpHeaders.AUTHORIZATION, bearer(MEMBER_ID))
                        .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROOM404"));
    }

    @Test
    void missing_token_gets_401() throws Exception {
        mockMvc.perform(get("/api/rooms/{code}/events", room.getCode())
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isUnauthorized());
    }

    private MvcResult subscribe(long userId) throws Exception {
        return mockMvc.perform(get("/api/rooms/{code}/events", room.getCode())
                        .header(HttpHeaders.AUTHORIZATION, bearer(userId))
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(request().asyncStarted())
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andReturn();
    }

    private String bearer(long userId) {
        return "Bearer " + jwtProvider.createAccessToken(userId);
    }

    /** Events are sent on the sse-sender thread, so wait for them to show up. */
    private static String awaitContent(MockHttpServletResponse response, Predicate<String> condition) throws Exception {
        long deadline = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < deadline) {
            String content = response.getContentAsString();
            if (condition.test(content)) {
                return content;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("Timed out. Content so far:\n" + response.getContentAsString());
    }
}
