package com.puang.domain.room.controller;

import com.puang.domain.room.dto.ReadyRequest;
import com.puang.domain.room.dto.RoomResponse;
import com.puang.domain.room.dto.RoomSettingsRequest;
import com.puang.domain.room.service.RoomService;
import com.puang.global.response.ApiResponse;
import com.puang.global.response.code.GeneralSuccessCode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;

    /**
     * Creates a room and puts the caller in it as the host.
     * The body is optional; missing settings use the defaults (4 players, 30 s rounds).
     */
    @PostMapping
    public ResponseEntity<ApiResponse<RoomResponse>> createRoom(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody(required = false) RoomSettingsRequest request
    ) {
        return ResponseEntity
                .status(GeneralSuccessCode.CREATED.getHttpStatus())
                .body(ApiResponse.onSuccess(GeneralSuccessCode.CREATED, roomService.createRoom(userId, request)));
    }

    /**
     * Returns a room by its room code.
     */
    @GetMapping("/{code}")
    public ApiResponse<RoomResponse> getRoom(@PathVariable String code) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, roomService.getRoomInfo(code));
    }

    /**
     * Joins a room with its code. Calling it again while in the room just returns the room.
     */
    @PostMapping("/{code}/join")
    public ApiResponse<RoomResponse> joinRoom(@PathVariable String code, @AuthenticationPrincipal Long userId) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, roomService.joinRoom(code, userId));
    }

    /**
     * Leaves a room. The room is deleted when the last player leaves.
     */
    @PostMapping("/{code}/leave")
    public ApiResponse<Void> leaveRoom(@PathVariable String code, @AuthenticationPrincipal Long userId) {
        roomService.leaveRoom(code, userId);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, null);
    }

    /**
     * Presses ({@code true}) or cancels ({@code false}) ready in the waiting room.
     */
    @PutMapping("/{code}/ready")
    public ApiResponse<Void> setReady(
            @PathVariable String code,
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody ReadyRequest request
    ) {
        roomService.setReady(code, userId, request.ready());
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, null);
    }

    /**
     * Changes room settings. Host only, before the game starts.
     */
    @PatchMapping("/{code}/settings")
    public ApiResponse<RoomResponse> updateSettings(
            @PathVariable String code,
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody RoomSettingsRequest request
    ) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, roomService.updateSettings(code, userId, request));
    }

    /**
     * Starts the game. Host only, once every other player is ready.
     */
    @PostMapping("/{code}/start")
    public ApiResponse<Void> startGame(@PathVariable String code, @AuthenticationPrincipal Long userId) {
        roomService.startGame(code, userId);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, null);
    }

    /**
     * Replay after a game: takes the room back to the waiting room.
     * The first player to call it resets the room; calling it again returns the waiting room.
     */
    @PostMapping("/{code}/replay")
    public ApiResponse<RoomResponse> replay(@PathVariable String code, @AuthenticationPrincipal Long userId) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, roomService.replay(code, userId));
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
