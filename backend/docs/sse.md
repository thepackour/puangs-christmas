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
| `SNAPSHOT` | `map[y][x]`(0~255), `players[{userId,x,y,nickname,colorIndex,ready}]`, `movableBlocks[{id,x,y}]`, `status`, `hostId`, `settings{maxPlayers,roundTimeSeconds}` | 연결 직후 / Right after connecting |
| `PLAYER_JOINED` | `userId`, `position`, `nickname`, `colorIndex`(0~3, 스폰 모서리와 같음 / same as spawn corner) | 누가 방에 들어옴 / Someone joined |
| `PLAYER_LEFT` | `userId`, `hostId`(나간 뒤 방장 / host after the leave) | 누가 나감 / Someone left |
| `PLAYER_READY` | `userId`, `ready` | 대기실에서 준비·취소 / Ready or cancel in the waiting room |
| `ROOM_SETTINGS_CHANGED` | `maxPlayers`, `roundTimeSeconds` | 방장이 설정 변경 / The host changed settings |
| `GAME_STARTED` | `state` (SNAPSHOT payload와 같음 / same as SNAPSHOT payload) | 게임 시작 / Game started |
| `ROUND_STARTED` | `thinkingEndsAt`, `moveDeadline` (epoch ms) | 라운드 시작. 생각 시간 끝 이후 이동 가능 / Round start; moves allowed after thinking time |
| `PLAYER_MOVED` | `userId`, `from`, `to` | 플레이어 이동 / A player moved |
| `BLOCK_MOVED` | `blockId`, `from`, `to`, `movedBy`, `remainingBlockMoves` | movable 블록 이동 / A movable block moved |
| `ROUND_ENDED` | `notMoved[userId]` | 라운드 끝 / Round ended |
| `GAME_ENDED` | `winnerIds[userId]` | 게임 끝. 이후 서버가 연결을 닫음 / Game over; the server then closes the stream |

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
- 미정: 시간 내 미이동 처리, 같은 라운드 동시 골인 시 승자. 그래서 `GAME_ENDED`는 승자 목록으로 둠.  
  Undecided: what happens to players who do not move in time, and who wins when several reach the goal in the same round. That is why `GAME_ENDED` carries a list of winners.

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
- SNAPSHOT에는 아직 라운드 진행 단계·마감 시각이 없음. 라운드 중 재연결하면 다음 ROUND_STARTED까지 `phase`가 정확하지 않을 수 있음.  
  SNAPSHOT does not carry the round phase or deadlines yet, so after reconnecting mid-round `phase` may be off until the next ROUND_STARTED.
