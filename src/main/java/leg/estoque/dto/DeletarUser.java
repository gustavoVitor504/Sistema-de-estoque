package leg.estoque.dto;

public record DeletarUser (
        String email,
        String password
){
    @Override
    public String email() {
        return email;
    }

    @Override
    public String password() {
        return password;
    }
}
