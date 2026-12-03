package leg.estoque.controller;

import leg.estoque.dto.NotaFiscalResponse;
import leg.estoque.service.NotaService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class NotaController {

    private final NotaService notaService;

    public NotaController(NotaService notaService){
        this.notaService = notaService;
    }

    @PostMapping("/notas_fiscais/{pedidoId}")
    public ResponseEntity<NotaFiscalResponse> emitir(@PathVariable Long pedidoId){
        return ResponseEntity.status(HttpStatus.CREATED).body(notaService.emitir(pedidoId));
    }

    @GetMapping("/notas_fiscais")
    public PagedModel<NotaFiscalResponse> listar(@RequestParam(defaultValue = "0") int page , @RequestParam(defaultValue = "10") int size){
        Pageable pageable = PageRequest.of(page , size);
        return new PagedModel<>(notaService.listar(pageable));
    }

    @GetMapping("/notas_fiscais/{id}")
    public ResponseEntity<NotaFiscalResponse> buscarPorId(@PathVariable Long id){
        return ResponseEntity.status(HttpStatus.OK).body(notaService.buscarPorId(id));
    }
}
