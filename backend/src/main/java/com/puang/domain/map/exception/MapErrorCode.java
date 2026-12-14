package com.puang.domain.map.exception;

import com.puang.global.response.code.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum MapErrorCode implements BaseErrorCode {

    MAP_NOT_FOUND(HttpStatus.BAD_REQUEST, "MAP400", "No map with this id.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
