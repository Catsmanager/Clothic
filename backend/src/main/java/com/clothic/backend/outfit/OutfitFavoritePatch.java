package com.clothic.backend.outfit;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** 즐겨찾기 변경은 {"isFavorite": true|false} 한 필드만 받는다. */
public record OutfitFavoritePatch(boolean isFavorite) {
    public static OutfitFavoritePatch fromJson(Map<String, Object> body) {
        if (body == null || body.size() != 1 || !(body.get("isFavorite") instanceof Boolean value)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "only an isFavorite boolean is accepted");
        }
        return new OutfitFavoritePatch(value);
    }
}
