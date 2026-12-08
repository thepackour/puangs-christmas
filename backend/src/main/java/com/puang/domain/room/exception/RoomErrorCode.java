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
    NOT_ROOM_MEMBER(HttpStatus.FORBIDDEN, "ROOM403", "You are not a player in this room.");
    
    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
