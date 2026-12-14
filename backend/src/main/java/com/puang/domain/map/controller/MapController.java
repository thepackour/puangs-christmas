package com.puang.domain.map.controller;

import com.puang.domain.map.dto.MapResponse;
import com.puang.domain.map.repository.MapRepository;
import com.puang.domain.map.service.MapGenerator;
import com.puang.global.response.ApiResponse;
import com.puang.global.response.code.GeneralSuccessCode;
import java.util.List;
import java.util.stream.Stream;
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
     * Lists the maps the host can pick in the waiting room: the premade maps, then "Random".
     * "Random" comes with empty tiles because its map is only made when the game starts.
     */
    @GetMapping
    public ApiResponse<List<MapResponse>> getMaps() {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK,
                Stream.concat(mapRepository.findAll().stream(), Stream.of(MapGenerator.placeholder()))
                        .map(MapResponse::from)
                        .toList());
    }
}
