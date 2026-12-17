package local.dms.service;

import local.dms.domain.dto.GraphPlayback;
import local.dms.repository.GraphRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@org.springframework.stereotype.Service
public record PublicGraphService(GraphRepository db) {

    public GraphPlayback read(long id) {
        return db.playback(id).stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
