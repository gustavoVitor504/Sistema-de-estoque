package leg.estoque.dto;

public record UserRequest(
        String email,
        String usuario,
        String password
) {
}
