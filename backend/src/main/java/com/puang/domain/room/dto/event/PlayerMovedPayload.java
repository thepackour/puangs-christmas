package com.puang.domain.room.dto.event;

/**
 * Payload of PLAYER_MOVED.
 *
 * @param hitWall the breakable wall the player ran into, with its new tile value; null if none
 */
public record PlayerMovedPayload(Long userId, Position from, Position to, TileChange hitWall) {

    public PlayerMovedPayload(Long userId, Position from, Position to) {
        this(userId, from, to, null);
    }
}
