package com.clothic.backend.outfit;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OutfitFavoriteService {
    private final OutfitWriter writer;
    private final OutfitRepository repository;

    public OutfitFavoriteService(OutfitWriter writer, OutfitRepository repository) {
        this.writer = writer;
        this.repository = repository;
    }

    @Transactional
    public OutfitResponse update(UUID userId, UUID outfitId, OutfitFavoritePatch patch) {
        // 타인 기록과 없는 기록은 같은 404다. UPDATE 조건에 사용자 ID를 함께 둔다.
        if (writer.updateFavorite(userId, outfitId, patch.isFavorite()) != 1) throw notFound();
        return repository.findOwnedById(userId, outfitId).orElseThrow(OutfitFavoriteService::notFound);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "outfit not found");
    }
}
