package leg.estoque.controller;

import leg.estoque.model.Produto;
import leg.estoque.service.ProdutoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ProdutoController {

    private final ProdutoService produtoService;

    public ProdutoController(ProdutoService produtoService){
        this.produtoService = produtoService;
    }

    @PostMapping("/produtos")
    public String salvar(@RequestBody Produto produto){
        produtoService.salvar(produto);
        return "Produto salvo com sucesso";
    }

    @GetMapping("/produtos")
    public List<Produto> listar(){
        return produtoService.listar();
    }

    @GetMapping("/produtos/{id}")
    public Produto listarPorId(@PathVariable Long id) {
        return produtoService.listarPorId(id);
    }

    @DeleteMapping("/produtos/{id}")
    public String excluirPorId(@PathVariable Long id){
        produtoService.excluir(id);
        return "Produto deletado com sucesso";
    }
}
