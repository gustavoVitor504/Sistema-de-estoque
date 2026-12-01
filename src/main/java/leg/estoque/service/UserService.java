package leg.estoque.service;

import leg.estoque.dto.TrocarSenhaUser;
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
        userRepository.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body("Usuário criado com sucesso");
    }

    public ResponseEntity<User> buscarPorId(Long id){
        return ResponseEntity.status(HttpStatus.OK).body(userRepository.findById(id).
                orElseThrow(()-> new NaoEncontrado("Usuário não encontrado!")));
    }

    public ResponseEntity<String> trocarSenha(TrocarSenhaUser user){
        User verificacao = userRepository.findByEmail(user.email());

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
