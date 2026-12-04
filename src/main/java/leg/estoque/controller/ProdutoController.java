package leg.estoque.controller;

import leg.estoque.model.Produto;
import leg.estoque.service.ProdutoService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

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
    public PagedModel<Produto> listar(
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) BigDecimal precoMin,
            @RequestParam(required = false) BigDecimal precoMax,
            @RequestParam(required = false) Boolean emEstoque,
            @RequestParam(defaultValue = "0") int page ,
            @RequestParam(defaultValue = "10") int size){
        Pageable pageable = PageRequest.of(page , size);
        return new PagedModel<>(produtoService.listar(nome, precoMin, precoMax, emEstoque, pageable));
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
