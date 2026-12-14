# SSE 실시간 이벤트 / SSE real-time events

방 안의 변화(입장, 이동, 라운드 등)를 서버가 앱으로 바로 보내는 통로임. 앱 → 서버 요청은 전부 REST, 서버 → 앱은 SSE만 씀.  
The channel the server uses to push room changes (joins, moves, rounds, ...) to the app. App → server requests are REST; server → app is SSE only.

## 연결 / Connecting

```
GET /api/rooms/{code}/events
Authorization: Bearer <accessToken>
Accept: text/event-stream
```

- 그 방 참가자만 연결 가능함. 연결 전에 실패하면 일반 `ApiResponse` JSON이 옴.  
  Only players in the room can connect. Failures before the stream opens return a normal `ApiResponse` JSON.

  | 상태 / Status | code | 의미 / Meaning |
  |---|---|---|
  | 401 | AUTH401 / AUTH4011 / AUTH4012 | 토큰 없음·잘못됨·만료 / Missing, invalid or expired token |
  | 403 | ROOM403 | 방 참가자가 아님 / Not a player in this room |
  | 404 | ROOM404 | 방 없음 / Room not found |

- 한 사람당 방 하나에 연결 하나만 유지함. 다시 연결하면 이전 연결은 서버가 닫음.  
  One connection per user per room. A new connection closes the previous one.
- **연결(재연결 포함) 직후 첫 이벤트는 항상 `SNAPSHOT`임.** 앱은 이걸로 화면 전체를 다시 그리면 됨. 놓친 이벤트를 다시 보내 주지는 않으므로 `Last-Event-ID`는 안 써도 됨.  
  **The first event after (re)connecting is always `SNAPSHOT`.** Redraw everything from it. Missed events are not replayed, so `Last-Event-ID` is not needed.
- 서버가 15초마다 `:ping` 주석 줄을 보냄. 앱의 read timeout은 60초 정도로 두고, 끊기면 앱이 다시 연결해야 함(okhttp-sse는 자동 재연결 없음).  
  The server sends a `:ping` comment every 15 seconds. Use a read timeout of about 60 seconds, and reconnect from the app when the stream drops (okhttp-sse does not reconnect by itself).
- 연결은 최대 60분 유지됨. 끝나면 다시 연결하면 됨.  
  A connection lasts up to 60 minutes; reconnect after that.

## 이벤트 형식 / Event format

```
id:7
event:PLAYER_MOVED
data:{"type":"PLAYER_MOVED","roomCode":"AB12CD","round":3,"serverTime":1765080000000,"payload":{...}}
```

| 필드 / Field | 설명 / Description |
|---|---|
| `id` | 방마다 1씩 증가하는 번호 / Increases by one per event in a room |
| `event` / `type` | 이벤트 종류 / Event type |
| `round` | 이벤트가 만들어질 때의 라운드 / Round when the event was made |
| `serverTime` | 서버 시각(epoch ms). 앱 카운트다운 보정용 / Server clock in epoch ms, for correcting countdowns |
| `payload` | 종류별 데이터 / Type-specific data |

좌표는 `{"x":..,"y":..}`, 왼쪽 위가 (0,0)임.  
Positions are `{"x":..,"y":..}` with (0,0) at the top-left.

## 이벤트 종류 / Event types

