package leg.estoque.service;

import leg.estoque.dto.ItemRequest;
import leg.estoque.dto.PedidoRequest;
import leg.estoque.dto.PedidoResponse;
import leg.estoque.exception.EstoqueInsuficiente;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.ItemNota;
import leg.estoque.model.Pedido;
import leg.estoque.model.Produto;
import leg.estoque.repository.PedidoRepository;
import leg.estoque.repository.ProdutoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class PedidoService {

    private final PedidoRepository pedidoRepository;

    private final ProdutoRepository produtoRepository;

    public PedidoService(PedidoRepository pedidoRepository , ProdutoRepository produtoRepository){
        this.pedidoRepository = pedidoRepository;
        this.produtoRepository = produtoRepository;
    }

    @Transactional
    public ResponseEntity<PedidoResponse> criar(PedidoRequest itens){
        Pedido ped = new Pedido();
        BigDecimal total = BigDecimal.ZERO;

        for(ItemRequest req: itens.itens()) {
            Produto produto = produtoRepository.findById(req.produtoId())
                    .orElseThrow( () -> new NaoEncontrado("Produto não encontrado"));

            if(produto.getEstoque() < req.quantidade()){
                throw new EstoqueInsuficiente("Estoque insuficiente: " + produto.getNome());
            }

            ItemNota item = new ItemNota();
            item.setProduto(produto);
            item.setQuantidade(req.quantidade());
            item.setPrecoUnitario(produto.getPreco());
            total = total.add(
                    produto.getPreco().multiply(BigDecimal.valueOf(req.quantidade()))
            );

            ped.adicionarItem(item);
        }

        ped.setValor(total);
        pedidoRepository.save(ped);
        return ResponseEntity.status(HttpStatus.CREATED).body(new PedidoResponse(ped.getId() , ped.getValor()));
    }

    public PedidoResponse buscarPorId(Long id) {
        Pedido ped = pedidoRepository.findById(id).orElseThrow(()-> new NaoEncontrado("Pedido não encontrado!"));
        return new PedidoResponse(ped.getId(),ped.getValor());
    }

    public Page<PedidoResponse> listar(Pageable pageable) {
        return pedidoRepository.findAll(pageable)
                .map(p -> new PedidoResponse(p.getId() , p.getValor()));
    }

    public ResponseEntity<String> deletar(Long id) {
        if(pedidoRepository.findById(id).isPresent()){
            pedidoRepository.delete(pedidoRepository.findById(id).get());
            return ResponseEntity.status(HttpStatus.OK).body("Pedido deletado com sucesso");
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Pedido não encontrado!");
    }
}
