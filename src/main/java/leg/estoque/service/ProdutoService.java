package leg.estoque.service;

import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.Produto;
import leg.estoque.repository.ProdutoRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProdutoService {

    private final ProdutoRepository produtoRepository;

    public ProdutoService(ProdutoRepository produtoRepository){
        this.produtoRepository = produtoRepository;
    }

    public List<Produto> listar(){
        return produtoRepository.findAll();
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
