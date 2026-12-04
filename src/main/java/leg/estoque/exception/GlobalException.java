package leg.estoque.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@SuppressWarnings("unused")
@RestControllerAdvice
public class GlobalException {
    @ExceptionHandler(NaoEncontrado.class)
    public ResponseEntity<ErroMensagem> NaoEncontrado(NaoEncontrado n){
        ErroMensagem erroMensagem = new ErroMensagem(HttpStatus.NOT_FOUND.value(), n.getMessage());
        return new ResponseEntity<>(erroMensagem , HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(EstoqueInsuficiente.class)
    public ResponseEntity<ErroMensagem> EstoqueInsuficiente(EstoqueInsuficiente e){
        ErroMensagem erroMensagem = new ErroMensagem(HttpStatus.BAD_REQUEST.value(), e.getMessage());
        return new ResponseEntity<>(erroMensagem , HttpStatus.BAD_REQUEST);
    }
    @ExceptionHandler(CampoDuplicado.class)
    public ResponseEntity<ErroMensagem> CampoDuplicado(CampoDuplicado c){
        ErroMensagem erroMensagem = new ErroMensagem(HttpStatus.CONFLICT.value() , c.getMessage());
        return new ResponseEntity<>(erroMensagem , HttpStatus.CONFLICT);
    }

    public record ErroMensagem (
            int status,
            String mensagem
    ){}
}
