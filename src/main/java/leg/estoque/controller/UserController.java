package leg.estoque.controller;

import leg.estoque.dto.DeletarUser;
import leg.estoque.dto.TrocarSenhaUser;
import leg.estoque.dto.UserRequest;
import leg.estoque.dto.UserResponse;
import leg.estoque.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService){
        this.userService = userService;
    }

    @PostMapping("/users")
    public ResponseEntity<String> Criar(@RequestBody UserRequest user){
        return userService.criar(user);
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<UserResponse> BuscarPorId(@PathVariable Long id){
        return userService.buscarPorId(id);
    }

    @PutMapping("/users")
    public ResponseEntity<String> TrocarSenha(@AuthenticationPrincipal Jwt jwt, @RequestBody TrocarSenhaUser request){
        return userService.trocarSenha(jwt.getSubject(), request);
    }

    @DeleteMapping("/users")
    public ResponseEntity<String> DeletarUser(@AuthenticationPrincipal Jwt jwt, @RequestBody DeletarUser request){
        return userService.deletar(jwt.getSubject(), request.password());
    }
}
