package leg.estoque.repository;

import leg.estoque.model.NotaFiscal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface NotaRepository extends JpaRepository<NotaFiscal,Long> {
    boolean existsByPedidoId(Long pedidoId);

    List<NotaFiscal> findByDataBetween(LocalDateTime inicio, LocalDateTime fim);
}
