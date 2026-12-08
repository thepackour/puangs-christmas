package com.puang.domain.room.controller;

import com.puang.domain.room.dto.RoomResponse;
import com.puang.domain.room.service.RoomService;
import com.puang.global.response.ApiResponse;
import com.puang.global.response.code.GeneralSuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;

    /**
     * Creates a room with a new room code.
     * TODO: load a premade map instead of a blank one, and add the creator as a player (join feature).
     */
    @PostMapping
    public ResponseEntity<ApiResponse<RoomResponse>> createRoom() {
        RoomResponse room = RoomResponse.from(roomService.createRoom());
        return ResponseEntity
                .status(GeneralSuccessCode.CREATED.getHttpStatus())
                .body(ApiResponse.onSuccess(GeneralSuccessCode.CREATED, room));
    }

    /**
     * Returns a room by its room code.
     */
    @GetMapping("/{code}")
    public ApiResponse<RoomResponse> getRoom(@PathVariable String code) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, RoomResponse.from(roomService.getRoom(code)));
    }

    /**
     * Deletes a room by its room code.
     * TODO: only allow the room owner once rooms have an owner.
     */
    @DeleteMapping("/{code}")
    public ApiResponse<Void> deleteRoom(@PathVariable String code) {
        roomService.deleteRoom(code);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, null);
    }
}
