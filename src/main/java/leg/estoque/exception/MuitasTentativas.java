package leg.estoque.exception;

public class MuitasTentativas extends RuntimeException {

    private final long segundos;

    public MuitasTentativas(long segundos){
        super("Muitas tentativas de login, Tente novamente em " + segundos + " segundos");
        this.segundos = segundos;
    }

    public long getSegundos(){
        return segundos;
    }
}
