package leg.estoque.repository;

import jakarta.persistence.criteria.Predicate;
import leg.estoque.model.Produto;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class ProdutoSpecs {

    public static Specification<Produto> comFiltros(String nome, BigDecimal precoMin,
                                                    BigDecimal precoMax, Boolean emEstoque) {
        return (root, query, cb) -> {
            List<Predicate> filtros = new ArrayList<>();

            if (nome != null && !nome.isBlank()) {
                filtros.add(cb.like(cb.lower(root.get("nome")), "%" + nome.toLowerCase() + "%"));
            }
            if (precoMin != null) {
                filtros.add(cb.greaterThanOrEqualTo(root.get("preco"), precoMin));
            }
            if (precoMax != null) {
                filtros.add(cb.lessThanOrEqualTo(root.get("preco"), precoMax));
            }
            if (Boolean.TRUE.equals(emEstoque)) {
                filtros.add(cb.greaterThan(root.get("estoque"), 0));
            }

            return cb.and(filtros.toArray(new Predicate[0]));
        };
    }
}