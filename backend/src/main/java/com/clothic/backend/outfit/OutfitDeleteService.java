package com.clothic.backend.outfit;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OutfitDeleteService {
    private final OutfitWriter writer;

    public OutfitDeleteService(OutfitWriter writer) {
        this.writer = writer;
    }

    @Transactional
    public void delete(UUID userId, UUID outfitId) {
        // 타인 기록과 없는 기록은 같은 404다. DELETE 조건에 사용자 ID를 함께 둔다.
        int deleted = writer.deleteOwned(userId, outfitId);
        if (deleted == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "outfit not found");
        // 기본 키 조건이므로 2행 이상은 불가능하다. 발생하면 되돌린다.
        if (deleted != 1) throw new IllegalStateException("unexpected delete count");
    }
}
