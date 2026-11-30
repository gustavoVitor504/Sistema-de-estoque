package leg.estoque.dto;

import java.util.List;

public record PedidoRequest(
        List<ItemRequest> itens
) {
    @Override
    public List<ItemRequest> itens() {
        return itens;
    }
}
