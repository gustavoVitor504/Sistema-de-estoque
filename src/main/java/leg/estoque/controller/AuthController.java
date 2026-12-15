package leg.estoque.controller;

import jakarta.servlet.http.HttpServletRequest;
import leg.estoque.dto.LoginRequest;
import leg.estoque.dto.TokenResponse;
import leg.estoque.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@RequestBody LoginRequest request, HttpServletRequest http) {
        // getRemoteAddr(), e não o header X-Forwarded-For lido à mão: o header é
        // forjável e deixaria o atacante trocar de "IP" a cada tentativa.
        return ResponseEntity.ok(authService.login(request, http.getRemoteAddr()));
    }
}