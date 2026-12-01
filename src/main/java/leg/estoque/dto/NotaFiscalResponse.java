package leg.estoque.dto;

import java.math.BigDecimal;

public record NotaFiscalResponse(
        Long id,
        Long pedido_id,
        BigDecimal valor
) {
}
