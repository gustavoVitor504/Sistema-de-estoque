package leg.estoque.controller;

import leg.estoque.dto.PedidoRequest;
import leg.estoque.dto.PedidoResponse;
import leg.estoque.service.PedidoService;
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
    public List<PedidoResponse> listar(){
        return pedidoService.listar();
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
