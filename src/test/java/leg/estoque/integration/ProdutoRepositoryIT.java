package leg.estoque.integration;

import leg.estoque.model.Produto;
import leg.estoque.repository.ProdutoSpecs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProdutoRepositoryIT extends AbstractIntegrationTest {

    private final Pageable pagina = PageRequest.of(0, 10, Sort.by("nome"));

    @BeforeEach
    void popularProdutos() {
        criarProduto("P001", "Teclado Mecânico", "250.00", 10);
        criarProduto("P002", "Mouse Gamer", "120.00", 0);
        criarProduto("P003", "Monitor 24", "900.00", 3);
        criarProduto("P004", "Teclado Compacto", "150.00", 5);
        criarProduto("P005", "Cabo HDMI", "30.00", 50);
    }

    private List<String> nomes(Page<Produto> page) {
        return page.getContent().stream().map(Produto::getNome).toList();
    }

    // ---------- filtros (ProdutoSpecs) ----------

    @Test
    @DisplayName("sem filtros: deve retornar todos os produtos")
    void semFiltros() {
        Page<Produto> resultado = produtoRepository.findAll(
                ProdutoSpecs.comFiltros(null, null, null, null), pagina);

        assertEquals(5, resultado.getTotalElements());
    }

    @Test
    @DisplayName("filtro por nome: busca parcial e sem diferenciar maiúsculas")
    void filtroPorNome() {
        Page<Produto> resultado = produtoRepository.findAll(
                ProdutoSpecs.comFiltros("TECLADO", null, null, null), pagina);

        assertEquals(List.of("Teclado Compacto", "Teclado Mecânico"), nomes(resultado));
    }

    @Test
    @DisplayName("filtro por nome em branco: deve ser ignorado")
    void filtroNomeEmBranco() {
        Page<Produto> resultado = produtoRepository.findAll(
                ProdutoSpecs.comFiltros("   ", null, null, null), pagina);

        assertEquals(5, resultado.getTotalElements());
    }

    @Test
    @DisplayName("precoMin: deve incluir o valor limite")
    void filtroPrecoMinimo() {
        Page<Produto> resultado = produtoRepository.findAll(
                ProdutoSpecs.comFiltros(null, new BigDecimal("150.00"), null, null), pagina);

        assertEquals(List.of("Monitor 24", "Teclado Compacto", "Teclado Mecânico"), nomes(resultado));
    }

    @Test
    @DisplayName("precoMax: deve incluir o valor limite")
    void filtroPrecoMaximo() {
        Page<Produto> resultado = produtoRepository.findAll(
                ProdutoSpecs.comFiltros(null, null, new BigDecimal("120.00"), null), pagina);

        assertEquals(List.of("Cabo HDMI", "Mouse Gamer"), nomes(resultado));
    }

    @Test
    @DisplayName("faixa de preço: precoMin e precoMax juntos")
    void filtroFaixaDePreco() {
        Page<Produto> resultado = produtoRepository.findAll(
                ProdutoSpecs.comFiltros(null, new BigDecimal("100"), new BigDecimal("200"), null), pagina);

        assertEquals(List.of("Mouse Gamer", "Teclado Compacto"), nomes(resultado));
    }

    @Test
    @DisplayName("emEstoque=true: deve excluir produtos com estoque zero")
    void filtroEmEstoque() {
        Page<Produto> resultado = produtoRepository.findAll(
                ProdutoSpecs.comFiltros(null, null, null, true), pagina);

        assertEquals(4, resultado.getTotalElements());
        assertTrue(resultado.getContent().stream().noneMatch(p -> p.getNome().equals("Mouse Gamer")));
    }

    @Test
    @DisplayName("emEstoque=false: não filtra (só o valor true aplica o filtro)")
    void filtroEmEstoqueFalso_naoFiltra() {
        Page<Produto> resultado = produtoRepository.findAll(
                ProdutoSpecs.comFiltros(null, null, null, false), pagina);

        assertEquals(5, resultado.getTotalElements());
    }

    @Test
    @DisplayName("filtros combinados: nome + faixa de preço + em estoque")
    void filtrosCombinados() {
        Page<Produto> resultado = produtoRepository.findAll(
                ProdutoSpecs.comFiltros("tec", null, new BigDecimal("200"), true), pagina);

        assertEquals(List.of("Teclado Compacto"), nomes(resultado));
    }

    @Test
    @DisplayName("filtros sem correspondência: deve retornar página vazia")
    void semResultados() {
        Page<Produto> resultado = produtoRepository.findAll(
                ProdutoSpecs.comFiltros("inexistente", null, null, null), pagina);

        assertTrue(resultado.isEmpty());
        assertEquals(0, resultado.getTotalElements());
    }

    // ---------- paginação e ordenação ----------

    @Test
    @DisplayName("paginação: deve dividir os resultados em páginas")
    void paginacao() {
        Pageable primeira = PageRequest.of(0, 2, Sort.by("nome"));
        Pageable ultima = PageRequest.of(2, 2, Sort.by("nome"));

        Page<Produto> p0 = produtoRepository.findAll(ProdutoSpecs.comFiltros(null, null, null, null), primeira);
        Page<Produto> p2 = produtoRepository.findAll(ProdutoSpecs.comFiltros(null, null, null, null), ultima);

        assertEquals(5, p0.getTotalElements());
        assertEquals(3, p0.getTotalPages());
        assertEquals(List.of("Cabo HDMI", "Monitor 24"), nomes(p0));
        assertEquals(List.of("Teclado Mecânico"), nomes(p2));
    }

    @Test
    @DisplayName("ordenação: deve respeitar o Sort do Pageable")
    void ordenacaoPorPrecoDecrescente() {
        Pageable porPreco = PageRequest.of(0, 10, Sort.by("preco").descending());

        Page<Produto> resultado = produtoRepository.findAll(
                ProdutoSpecs.comFiltros(null, null, null, null), porPreco);

        assertEquals("Monitor 24", resultado.getContent().get(0).getNome());
        assertEquals("Cabo HDMI", resultado.getContent().get(4).getNome());
    }

    // ---------- constraints do schema ----------

    @Test
    @DisplayName("schema: nome de produto deve ser único")
    void nomeDuplicado_deveFalhar() {
        Produto duplicado = new Produto();
        duplicado.setCodigoProduto("P999");
        duplicado.setNome("Mouse Gamer");
        duplicado.setPreco(new BigDecimal("10.00"));
        duplicado.setEstoque(1);

        assertThrows(DataIntegrityViolationException.class, () -> produtoRepository.saveAndFlush(duplicado));
    }

    @Test
    @DisplayName("schema: código do produto deve ser único")
    void codigoDuplicado_deveFalhar() {
        Produto duplicado = new Produto();
        duplicado.setCodigoProduto("P001");
        duplicado.setNome("Outro Nome");
        duplicado.setPreco(new BigDecimal("10.00"));
        duplicado.setEstoque(1);

        assertThrows(DataIntegrityViolationException.class, () -> produtoRepository.saveAndFlush(duplicado));
    }
}