| type | payload | 언제 / When |
|---|---|---|
| `SNAPSHOT` | `map[y][x]`(0~255), `players[{userId,x,y,nickname,colorIndex,ready,connected}]`, `movableBlocks[{id,x,y}]`, `status`, `hostId`, `settings{maxPlayers,roundTimeSeconds,mapId,mapName}`, `round{number,thinkingEndsAt,moveDeadline,actedUserIds,blockMovesLeft}`(게임 중일 때만, 아니면 null / only while playing, else null), `ranking[userId]`(지금까지 골인 순서 / goal arrival order so far) | 연결 직후 / Right after connecting |
| `PLAYER_JOINED` | `userId`, `position`, `nickname`, `colorIndex`(0~3, 스폰 모서리와 같음 / same as spawn corner) | 누가 방에 들어옴 / Someone joined |
| `PLAYER_LEFT` | `userId`, `hostId`(나간 뒤 방장 / host after the leave) | 누가 나감 / Someone left |
| `PLAYER_READY` | `userId`, `ready` | 대기실에서 준비·취소 / Ready or cancel in the waiting room |
| `PLAYER_CONNECTION` | `userId`, `connected` | 앱 연결이 끊김(false)·다시 연결됨(true). 끊겨도 방에서 나가지 않음 / A player's app lost (false) or got back (true) its connection. They stay in the room |
| `ROOM_SETTINGS_CHANGED` | `maxPlayers`, `roundTimeSeconds`, `mapId`, `mapName` | 방장이 설정 변경. 맵이 바뀌면 타일·블록·시작 위치도 바뀌므로 게임 화면은 `GAME_STARTED`의 state를 씀 / The host changed settings. A new map also changes tiles, blocks and spawns; the game screen uses the state in `GAME_STARTED` |
| `GAME_STARTED` | `state` (SNAPSHOT payload와 같음 / same as SNAPSHOT payload) | 게임 시작 / Game started |
| `ROUND_STARTED` | `thinkingEndsAt`, `moveDeadline` (epoch ms) | 라운드 시작. 생각 시간 끝 이후 이동 가능 / Round start; moves allowed after thinking time |
| `PLAYER_MOVED` | `userId`, `from`, `to`, `hitWall{x,y,tile}`(부서지는 벽에 부딪혔을 때 새 칸 값, 없으면 null / new tile value of a breakable wall that was hit, else null) | 플레이어 이동 / A player moved |
| `BLOCK_MOVED` | `blockId`, `from`, `to`, `movedBy`, `remainingBlockMoves`, `hitWall{x,y,tile}` | movable 블록 이동 / A movable block moved |
| `PLAYER_FINISHED` | `userId`, `rank`(1부터 / from 1) | 골 칸에 멈춤. 게임은 남은 사람끼리 계속됨 / A player stopped on a goal tile. The game goes on for the others |
| `ROUND_ENDED` | `notMoved[userId]` (골인 안 한 사람만 / players still racing only) | 라운드 끝 / Round ended |
| `GAME_ENDED` | `ranking[userId]`(골인 순서, 0번이 1등 / arrival order, index 0 is 1st), `winnerIds[userId]`(1등 1명 / the 1st place) | 게임 끝. 결과 화면을 위해 연결은 유지, 나가기 시 정리 / Game over; the stream stays open for the result screen and is cleaned up on leave |
| `ROOM_RESET` | `state` (SNAPSHOT payload와 같음 / same as SNAPSHOT payload) | 누가 결과창에서 Replay를 눌러 방이 대기실로 돌아감(`POST /api/rooms/{code}/replay`). 아직 안 누른 사람은 결과창에 남음 / Someone pressed Replay and the room is a waiting room again. Players who have not pressed it stay on the result screen |

`map`의 칸 값은 `maps/README.md`의 칸 바이트 정의를 따름.  
Tile values in `map` follow the byte definitions in `maps/README.md`.

## 서버에서 이벤트 보내기 / Sending events from the server

`SseHub`를 주입받아 한 줄로 보냄. 전송은 별도 `sse-sender` 스레드에서 하므로 게임 로직(WorldWorker)이 기다리지 않음.  
Inject `SseHub` and send in one line. Sending runs on a separate `sse-sender` thread, so game logic (WorldWorker) never waits.

```java
sseHub.sendToRoom(GameEvent.of(GameEventType.PLAYER_MOVED, room.getCode(), room.getRound(),
        new PlayerMovedPayload(userId, new Position(fromX, fromY), new Position(toX, toY))));

sseHub.sendToUser(userId, event);       // 한 명에게만 / to one user
sseHub.disconnect(roomCode, userId);    // 방 나갈 때 / when a user leaves
sseHub.closeRoom(roomCode);             // 게임 끝·방 삭제 시 / after GAME_ENDED or room deletion
```

payload 클래스는 `domain/room/dto/event`에 있음.  
Payload classes are in `domain/room/dto/event`.

## 코드 위치 / Code layout

| 파일 / File | 역할 / Role |
|---|---|
| `global/sse/SseHub` | 연결 보관, 전송, 하트비트 / Keeps connections, sends events, heartbeat |
| `global/sse/GameEvent`, `GameEventType` | 이벤트 공통 형식 / Common event format |
| `domain/room/controller/RoomEventController` | `GET /api/rooms/{code}/events` |
| `domain/room/service/RoomEventService` | 참가자 확인 + SNAPSHOT 만들기 / Membership check and SNAPSHOT |
| `domain/room/dto/event/*` | 이벤트별 payload / Per-event payloads |

## 참고 / Notes

- SSE 응답은 비동기 디스패치에서 끝나서 `SecurityConfig`에서 `ASYNC`, `ERROR` 디스패치는 인증 검사를 건너뜀(요청 처음에 이미 JWT 검사함).  
  SSE responses complete in an async dispatch, so `SecurityConfig` skips auth for `ASYNC` and `ERROR` dispatches (the JWT was already checked on the original request).
