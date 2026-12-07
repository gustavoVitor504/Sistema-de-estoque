package leg.estoque.service;

import leg.estoque.dto.TrocarSenhaUser;
import leg.estoque.dto.UserRequest;
import leg.estoque.dto.UserResponse;
import leg.estoque.exception.CampoDuplicado;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.User;
import leg.estoque.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class UserService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    public UserService( UserRepository userRepository , PasswordEncoder passwordEncoder){
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public ResponseEntity<String> criar(UserRequest user){

        if(userRepository.findByEmail(user.email()) != null){
            throw new CampoDuplicado("Email duplicado!");
        }

        User usuario = new User(user);
        if(userRepository.existsByUsuario(usuario.getUsuario())){
            throw new CampoDuplicado("Usuário existente!");
        }
        usuario.setPassword(passwordEncoder.encode(usuario.getPassword()));
        userRepository.save(usuario);
        return ResponseEntity.status(HttpStatus.CREATED).body("Usuário criado com sucesso");
    }

    public ResponseEntity<UserResponse> buscarPorId(Long id){

        User user = userRepository.findById(id).
                orElseThrow(()-> new NaoEncontrado("Usuário não encontrado!"));
        return ResponseEntity.status(HttpStatus.OK).body(new UserResponse(user.getId(),user.getEmail(),user.getUsuario()));
    }

    public ResponseEntity<String> trocarSenha(TrocarSenhaUser user){
        User verificacao = userRepository.findByEmail(user.email());

        if(verificacao == null){
            throw new NaoEncontrado("Usuário com esse email não encontrado!");
        }

        if(Objects.equals(verificacao.getEmail(), user.email()) && passwordEncoder.matches(user.senhaAntiga() ,verificacao.getPassword())){
            userRepository.TrocarSenha(user.email(), passwordEncoder.encode(user.senhaNova()));
            return ResponseEntity.status(HttpStatus.OK).body("Usuário alterado");
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Usuário não encontrado ou credenciais incorretas");
    }

    public ResponseEntity<String> deletar(String email , String senha){
        User user = userRepository.findByEmail(email);
        if(user != null && passwordEncoder.matches(senha , user.getPassword())){
            userRepository.delete(user);
            return ResponseEntity.status(HttpStatus.OK).body("Usuário deletado com sucesso");
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Usuário não encontrado ou credenciais incorretas");
    }
}
