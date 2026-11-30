package leg.estoque.dto;

import java.math.BigDecimal;

public record PedidoResponse(
        Long id,
        BigDecimal valor
) {
}
