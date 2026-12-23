package leg.estoque.dto;

import java.util.List;

public record Financeiro(
        double faturamento,
        long notas,
        double ticketMedio,
        List<MaisVendido> maisVendidos
) {
}
