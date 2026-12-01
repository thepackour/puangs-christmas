# 임시 맵 데이터 / Temporary map data

게임 시작 시 서버가 불러오는 16×16 고정 맵. 랜덤 생성 없이 미리 만든 맵만 사용함.  
Fixed 16×16 maps that the server loads when a game starts. Maps are pre-made, not randomly generated.

## 파일 형식 / File format

- `tiles[y][x]`: 칸 1바이트(상위 4비트 = 종류, 하위 4비트 = 값). JSON이라 10진수로 적음.  
  One byte per tile (upper 4 bits = type, lower 4 bits = value), written in decimal because JSON has no binary literals.
- `goal`: 골인 지점 좌표. 칸 값에는 넣지 않음(해당 칸은 빈칸 0).  
  Goal position. It is not stored in `tiles` (the tile there is empty, 0).
- `spawns`: 플레이어 1~4 시작 좌표.  
  Start positions of players 1-4.
- `movableBlocks`: 움직이는 블록 시작 좌표. 칸 값이 아니라 `GameRoom`에서 따로 관리함(`tiles`의 해당 칸은 0).  
  Start positions of movable blocks. They are kept separately in `GameRoom`, not in `tiles` (the tile there is 0).
- 왼쪽 위가 (0,0). x는 오른쪽, y는 아래쪽으로 증가함.  
  (0,0) is the top-left corner. x grows to the right, y grows downward.

## 칸 값 / Tile values

| 10진수 / Decimal | 2진수 / Binary | 의미 / Meaning | 미리보기 / Preview |
|---|---|---|---|
| 0 | 0000 0000 | 빈칸 / Empty | `.` |
| 16 | 0001 0000 | 일반 벽 / Wall | `#` |
| 17 | 0001 0001 | 작은 나무 / Small tree | `t` |
| 18 | 0001 0010 | 큰 나무 / Big tree | `T` |
| 19 | 0001 0011 | 작은 덤불 / Small bush | `b` |
| 20 | 0001 0100 | 큰 덤불 왼쪽 / Big bush, left half | `[` |
| 21 | 0001 0101 | 큰 덤불 오른쪽 / Big bush, right half | `]` |
| 34 | 0010 0010 | 부서지는 벽, 하위 4비트 = 내구도(임시로 2) / Breakable wall, lower 4 bits = durability (2 for now) | `X` |

미리보기 전용 문자: `G` 골인, `1`~`4` 시작 위치, `M` 움직이는 블록  
Preview-only symbols: `G` goal, `1`-`4` start positions, `M` movable block.

## 맵 목록 / Maps

최소 이동 횟수는 리코셰 규칙(벽·블록·맵 끝에 부딪힐 때까지 미끄러짐)으로 계산함. 다른 플레이어와 블록은 안 움직인다고 가정함. 세 맵 모두 180도 회전 대칭이라 네 명의 거리 차이가 1 이하임.  
Minimum moves are computed with Ricochet-style sliding (a player slides until it hits a wall, a block, or the map edge), assuming other players and blocks do not move. All three maps are 180° rotationally symmetric, so the four players' distances differ by at most 1.

### map-01: 연습 맵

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

### map-02: 부서지는 벽 맵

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

### map-03: 숲 맵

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
