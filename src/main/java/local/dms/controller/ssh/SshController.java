package local.dms.controller.ssh;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import local.dms.domain.dto.ssh.SaveSshSession;
import local.dms.domain.dto.ssh.SftpEntry;
import local.dms.domain.dto.ssh.SftpMove;
import local.dms.domain.dto.ssh.SshSession;
import local.dms.service.ssh.SshService;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/ssh")
public record SshController(SshService service) {
    @GetMapping("/sessions")
    public List<SshSession> sessions(Principal user) {
        return service.sessions(user.getName());
    }

    @PostMapping("/sessions")
    public UUID create(Principal user, @RequestBody SaveSshSession body) {
        return service.save(user.getName(), null, body);
    }

    @PutMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(Principal user, @PathVariable UUID id, @RequestBody SaveSshSession body) {
        service.save(user.getName(), id, body);
    }

    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(Principal user, @PathVariable UUID id) {
        service.remove(user.getName(), id);
    }

    @DeleteMapping("/host-keys")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forget(@RequestParam String host, @RequestParam int port) {
        service.forgetHostKey(host, port);
    }

    @GetMapping("/connections/{id}/files")
    public List<SftpEntry> files(Principal user, @PathVariable String id, @RequestParam String path) {
        return service.list(user.getName(), id, path);
    }

    @GetMapping("/connections/{id}/download")
    public void download(
            Principal user, @PathVariable String id, @RequestParam String path, HttpServletResponse res)
            throws IOException {
        String name = path.substring(path.lastIndexOf('/') + 1);
        res.setContentType("application/octet-stream");
        res.setHeader(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString());
        service.download(user.getName(), id, path, res.getOutputStream());
    }

    // Raw body instead of multipart: streams to SFTP without the global 5 MB multipart limit.
    @PutMapping("/connections/{id}/file")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void upload(Principal user, @PathVariable String id, @RequestParam String path, HttpServletRequest req)
            throws IOException {
        if (req.getContentLengthLong() > SshService.UPLOAD_LIMIT)
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE);
        service.upload(user.getName(), id, path, req.getContentLengthLong(), req.getInputStream());
    }

    @PostMapping("/connections/{id}/mkdir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void mkdir(Principal user, @PathVariable String id, @RequestBody Map<String, String> body) {
        service.mkdir(user.getName(), id, body.get("path"));
    }

    @PostMapping("/connections/{id}/copy")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void copy(Principal user, @PathVariable String id, @RequestBody SftpMove body) {
        service.copy(user.getName(), id, body.from(), body.to());
    }

    @PostMapping("/connections/{id}/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal user, @PathVariable String id, @RequestBody Map<String, String> body) {
        service.delete(user.getName(), id, body.get("path"));
    }

    @PostMapping("/connections/{id}/move")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void move(Principal user, @PathVariable String id, @RequestBody SftpMove body) {
        service.move(user.getName(), id, body.from(), body.to());
    }
}
