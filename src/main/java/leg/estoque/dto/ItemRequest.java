package leg.estoque.dto;

public record ItemRequest(
        Long produtoId,
        int quantidade
) {
    @Override
    public Long produtoId() {
        return produtoId;
    }

    @Override
    public int quantidade() {
        return quantidade;
    }
}