- 응답에 `X-Accel-Buffering: no`를 넣어서 nginx 설정을 바꾸지 않아도 이벤트가 바로 전달됨.  
  The response sets `X-Accel-Buffering: no`, so nginx forwards events immediately without config changes.
- 순위: 골 칸에서 멈춘 순서. 같은 라운드면 서버에 먼저 도착한 요청이 앞 순위. 모두 골인해야 게임이 끝남.  
  Ranking: the order players stop on a goal tile. Within a round, the request that reaches the server first ranks higher. The game ends once everyone has finished.
- 미정: 시간 안에 이동하지 않은 플레이어 처리. 지금은 그 라운드를 건너뛰고 `ROUND_ENDED.notMoved`에만 넣음.  
  Undecided: players who do not move in time. For now they just skip the round and are listed in `ROUND_ENDED.notMoved`.

## 라운드 진행 / Round flow

`domain/room/service/RoundService`

1. 방장이 시작 → `GAME_STARTED` → 바로 `ROUND_STARTED`(1라운드). 대기실에서는 `round`가 0.  
   Host starts → `GAME_STARTED` → `ROUND_STARTED` for round 1 right away. `round` is 0 in the waiting room.
2. 생각 시간 5초(`thinkingEndsAt`) 동안 행동 요청은 `ROOM4096`으로 거절.  
   Actions during the 5-second thinking time are rejected with `ROOM4096`.
3. 이동 시간(방 설정 라운드 시간) 동안 플레이어당 1번 행동: 자기 이동 또는 movable 블록 이동. 두 번째는 `ROOM4097`.  
   During the move time (room round time), each player acts once: move self or a movable block. A second action gets `ROOM4097`.
4. movable 블록 이동은 플레이어당 한 게임에 2번. 다 쓰면 `ROOM4098`.  
   Each player can move blocks twice per game. After that, `ROOM4098`.
5. 전원 행동 또는 `moveDeadline` 도달 → `ROUND_ENDED` → 다음 `ROUND_STARTED`. 게임 중 누가 나가면 남은 사람 기준으로 다시 판단.  
   Everyone acted or `moveDeadline` passed → `ROUND_ENDED` → next `ROUND_STARTED`. If someone leaves mid-game, it is checked again for those left.
6. 골 칸(상위 4비트 `0100`)에서 멈추면 `PLAYER_FINISHED`. 골인한 플레이어는 더 행동하지 않고(`ROOM40911`) 다른 플레이어를 막지 않음. 라운드는 아직 골인 안 한 사람 기준으로 진행.  
   Stopping on a goal tile (upper 4 bits `0100`) sends `PLAYER_FINISHED`. A finished player no longer acts (`ROOM40911`) and no longer blocks others. Rounds only wait for players still racing.
7. 2명 이상으로 시작한 게임에서 골인 안 한 사람이 1명만 남으면, 그 사람은 혼자 계속하지 않고 바로 꼴찌로 `PLAYER_FINISHED` → `GAME_ENDED`에 전체 순위. 혼자 시작한 게임은 골인할 때까지 계속함.  
   In a game that started with 2 or more players, once only one player is still racing, they take the last place right away (`PLAYER_FINISHED`), then `GAME_ENDED` carries the full ranking. A solo game goes on until the player reaches the goal.

이동 코드에서 쓰는 법 / How the move code uses it:

```java
MoveResponse res = roundService.act(roomCode, userId, ActionType.MOVE_SELF, () -> {
    // 미끄러짐 계산, room 좌표 갱신, PLAYER_MOVED 전송 / slide, update room positions, send PLAYER_MOVED
    return response;
});
```

`act`는 방 잠금 안에서 검사 → 이동 → 행동 처리 → 골인/라운드 종료 확인을 한 번에 함. 이동 중 예외가 나면 행동 기회는 그대로 남음.  
`act` checks, runs the move, records the action, and checks goal/round end under the room lock. If the move throws, the player keeps their action.

## 다시 하기 / Replay

`POST /api/rooms/{code}/replay` (본문 없음 / no body) → 응답 `RoomResponse` (대기실 상태 / waiting room)

- 게임이 끝난(`ENDED`) 방을 대기실(`WAITING`)로 되돌림. 방 멤버 누구나 호출 가능.  
  Turns a finished (`ENDED`) room back into a waiting room (`WAITING`). Any member can call it.
