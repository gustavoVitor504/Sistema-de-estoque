package leg.estoque.dto;

public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {
}