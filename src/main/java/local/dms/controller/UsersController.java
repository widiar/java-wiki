package local.dms.controller;

import local.dms.domain.dto.EditUser;
import local.dms.domain.dto.UserAccount;
import local.dms.service.UsersService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public record UsersController(UsersService service) {
    @GetMapping
    public List<UserAccount> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void create(@RequestBody EditUser e) {
        service.create(e);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable long id, @RequestBody EditUser e) {
        service.update(id, e);
    }
}
