package leg.estoque.model;

/**
 * Papéis do sistema.
 * Guardados no banco pelo NOME (@Enumerated(STRING)), nunca pela posição:
 * se o enum for reordenado, posições mudariam de significado e dariam permissão errada.
 */
public enum Role {
    USER,   // acesso básico: consulta produtos e pedidos, cria pedidos e gerencia a própria conta
    FUNC,   // funcionário: gerencia produtos, exclui pedidos e emite notas fiscais
    ADMIN   // dono: tudo, inclusive consultar outros usuários e gerenciar papéis
}