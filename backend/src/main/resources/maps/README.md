# 임시 맵 데이터 / Temporary map data

게임 시작 시 서버가 불러오는 16×16 고정 맵. 방장이 "Random"을 고르면 게임 시작마다 서버가 새 맵을 만듦([랜덤 맵](#랜덤-맵--random-map) 참고).  
Fixed 16×16 maps that the server loads when a game starts. If the host picks "Random", the server makes a new map at every game start (see [Random map](#랜덤-맵--random-map)).

## 파일 형식 / File format

- `tiles[y][x]`: 칸 1바이트(상위 4비트 = 종류, 하위 4비트 = 값). JSON이라 10진수로 적음.  
  One byte per tile (upper 4 bits = type, lower 4 bits = value), written in decimal because JSON has no binary literals.
- `goal`: 골인 지점 좌표. 같은 칸의 `tiles` 값도 골 타일(64)로 넣어 둠.  
  Goal position. The same cell in `tiles` also holds the goal tile (64).
- `spawns`: 플레이어 1~4 시작 좌표.  
  Start positions of players 1-4.
- `movableBlocks`: 움직이는 블록 시작 좌표. 칸 값이 아니라 `GameRoom`에서 따로 관리함(`tiles`의 해당 칸은 0).  
  Start positions of movable blocks. They are kept separately in `GameRoom`, not in `tiles` (the tile there is 0).
- `name`: 앱 대기실 맵 선택에 그대로 보이는 이름이라 영어로 씀.  
  Name shown in the app's map picker, so it is in English.
- 왼쪽 위가 (0,0). x는 오른쪽, y는 아래쪽으로 증가함.  
  (0,0) is the top-left corner. x grows to the right, y grows downward.

## 칸 값 / Tile values

| 10진수 / Decimal | 2진수 / Binary | 의미 / Meaning | 미리보기 / Preview |
|---|---|---|---|
| 0 | 0000 0000 | 빈칸 / Empty | `.` |
| 16 | 0001 0000 | 작은 나무 / Small tree | `t` |
| 17 | 0001 0001 | 큰 나무 / Big tree | `T` |
| 18 | 0001 0010 | 작은 덤불 / Small bush | `b` |
| 19 | 0001 0011 | 큰 덤불 왼쪽 / Big bush, left half | `[` |
| 20 | 0001 0100 | 큰 덤불 오른쪽 / Big bush, right half | `]` |
| 34 | 0010 0010 | 부서지는 벽, 하위 4비트 = 내구도(임시로 2) / Breakable wall, lower 4 bits = durability (2 for now) | `X` |
| 48 | 0011 0000 | movable 블록(미사용, `movableBlocks`로 따로 관리) / Movable block (unused, kept in `movableBlocks`) | - |
| 64 | 0100 0000 | 골 타일 / Goal tile | `G` |

상위 4비트 0001은 모두 안 부서지는 벽이라 이동 판정은 같음. 예전 표의 일반 벽(16)은 새 표에 없어서 작은 나무(16)로 둠.  
Every 0001 tile is an unbreakable wall, so they all block movement the same way. The old plain wall (16) is gone from the new table, so it is now a small tree (16).

미리보기 전용 문자: `1`~`4` 시작 위치, `M` 움직이는 블록. 아래 미리보기의 `#`는 작은 나무(16)임.  
Preview-only symbols: `1`-`4` start positions, `M` movable block. `#` in the previews below is a small tree (16).

## 맵 목록 / Maps

최소 이동 횟수는 리코셰 규칙(벽·블록·맵 끝에 부딪힐 때까지 미끄러짐)으로 계산함. 다른 플레이어와 블록은 안 움직인다고 가정함. 세 맵 모두 180도 회전 대칭이라 네 명의 거리 차이가 1 이하임.  
Minimum moves are computed with Ricochet-style sliding (a player slides until it hits a wall, a block, or the map edge), assuming other players and blocks do not move. All three maps are 180° rotationally symmetric, so the four players' distances differ by at most 1.

### map-01: 연습 맵 / Practice

최소 이동 / Min moves: P1 5, P2 5, P3 6, P4 6 · 움직이는 블록 / Movable blocks: 4

```
1 . . . . . . . . . . . . X . 2
. . . . . . . T . . . . . . . .
. [ ] . T M . # . . . . . . . .
. . . . . . . . . . . . X . X .
. . . . . . . b . . . . [ ] . .
. . . . M . . . . . . . . . . .
. . . . . b G . . . . . . b . .
. . . . [ ] . # # . X . . # . .
. . # . . X . # # . [ ] . . . .
. . b . . . . . . . b . . . . .
. . . . . . . . . . . M . . . .
. . [ ] . . . . b . . . . . . .
. X . X . . . . . . . . . . . .
. . . . . . . . # . M T . [ ] .
. . . . . . . . T . . . . . . .
3 . X . . . . . . . . . . . . 4
```

### map-02: 부서지는 벽 맵 / Breakable Walls

최소 이동 / Min moves: P1 6, P2 6, P3 6, P4 6 · 움직이는 블록 / Movable blocks: 4

```
1 . . . . . . . . . # b . . . 2
. . . . . . . . . . . # . . . .
b . M . . . . . . . . t . . . b
t . . . . . b X . . . . . . . .
. . . . . . . . . . . . . . . .
. X . . . . . . . . # . # M . .
. . . X . . . . G . X . . . . .
. . . . . . . # # . . . . . . .
. . . . . . . # # . . . . . . .
. . . . . X . . . . . . X . . .
. . M # . # . . . . . . . . X .
. . . . . . . . . . . . . . . .
. . . . . . . . X b . . . . . t
b . . . t . . . . . . . . M . b
. . . . # . . . . . . . . . . .
3 . . . b # . . . . . . . . . 4
```

### map-03: 숲 맵 / Forest

최소 이동 / Min moves: P1 5, P2 6, P3 5, P4 6 · 움직이는 블록 / Movable blocks: 4

```
1 . . . . . . . . . . . . . . 2
. . . . . . . T . . . . . . . .
. . . . . . . . . . . . . t . .
. . . . . . . . . M . . . # . .
. . # . T M [ ] . b . . # . . .
. # . . . . . . t . . . . . . b
. # . . . . . G . . . . . . . #
. . . . . . . # # . # . . . . .
. . . . . # . # # . . . . . . .
# . . . . . . . . . . . . . # .
b . . . . . . t . . . . . . # .
. . . # . . b . [ ] M T . # . .
. . # . . . M . . . . . . . . .
. . t . . . . . . . . . . . . .
. . . . . . . . T . . . . . . .
3 . . . . . . . . . . . . . . 4
```

## 랜덤 맵 / Random map

`MapGenerator`(`domain/map/service`)가 만듦. mapId는 `random`, 이름은 `Random`이고 `GET /api/maps` 목록 맨 끝에 있음. 대기실에선 빈 맵으로 보이고, 실제 맵은 게임 시작 때 만들어짐. 다시하기를 누르면 다시 빈 맵이 됨.  
Made by `MapGenerator` (`domain/map/service`). The mapId is `random`, the name is `Random`, and it is last in `GET /api/maps`. The waiting room shows an empty map; the real one is made when the game starts. Replay shows the empty map again.

만드는 순서 / How a map is made:

1. 시작 위치는 네 모서리. / Spawns are the four corners.
2. 장애물(나무·덤불·큰 덤불·얼음) 30~46칸을 맵 전체에 놓음. 절반쯤은 가운데(x, y 3~12)에 몰아서 골 근처에 멈출 칸을 늘림. 대칭 없음.  
   30-46 obstacle cells (trees, bushes, big bushes, ice) go anywhere on the map. About half go around the center (x, y 3-12) so there are more cells to stop on near the goal. No symmetry.
3. movable 블록 4개를 빈 칸에 놓음. / 4 movable blocks go on empty cells.
4. 골은 마지막에 정함. 가운데(x, y 5~10) 빈 칸 중 네 명 모두 최소 이동 5~8번, 서로 차이 1 이하인 칸을 고름. 골 칸은 미끄러질 때 지나가는 칸이라 골을 놓아도 이동 수는 안 바뀜.  
   The goal is picked last: an empty cell near the center (x, y 5-10) that every player reaches in 5-8 moves, at most 1 move apart. Slides pass over the goal tile, so placing it does not change the move counts.
5. 맞는 칸이 없으면 처음부터 다시 만듦. 1000번 안에 못 만들면 map-01을 씀(설정은 Random 유지).  
   If no cell fits, the map is made again. After 1000 failed tries map-01 is used (the setting stays Random).

최소 이동은 위 맵 목록과 같은 방식으로 계산함(다른 플레이어와 블록은 안 움직이고, 얼음은 안 부서진다고 가정).  
Minimum moves are computed the same way as for the maps above (other players and blocks do not move, ice does not break).

성능 / Performance: 시도 한 번 약 0.03ms, 성공률 약 1.5%라 맵 하나에 평균 약 67번(약 2ms), 99%가 300번 안에 나옴(맵 500개 측정). 서버 로그에 seed·시도 횟수·걸린 시간이 남음.  
About 0.03 ms per try and about 1.5% of tries fit, so a map takes about 67 tries (about 2 ms) on average and 99% need fewer than 300 (measured on 500 maps). The server log shows the seed, tries and time of each map.

예시 / Example (seed 1, 최소 이동 / min moves: P1 5, P2 5, P3 6, P4 6):

```
1 . . . . . . . . . T . . . . 2
. . . . . . . . . . . . . . . .
. . . . . . . . . . . . . X . .
. . . . M t b . . [ ] t . . . .
. . . . t . M . X . . . . . . .
. . . . . t . . . X . . . . . .
. . . . . M . T G . . . . . . .
. . . . . . . . t T X . t . . .
. . . X . [ ] . . . . . . . . .
. . . . . . . X . . . . [ ] . .
. . . . . . . . . . . t [ ] . .
. . . . . . . . . . . . t . . .
. . . X . . . T t . . X . . . .
. . . . . . . [ ] . . . . . . .
. . T . . . . . . . . . . . M .
3 . . . . X . . . . . . . . t 4
```
