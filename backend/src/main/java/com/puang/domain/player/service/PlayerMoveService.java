package com.puang.domain.player.service;

import com.puang.domain.chunk.entity.Chunk;
import com.puang.domain.chunk.repository.ChunkRepository;
import com.puang.domain.player.dto.MoveRequest;
import com.puang.domain.player.dto.MoveRequest.Direction;
import com.puang.domain.player.dto.MoveResponse;
import com.puang.domain.player.entity.Player;
import com.puang.domain.player.repository.PlayerRepository;
import com.puang.domain.room.dto.event.PlayerMovedPayload;
import com.puang.domain.room.dto.event.Position;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.service.RoomService;
import com.puang.global.sse.GameEvent;
import com.puang.global.sse.GameEventType;
import com.puang.global.sse.SseHub;
import com.puang.global.worker.WorldWorker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class PlayerMoveService {

    private static final int MAX_SLIDE_STEPS = 128;

    private final WorldWorker worldWorker;
    private final PlayerRepository playerRepository;
    private final ChunkRepository chunkRepository;
    private final RoomService roomService;
    private final SseHub sseHub;
    private final TransactionTemplate transactionTemplate;

    public MoveResponse move(Long userId, MoveRequest request) {
        try {
            return worldWorker.submit(() -> executeMove(userId, request)).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException re) {
                throw re;
            }
            throw new RuntimeException(e.getCause());
        }
    }

    private MoveResponse executeMove(Long userId, MoveRequest request) {
        GameRoom room = roomService.getRoom(request.roomCode());

        MoveResponse response = transactionTemplate.execute(status -> {
            Player player = playerRepository.findById(request.robotId())
                    .orElseThrow(() -> new IllegalArgumentException("Player not found."));

            if (player.getMoves() <= 0) {
                throw new IllegalStateException("No daily moves remaining.");
            }
            if (request.seq() != 0 && request.seq() <= player.getLastSeq()) {
                throw new IllegalStateException("Duplicate or outdated move sequence.");
            }

            int startX = player.getPosX();
            int startY = player.getPosY();
            int curX = startX;
            int curY = startY;
            Direction dir = request.direction();

            List<int[]> path = new ArrayList<>();
            Map<Long, Chunk> chunkCache = new HashMap<>();

            for (int step = 0; step < MAX_SLIDE_STEPS; step++) {
                int nextX = curX + dir.dx;
                int nextY = curY + dir.dy;

                byte tile = getTileAt(nextX, nextY, chunkCache);
                int tileType = (tile >> 4) & 0x0F;
                int tileMeta = tile & 0x0F;

                if (tileType == 0) {
                    curX = nextX;
                    curY = nextY;
                    path.add(new int[]{curX, curY});
                } else if (tileType == 3) {
                    curX = nextX;
                    curY = nextY;
                    path.add(new int[]{curX, curY});
                    break;
                } else if (tileType == 2) {
                    int remaining = tileMeta - 1;
                    byte updated = (remaining <= 0) ? 0 : (byte) ((2 << 4) | remaining);
                    setTileAt(nextX, nextY, updated, chunkCache);
                    break;
                } else if (tileType == 4) {
                    int beyondX = nextX + dir.dx;
                    int beyondY = nextY + dir.dy;
                    byte beyondTile = getTileAt(beyondX, beyondY, chunkCache);
                    if (((beyondTile >> 4) & 0x0F) == 0) {
                        setTileAt(beyondX, beyondY, tile, chunkCache);
                        setTileAt(nextX, nextY, (byte) 0, chunkCache);
                        curX = nextX;
                        curY = nextY;
                        path.add(new int[]{curX, curY});
                    }
                    break;
                } else {
                    break;
                }
            }

            long nextSeq = (request.seq() != 0) ? request.seq() : player.getLastSeq() + 1;
            player.moveTo(curX, curY, nextSeq);
            player.useMove();

            // Sync in-memory room player coordinates so future SNAPSHOT events stay accurate
            Long actorId = (userId != null) ? userId : player.getUserId();
            if (actorId != null && room.getPlayers().containsKey(actorId)) {
                room.addPlayer(new GameRoom.RoomPlayer(actorId, curX, curY));
            }

            return new MoveResponse(
                    player.getId(),
                    startX,
                    startY,
                    curX,
                    curY,
                    dir,
                    player.getMoves(),
                    nextSeq,
                    path
            );
        });

        // Broadcast PLAYER_MOVED via feat/#10's SseHub
        Long movedUserId = (userId != null) ? userId : response.playerId();
        PlayerMovedPayload payload = new PlayerMovedPayload(
                movedUserId,
                new Position(response.startX(), response.startY()),
                new Position(response.endX(), response.endY())
        );
        sseHub.sendToRoom(GameEvent.of(
                GameEventType.PLAYER_MOVED,
                room.getCode(),
                room.getRound(),
                payload
        ));

        return response;
    }

    private byte getTileAt(int worldX, int worldY, Map<Long, Chunk> chunkCache) {
        int chunkX = Math.floorDiv(worldX, Chunk.SIZE);
        int chunkY = Math.floorDiv(worldY, Chunk.SIZE);
        int localX = Math.floorMod(worldX, Chunk.SIZE);
        int localY = Math.floorMod(worldY, Chunk.SIZE);

        Chunk chunk = loadChunk(chunkX, chunkY, chunkCache);
        return (chunk == null) ? (byte) (1 << 4) : chunk.getTile(localX, localY);
    }

    private void setTileAt(int worldX, int worldY, byte value, Map<Long, Chunk> chunkCache) {
        int chunkX = Math.floorDiv(worldX, Chunk.SIZE);
        int chunkY = Math.floorDiv(worldY, Chunk.SIZE);
        int localX = Math.floorMod(worldX, Chunk.SIZE);
        int localY = Math.floorMod(worldY, Chunk.SIZE);

        Chunk chunk = loadChunk(chunkX, chunkY, chunkCache);
        if (chunk != null) {
            chunk.setTile(localX, localY, value);
        }
    }

    private Chunk loadChunk(int chunkX, int chunkY, Map<Long, Chunk> chunkCache) {
        long key = (((long) chunkX) << 32) | (chunkY & 0xFFFFFFFFL);
        if (chunkCache.containsKey(key)) {
            return chunkCache.get(key);
        }
        Chunk chunk = chunkRepository.findByCenterXAndCenterY(chunkX, chunkY).orElse(null);
        chunkCache.put(key, chunk);
        return chunk;
    }
}
