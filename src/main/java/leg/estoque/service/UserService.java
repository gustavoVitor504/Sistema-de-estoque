package leg.estoque.service;

import leg.estoque.dto.TrocarSenhaUser;
import leg.estoque.exception.CampoDuplicado;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.User;
import leg.estoque.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService( UserRepository userRepository){
        this.userRepository = userRepository;
    }

    public ResponseEntity<String> criar(User user){
        if(userRepository.findByEmail(user.getEmail()) != null){
            throw new CampoDuplicado("Email duplicado!");
        }
        if(userRepository.existsByUsuario(user.getUsuario())){
            throw new CampoDuplicado("Usuário existente!");
        }
        userRepository.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body("Usuário criado com sucesso");
    }

    public ResponseEntity<User> buscarPorId(Long id){
        return ResponseEntity.status(HttpStatus.OK).body(userRepository.findById(id).
                orElseThrow(()-> new NaoEncontrado("Usuário não encontrado!")));
    }

    public ResponseEntity<String> trocarSenha(TrocarSenhaUser user){
        User verificacao = userRepository.findByEmail(user.email());

        if(verificacao.getEmail() == null){
            throw new NaoEncontrado("Usuário com esse email não encontrado!");
        }

        if(Objects.equals(verificacao.getEmail(), user.email()) && Objects.equals(verificacao.getPassword(), user.senhaAntiga())){
            userRepository.TrocarSenha(user.email(), user.senhaNova());
            return ResponseEntity.status(HttpStatus.OK).body("Usuário alterado");
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Usuário não encontrado ou credenciais incorretas");
    }

    public ResponseEntity<String> deletar(String email , String senha){
        User user = userRepository.findByEmail(email);
        if(user != null && Objects.equals(user.getPassword(),senha)){
            userRepository.delete(user);
            return ResponseEntity.status(HttpStatus.OK).body("Usuário deletado com sucesso");
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Usuário não encontrado ou credenciais incorretas");
    }
}
