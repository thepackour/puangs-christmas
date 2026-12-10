package com.puang.domain.map.controller;

import com.puang.domain.map.dto.MapResponse;
import com.puang.domain.map.repository.MapRepository;
import com.puang.global.response.ApiResponse;
import com.puang.global.response.code.GeneralSuccessCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/maps")
@RequiredArgsConstructor
public class MapController {

    private final MapRepository mapRepository;

    /**
     * Lists the premade maps the host can pick in the waiting room.
     */
    @GetMapping
    public ApiResponse<List<MapResponse>> getMaps() {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK,
                mapRepository.findAll().stream().map(MapResponse::from).toList());
    }
}
