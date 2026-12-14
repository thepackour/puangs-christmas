package com.puang.domain.room.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.puang.domain.map.repository.MapRepository;
import com.puang.domain.map.service.MapGenerator;
import com.puang.domain.room.dto.RoomResponse;
import com.puang.domain.room.dto.event.PlayerConnectionPayload;
import com.puang.domain.room.repository.RoomRepository;
import com.puang.domain.user.entity.User;
import com.puang.domain.user.repository.UserRepository;
import com.puang.global.sse.GameEvent;
import com.puang.global.sse.GameEventType;
import com.puang.global.sse.SseHub;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RoomEventServiceTest {

    private RoomService roomService;
    private SseHub sseHub;
    private RoomEventService events;
    private String code;

    @BeforeEach
    void setUp() {
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findById(anyLong())).thenAnswer(inv ->
                Optional.of(User.create("u" + inv.getArgument(0) + "@test.com", "pw", "user" + inv.getArgument(0))));
        RoomRepository roomRepository = new RoomRepository();
        sseHub = mock(SseHub.class);
        roomService = new RoomService(roomRepository, userRepository, sseHub, mock(RoundService.class), new MapRepository(), new MapGenerator());
        events = new RoomEventService(roomService, roomRepository, sseHub);

        code = roomService.createRoom(1L, null).code();
        roomService.joinRoom(code, 2L);
        clearInvocations(sseHub);
    }

    @Test
    void disconnectedPlayerStaysInTheRoomAndIsShownOffline() {
        events.onDisconnected(code, 2L);

        RoomResponse room = roomService.getRoomInfo(code);
        assertThat(room.players()).hasSize(2);
        assertThat(room.players().get(1).connected()).isFalse();
        assertThat(room.players().get(0).connected()).isTrue();
        assertThat(sentConnection()).isEqualTo(new PlayerConnectionPayload(2L, false));
    }

    @Test
    void reconnectingShowsThePlayerOnlineAgain() {
        events.onDisconnected(code, 2L);
        clearInvocations(sseHub);

        events.subscribe(code, 2L);

        assertThat(roomService.getRoomInfo(code).players().get(1).connected()).isTrue();
        assertThat(sentConnection()).isEqualTo(new PlayerConnectionPayload(2L, true));
    }

    @Test
    void noEventWhenANewerStreamIsAlreadyOpen() {
        when(sseHub.isConnected(code, 2L)).thenReturn(true);

        events.onDisconnected(code, 2L);

        assertThat(roomService.getRoomInfo(code).players().get(1).connected()).isTrue();
        verify(sseHub, never()).sendToRoom(any());
    }

    @Test
    void noEventWhenConnectingWhileAlreadyOnline() {
        events.subscribe(code, 2L);

        verify(sseHub, never()).sendToRoom(any());
        verify(sseHub).subscribe(eq(code), eq(2L), any());
    }

    private Object sentConnection() {
        ArgumentCaptor<GameEvent> captor = ArgumentCaptor.forClass(GameEvent.class);
        verify(sseHub).sendToRoom(captor.capture());
        assertThat(captor.getValue().type()).isEqualTo(GameEventType.PLAYER_CONNECTION);
        return captor.getValue().payload();
    }
}
