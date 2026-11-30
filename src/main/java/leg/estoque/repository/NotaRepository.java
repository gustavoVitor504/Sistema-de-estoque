package leg.estoque.repository;

import leg.estoque.model.NotaFiscal;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotaRepository extends JpaRepository<NotaFiscal,Long> {
    boolean existsByPedidoId(Long pedidoId);
}
