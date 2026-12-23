package leg.estoque.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record NotaFiscalResponse(
        Long id,
        Long pedido_id,
        BigDecimal valor,
        LocalDateTime data
) {
}
