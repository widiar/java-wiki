package local.dms.service.graph;

import local.dms.domain.dto.graph.GraphPlayback;
import local.dms.repository.graph.GraphRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Guest read access to graphs; only graphs embedded in a live PUBLIC page are returned. */
@org.springframework.stereotype.Service
public record PublicGraphService(GraphRepository db) {

    public GraphPlayback read(long id) {
        return db.playback(id).stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
