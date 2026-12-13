package com.puang.domain.room.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.puang.domain.map.repository.MapRepository;
import com.puang.domain.map.service.MapGenerator;
import com.puang.domain.room.dto.RoomResponse;
import com.puang.domain.room.dto.RoomSettingsRequest;
import com.puang.domain.room.exception.RoomErrorCode;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.repository.RoomRepository;
import com.puang.domain.user.entity.User;
import com.puang.domain.user.repository.UserRepository;
import com.puang.global.exception.ProjectException;
import com.puang.global.sse.SseHub;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RoomServiceTest {

    private RoomService roomService;

    @BeforeEach
    void setUp() {
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findById(anyLong())).thenAnswer(inv ->
                Optional.of(User.create("u" + inv.getArgument(0) + "@test.com", "pw", "user" + inv.getArgument(0))));
        roomService = new RoomService(new RoomRepository(), userRepository, mock(SseHub.class), mock(RoundService.class), new MapRepository(), new MapGenerator());
    }


    @Test
    void creatorBecomesHostWithSettings() {
        RoomResponse room = roomService.createRoom(1L, new RoomSettingsRequest(3, 45));

        assertThat(room.hostId()).isEqualTo(1L);
        assertThat(room.settings().maxPlayers()).isEqualTo(3);
        assertThat(room.settings().roundTimeSeconds()).isEqualTo(45);
        assertThat(room.players()).singleElement().satisfies(p -> {
            assertThat(p.nickname()).isEqualTo("user1");
            assertThat(p.host()).isTrue();
            assertThat(p.colorIndex()).isZero();
        });
    }

    @Test
    void joinGivesNextColorAndRejectsWhenFull() {
        String code = roomService.createRoom(1L, new RoomSettingsRequest(2, null)).code();

        RoomResponse joined = roomService.joinRoom(code.toLowerCase(), 2L);

        assertThat(joined.players()).extracting(RoomResponse.PlayerResponse::colorIndex).containsExactly(0, 1);
        // Slot 0 spawns top-left, slot 1 top-right.
        assertThat(joined.players()).extracting(RoomResponse.PlayerResponse::x).containsExactly(0, 15);
        assertThat(joined.players()).extracting(RoomResponse.PlayerResponse::y).containsExactly(0, 0);
        assertThatThrownBy(() -> roomService.joinRoom(code, 3L))
                .isInstanceOfSatisfying(ProjectException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(RoomErrorCode.ROOM_FULL));
    }

    @Test
    void startNeedsEveryGuestReady() {
        String code = roomService.createRoom(1L, null).code();
        roomService.joinRoom(code, 2L);

        assertThatThrownBy(() -> roomService.startGame(code, 1L)).isInstanceOf(ProjectException.class);
        assertThatThrownBy(() -> roomService.startGame(code, 2L)).isInstanceOf(ProjectException.class);

        roomService.setReady(code, 2L, true);
        roomService.startGame(code, 1L);

        assertThat(roomService.getRoomInfo(code).status()).isEqualTo(GameRoom.RoomStatus.PLAYING);
        assertThatThrownBy(() -> roomService.joinRoom(code, 3L)).isInstanceOf(ProjectException.class);
    }

    @Test
    void hostPassesOnAndEmptyRoomIsDeleted() {
        String code = roomService.createRoom(1L, null).code();
        roomService.joinRoom(code, 2L);

        roomService.leaveRoom(code, 1L);
        assertThat(roomService.getRoomInfo(code).hostId()).isEqualTo(2L);

        roomService.leaveRoom(code, 2L);
        assertThatThrownBy(() -> roomService.getRoomInfo(code)).isInstanceOf(ProjectException.class);
    }

    @Test
    void fourCornersAndSlotIsReusedAfterLeave() {
        String code = roomService.createRoom(1L, null).code();
        roomService.joinRoom(code, 2L);
        roomService.joinRoom(code, 3L);
        RoomResponse full = roomService.joinRoom(code, 4L);
        assertThat(full.players()).extracting(p -> p.x() + "," + p.y())
                .containsExactly("0,0", "15,0", "0,15", "15,15");

        roomService.leaveRoom(code, 2L);
        RoomResponse rejoined = roomService.joinRoom(code, 5L);
        assertThat(rejoined.players()).filteredOn(p -> p.userId() == 5L).singleElement()
                .satisfies(p -> assertThat(p.x() + "," + p.y()).isEqualTo("15,0"));
    }

    @Test
    void defaultMaxPlayersIsFour() {
        String code = roomService.createRoom(1L, null).code();
        assertThat(roomService.getRoomInfo(code).settings().maxPlayers()).isEqualTo(4);
    }

    @Test
    void maxPlayersCannotGoBelowCurrentCount() {
        String code = roomService.createRoom(1L, null).code();
        roomService.joinRoom(code, 2L);
        roomService.joinRoom(code, 3L);

        assertThatThrownBy(() -> roomService.updateSettings(code, 1L, new RoomSettingsRequest(2, null)))
                .isInstanceOf(ProjectException.class);
        assertThatThrownBy(() -> roomService.updateSettings(code, 2L, new RoomSettingsRequest(null, 60)))
                .isInstanceOf(ProjectException.class);
        assertThat(roomService.updateSettings(code, 1L, new RoomSettingsRequest(null, 60)).settings().roundTimeSeconds())
                .isEqualTo(60);
    }

    @Test
    void newRoomStartsOnDefaultMapWithItsSpawns() {
        RoomResponse room = roomService.createRoom(1L, null);

        assertThat(room.settings().mapId()).isEqualTo("map-01");
        assertThat(room.settings().mapName()).isEqualTo("Practice");
        assertThat(room.map()[6][6]).isEqualTo(64); // goal tile of map-01
        assertThat(room.players()).singleElement()
                .satisfies(p -> assertThat(p.x() + "," + p.y()).isEqualTo("0,0"));
    }

    @Test
    void hostChangesMapAndPlayersMoveToItsSpawns() {
        String code = roomService.createRoom(1L, null).code();
        roomService.joinRoom(code, 2L);

        RoomResponse room = roomService.updateSettings(code, 1L, new RoomSettingsRequest(null, null, "map-02"));

        assertThat(room.settings().mapId()).isEqualTo("map-02");
        assertThat(room.settings().mapName()).isEqualTo("Breakable Walls");
        assertThat(room.map()[6][8]).isEqualTo(64); // goal tile of map-02
        assertThat(room.players()).extracting(p -> p.x() + "," + p.y()).containsExactly("0,0", "15,0");
        assertThat(roomService.getRoom(code).getBoard().getMovableBlocks()).isNotEmpty();
    }

    @Test
    void unknownMapIsRejectedAndNothingChanges() {
        String code = roomService.createRoom(1L, null).code();

        assertThatThrownBy(() -> roomService.updateSettings(code, 1L, new RoomSettingsRequest(3, null, "nope")))
                .isInstanceOf(ProjectException.class);
        assertThat(roomService.getRoomInfo(code).settings().maxPlayers()).isEqualTo(4);
        assertThat(roomService.getRoomInfo(code).settings().mapId()).isEqualTo("map-01");
    }

    @Test
    void guestCannotChangeMap() {
        String code = roomService.createRoom(1L, null).code();
        roomService.joinRoom(code, 2L);

        assertThatThrownBy(() -> roomService.updateSettings(code, 2L, new RoomSettingsRequest(null, null, "map-03")))
                .isInstanceOf(ProjectException.class);
    }

    @Test
    void replayTakesFinishedRoomBackToWaiting() {
        String code = roomService.createRoom(1L, null).code();
        roomService.joinRoom(code, 2L);
        roomService.setReady(code, 2L, true);
        roomService.startGame(code, 1L);

        // Can't replay while the game is running.
        assertThatThrownBy(() -> roomService.replay(code, 2L))
                .isInstanceOfSatisfying(ProjectException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(RoomErrorCode.GAME_NOT_ENDED));

        // Play a bit: move player 2 off their spawn and break a tile, then end the game.
        GameRoom live = roomService.getRoom(code);
        live.getBoard().putPlayer(new com.puang.domain.room.model.RoomPlayer(2L, 7, 7));
        int originalTile = live.getBoard().tileAt(3, 3);
        live.getBoard().setTile(3, 3, (byte) 0x2F);
        live.end();

        RoomResponse room = roomService.replay(code, 2L);

        assertThat(room.status()).isEqualTo(GameRoom.RoomStatus.WAITING);
        assertThat(room.hostId()).isEqualTo(1L);
        assertThat(room.players()).extracting(p -> p.x() + "," + p.y()).containsExactly("0,0", "15,0");
        assertThat(room.players()).noneMatch(RoomResponse.PlayerResponse::ready);
        assertThat(live.getBoard().tileAt(3, 3)).isEqualTo((byte) originalTile);
        assertThat(live.getRoundState().getNumber()).isZero();

        // The second player to press Replay just gets the waiting room.
        assertThat(roomService.replay(code, 1L).status()).isEqualTo(GameRoom.RoomStatus.WAITING);
        // And the next game can start again once everyone is ready.
        roomService.setReady(code, 2L, true);
        roomService.startGame(code, 1L);
        assertThat(roomService.getRoomInfo(code).status()).isEqualTo(GameRoom.RoomStatus.PLAYING);
    }

    @Test
    void randomMapIsMadeAtStartAndHiddenAgainOnReplay() {
        String code = roomService.createRoom(1L, new RoomSettingsRequest(null, null, MapGenerator.RANDOM_ID)).code();

        RoomResponse waiting = roomService.getRoomInfo(code);
        assertThat(waiting.settings().mapId()).isEqualTo(MapGenerator.RANDOM_ID);
        assertThat(waiting.settings().mapName()).isEqualTo(MapGenerator.RANDOM_NAME);
        assertThat(countGoalTiles(waiting.map())).as("no map yet in the waiting room").isZero();

        roomService.startGame(code, 1L);
        RoomResponse playing = roomService.getRoomInfo(code);
        assertThat(playing.settings().mapId()).isEqualTo(MapGenerator.RANDOM_ID);
        assertThat(countGoalTiles(playing.map())).isEqualTo(1);
        assertThat(roomService.getRoom(code).getBoard().getMovableBlocks()).isNotEmpty();

        roomService.getRoom(code).end();
        RoomResponse replay = roomService.replay(code, 1L);
        assertThat(replay.settings().mapId()).isEqualTo(MapGenerator.RANDOM_ID);
        assertThat(countGoalTiles(replay.map())).isZero();
    }

    private static int countGoalTiles(int[][] map) {
        return (int) java.util.Arrays.stream(map).flatMapToInt(java.util.Arrays::stream).filter(t -> t >> 4 == 4).count();
    }

    @Test
    void onlyMembersCanReplay() {
        String code = roomService.createRoom(1L, null).code();
        assertThatThrownBy(() -> roomService.replay(code, 9L))
                .isInstanceOfSatisfying(ProjectException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(RoomErrorCode.NOT_ROOM_MEMBER));
    }
}
