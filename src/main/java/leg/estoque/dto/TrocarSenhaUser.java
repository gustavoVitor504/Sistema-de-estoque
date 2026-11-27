package leg.estoque.dto;

public record TrocarSenhaUser(
        String email,
        String senhaAntiga,
        String senhaNova
) {
    @Override
    public String email() {
        return email;
    }

    @Override
    public String senhaAntiga() {
        return senhaAntiga;
    }

    @Override
    public String senhaNova() {
        return senhaNova;
    }
}
