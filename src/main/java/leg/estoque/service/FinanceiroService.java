package leg.estoque.service;

import leg.estoque.dto.Financeiro;
import leg.estoque.dto.MaisVendido;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.Produto;
import leg.estoque.repository.NotaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;

@Service
public class FinanceiroService {

    private final NotaRepository notaRepository;

    public FinanceiroService(NotaRepository notaRepository){
        this.notaRepository = notaRepository;
    }

    @Transactional(readOnly = true)
    public Financeiro financeiro(LocalDate inicio, LocalDate fim) {
        var notas = notaRepository.findByDataBetween(inicio.atStartOfDay(), fim.atTime(LocalTime.MAX));
        if (notas == null){
            throw new NaoEncontrado("Nenhuma nota encontrada");
        }
        double total = notas.stream().mapToDouble(n -> n.getValor().doubleValue()).sum();

        Map<Long, double[]> acc = new HashMap<>();   // [quantidade, total]
        Map<Long, Produto> produtos = new HashMap<>();
        for (var n : notas) {
            for (var i : n.getPedido().getItens()) {
                var p = i.getProduto();
                produtos.putIfAbsent(p.getId(), p);
                var a = acc.computeIfAbsent(p.getId(), k -> new double[2]);
                a[0] += i.getQuantidade();
                a[1] += i.getQuantidade() * i.getPrecoUnitario().doubleValue();
            }
        }
        var top = acc.entrySet().stream()
                .sorted((x, y) -> Double.compare(y.getValue()[0], x.getValue()[0]))
                .limit(10)
                .map(e -> {
                    var p = produtos.get(e.getKey());
                    return new MaisVendido(p.getId(), p.getCodigoProduto(), p.getNome(), (long) e.getValue()[0], e.getValue()[1]);
                }).toList();

        return new Financeiro(total, notas.size(), notas.isEmpty() ? 0 : total / notas.size(), top);
    }
}
