package leg.estoque.service;

import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.Produto;
import leg.estoque.repository.ProdutoRepository;
import leg.estoque.repository.ProdutoSpecs;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class ProdutoService {

    private final ProdutoRepository produtoRepository;

    public ProdutoService(ProdutoRepository produtoRepository){
        this.produtoRepository = produtoRepository;
    }

    public Page<Produto> listar(String nome, BigDecimal precoMin, BigDecimal precoMax,
                                Boolean emEstoque, Pageable pageable){

        return produtoRepository.findAll(
                ProdutoSpecs.comFiltros(nome, precoMin, precoMax, emEstoque), pageable);
    }

    public Produto listarPorId(Long id){

        return produtoRepository.findById(id).orElseThrow(()-> new NaoEncontrado("Produto não encontrado!"));
    }

    public void salvar(Produto produto){
        produtoRepository.save(produto);
    }

    public void excluir(Long id) {
        produtoRepository.deleteById(id);
    }
}
