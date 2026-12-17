package leg.estoque.dto;

public record LoginRequest(
        String email,
        String password
) {
}