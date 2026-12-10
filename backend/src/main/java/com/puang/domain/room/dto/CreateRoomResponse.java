package com.puang.domain.room.dto;

/**
 * Result of creating a room.
 *
 * @param code room code used to join and to subscribe to events
 */
public record CreateRoomResponse(String code) {}
