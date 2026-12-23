package leg.estoque.dto;

public record MaisVendido(
        Long produtoId,
        String codigoProduto,
        String nome,
        long quantidade,
        double total
) {
}
