package leg.estoque.controller;

import leg.estoque.dto.DeletarUser;
import leg.estoque.dto.TrocarSenhaUser;
import leg.estoque.dto.UserRequest;
import leg.estoque.dto.UserResponse;
import leg.estoque.service.UserService;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<String> TrocarSenha(@RequestBody TrocarSenhaUser user){
        return userService.trocarSenha(user);
    }

    @DeleteMapping("/users")
    public ResponseEntity<String> DeletarUser(@RequestBody DeletarUser user){
        return userService.deletar(user.email(),user.password());
    }
}
