package com.puang.domain.chunk.repository;

import com.puang.domain.chunk.entity.Chunk;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChunkRepository extends JpaRepository<Chunk, Long> {
    Optional<Chunk> findByCenterXAndCenterY(int centerX, int centerY);
}
