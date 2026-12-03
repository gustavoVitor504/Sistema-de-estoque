package leg.estoque.controller;

import leg.estoque.dto.PedidoRequest;
import leg.estoque.dto.PedidoResponse;
import leg.estoque.service.PedidoService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PedidoController {


    private final PedidoService pedidoService;

    public PedidoController(PedidoService pedidoService){
        this.pedidoService = pedidoService;
    }

    @GetMapping("/pedidos")
    public PagedModel<PedidoResponse> listar(@RequestParam(defaultValue = "0") int page , @RequestParam(defaultValue = "10") int size){
        Pageable pageable = PageRequest.of(page , size);
        return new PagedModel<>(pedidoService.listar(pageable));
    }

    @GetMapping("/pedidos/{id}")
    public PedidoResponse buscarPorId(@PathVariable Long id){
        return pedidoService.buscarPorId(id);
    }

    @PostMapping("/pedidos")
    public ResponseEntity<PedidoResponse> criar(@RequestBody PedidoRequest itens){
        return pedidoService.criar(itens);
    }

    @DeleteMapping("/pedidos/{id}")
    public ResponseEntity<String> deletar(@PathVariable Long id) {
       return pedidoService.deletar(id);
    }
}
