package com.puang.domain.room.exception;

import com.puang.global.response.code.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum RoomErrorCode implements BaseErrorCode {

    ROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "ROOM404", "Game room not found."),
    ROOM_CODE_GENERATION_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "ROOM500", "Failed to generate a unique room code."),
    NOT_ROOM_MEMBER(HttpStatus.FORBIDDEN, "ROOM403", "You are not a player in this room."),
    NOT_ROOM_HOST(HttpStatus.FORBIDDEN, "ROOM4031", "Only the host can do this."),
    ROOM_FULL(HttpStatus.CONFLICT, "ROOM4091", "The room is full."),
    GAME_ALREADY_STARTED(HttpStatus.CONFLICT, "ROOM4092", "The game has already started."),
    PLAYERS_NOT_READY(HttpStatus.CONFLICT, "ROOM4093", "Not every player is ready."),
    NOT_ENOUGH_PLAYERS(HttpStatus.CONFLICT, "ROOM4094", "Not enough players to start."),
    GAME_NOT_PLAYING(HttpStatus.CONFLICT, "ROOM4095", "The game is not in progress."),
    THINKING_TIME(HttpStatus.CONFLICT, "ROOM4096", "Wait until the thinking time is over."),
    ALREADY_ACTED(HttpStatus.CONFLICT, "ROOM4097", "You already acted this round."),
    NO_BLOCK_MOVES_LEFT(HttpStatus.CONFLICT, "ROOM4098", "You have no block moves left."),
    CANNOT_MOVE(HttpStatus.CONFLICT, "ROOM4099", "Can't move that way. Something is right in front."),
    GAME_NOT_ENDED(HttpStatus.CONFLICT, "ROOM40910", "The game is still in progress."),
    ALREADY_FINISHED(HttpStatus.CONFLICT, "ROOM40911", "You already reached the goal."),
    BLOCK_NOT_FOUND(HttpStatus.NOT_FOUND, "ROOM4041", "Movable block not found."),
    MAX_PLAYERS_BELOW_CURRENT(HttpStatus.BAD_REQUEST, "ROOM400", "Max players can't be lower than the current number of players.");
    
    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
