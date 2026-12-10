package com.puang.domain.room.repository;

import com.puang.domain.room.model.GameRoom;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class RoomRepository {

    private final Map<String, GameRoom> rooms = new ConcurrentHashMap<>();

    public Optional<GameRoom> findByCode(String code) {
        return Optional.ofNullable(rooms.get(code));
    }

    public boolean save(GameRoom room) {
        return rooms.putIfAbsent(room.getCode(), room) == null;
    }

    public void deleteByCode(String code) {
        rooms.remove(code);
    }

    public boolean existsByCode(String code) {
        return rooms.containsKey(code);
    }

}
