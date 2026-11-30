package leg.estoque.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name="pedidos")
public class Pedido {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String usuario;
    @OneToMany(mappedBy = "pedido" , cascade = CascadeType.ALL,orphanRemoval = true)
    private List<ItemNota> itens = new ArrayList<>();
    private BigDecimal valor;
    private LocalDateTime data = LocalDateTime.now();

    public void adicionarItem(ItemNota item){
        itens.add(item);
        item.setPedido(this);
    }

    public void removerItem(ItemNota item){
        itens.remove(item);
        item.setPedido(null);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public List<ItemNota> getItens() {
        return itens;
    }

    public void setItens(List<ItemNota> itens) {
        this.itens.clear();
        itens.forEach(this::adicionarItem);
    }

    public BigDecimal getValor() {
        return valor;
    }

    public void setValor(BigDecimal valor) {
        this.valor = valor;
    }

    public LocalDateTime getData() {
        return data;
    }

    public void setData(LocalDateTime data) {
        this.data = data;
    }
}
