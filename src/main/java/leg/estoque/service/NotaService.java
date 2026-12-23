package leg.estoque.service;

import leg.estoque.dto.NotaFiscalResponse;
import leg.estoque.exception.CampoDuplicado;
import leg.estoque.exception.EstoqueInsuficiente;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.ItemNota;
import leg.estoque.model.NotaFiscal;
import leg.estoque.model.Pedido;
import leg.estoque.model.Produto;
import leg.estoque.repository.NotaRepository;
import leg.estoque.repository.PedidoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotaService {

    private final NotaRepository notaRepository;
    private final PedidoRepository pedidoRepository;

    public NotaService(NotaRepository notaRepository , PedidoRepository pedidoRepository){
        this.notaRepository = notaRepository;
        this.pedidoRepository = pedidoRepository;
    }

    @Transactional
    public NotaFiscalResponse emitir(Long pedidoId){
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(()->  new NaoEncontrado("Pedido não encontrado"));

        if(notaRepository.existsByPedidoId(pedidoId)){
            throw new CampoDuplicado("Pedido já possui nota fiscal");
        }

        for(ItemNota item : pedido.getItens()){
            Produto produto = item.getProduto();

            if( produto.getEstoque() < item.getQuantidade()){
                throw new EstoqueInsuficiente("Estoque insuficiente: " + produto.getNome());
            }
            produto.setEstoque(produto.getEstoque() - item.getQuantidade());
        }

        NotaFiscal nota = new NotaFiscal();
        nota.setPedido(pedido);
        nota.setValor(pedido.getValor());
        notaRepository.save(nota);

        return new NotaFiscalResponse(nota.getId() , nota.getPedido().getId() , nota.getValor(), nota.getData());
    }

    public Page<NotaFiscalResponse> listar(Pageable pageable) {
        return notaRepository.findAll(pageable)
                .map(n -> new NotaFiscalResponse(n.getId(), n.getPedido().getId() , n.getValor(), n.getData()));
    }

    public NotaFiscalResponse buscarPorId(Long id){

        NotaFiscal nota = notaRepository.findById(id).orElseThrow( ()-> new NaoEncontrado("Nota fiscal não encontrada"));
        return new NotaFiscalResponse(nota.getId(),nota.getPedido().getId(), nota.getValor() , nota.getData());
    }
}