- 처음 누른 사람이 방을 초기화함: 맵 다시 로드(부서진 벽·movable 블록 원위치), 모두 스폰 위치로, 라운드 0, 블록 이동 2회 충전, 준비 해제. 멤버·방장·색·설정은 유지. 이때 `ROOM_RESET` 전송.  
  The first caller resets the room: reloads the map (broken walls and movable blocks come back), puts everyone on their spawn, round 0, block moves refilled, ready cleared. Members, host, colors and settings stay. Sends `ROOM_RESET`.
- 이후 누른 사람은 이미 대기실이므로 방만 돌려받음. 게임 중이면 `ROOM40910`.  
  Later callers just get the waiting room. While playing it fails with `ROOM40910`.
- 아직 결과창에 있는 사람은 준비가 풀려 있어서 방장이 그 사람 없이 시작할 수 없음(뒤로가기로 나갈 수는 있음).  
  Players still on the result screen are not ready, so the host can't start without them (they can still leave with back).

## 이동 API / Move API

`domain/player/controller/PlayerMoveController` → `domain/player/service/PlayerMoveService` (feat/#12 이동 코드를 방 맵으로 옮김 / ported from feat/#12 onto the room map)

| 요청 / Request | 본문 / Body | 설명 / Description |
|---|---|---|
| `POST /api/rooms/{code}/move` | `{"direction":"UP"}` (`UP`·`DOWN`·`LEFT`·`RIGHT`) | 내 캐릭터 이동. 응답 `userId, direction, from, to, path[], hitWall, reachedGoal` / Move my character |
| `POST /api/rooms/{code}/blocks/{blockId}/move` | `{"direction":"LEFT"}` | movable 블록 이동. 응답 `blockId, direction, from, to, path[], hitWall, remainingBlockMoves` / Move a movable block |

이동 규칙 / Movement rules (`Board.slide`):
- 막힐 때까지 미끄러짐. 막는 것: 맵 끝, 벽(`0001`), movable 칸(`0011`), 다른 플레이어, movable 블록.  
  Slides until blocked by the map edge, walls (`0001`), movable tiles (`0011`), other players or movable blocks.
- 빈칸·골 칸은 지나감. 골은 그 칸에 멈췄을 때만 승리.  
  Empty and goal tiles are passed through. A goal wins only when the slide stops on it.
- 부서지는 벽(`0010`)에 부딪히면 앞 칸에 멈추고 내구도 1 감소, 0이면 빈칸이 됨. 바뀐 칸은 `hitWall`로 알림.  
  Hitting a breakable wall (`0010`) stops on the cell before and takes 1 durability; at 0 it becomes empty. The change is sent as `hitWall`.
- 블록도 같은 규칙으로 미끄러짐(플레이어를 밀지는 않음).  
  Blocks slide by the same rules (they do not push players).

에러 / Errors: `ROOM4096` 생각 시간 / thinking time, `ROOM4097` 이번 라운드 이미 행동 / already acted, `ROOM4098` 블록 이동 다 씀 / no block moves left, `ROOM4099` 그 방향으로 전혀 못 움직임(행동 기회 유지) / can't move at all (action kept), `ROOM4041` 없는 블록 / unknown block, `ROOM4095` 게임 중 아님 / not playing.

## 앱에서 받기 / Receiving in the app

`frontend/app/src/main/java/com/puang/app/data/realtime/`

| 파일 / File | 역할 / Role |
|---|---|
| `RoomEventsClient` | okhttp-sse로 연결, 끊기면 1·2·4·8·10초 간격으로 재연결, 401/403/404면 중단 / Connects with okhttp-sse, retries after 1, 2, 4, 8, 10 s, stops on 401/403/404 |
| `GameEvents` | 이벤트 JSON 모델과 파싱 / Event JSON models and parsing |
| `RoomState` | 이벤트를 차례로 적용한 방 상태(화면이 그대로 그리면 됨) / Room state built from events, ready for the screen |

```kotlin
val client = RoomEventsClient()
var state = RoomState()

client.connect(roomCode) { tokenStore.accessToken }.collect { update ->
    when (update) {
        is RoomStreamUpdate.Event -> state = state.reduce(update.event)
        is RoomStreamUpdate.Rejected -> { /* leave the room or log in again */ }
        RoomStreamUpdate.Connected, is RoomStreamUpdate.Reconnecting -> Unit
    }
}
```

- 화면을 벗어나면 collect를 취소하면 연결이 닫힘(viewModelScope 등에서 collect).  
  Cancelling the collector closes the connection (collect in viewModelScope or similar).
- SNAPSHOT의 `round`로 라운드 중 재연결해도 마감 시각을 알 수 있음. 앱의 `RoomState`는 아직 이 필드를 안 읽음.  
  SNAPSHOT's `round` gives the deadlines after a mid-round reconnect. The app's `RoomState` does not read this field yet.
