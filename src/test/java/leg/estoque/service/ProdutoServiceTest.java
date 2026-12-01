package leg.estoque.service;

import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.Produto;
import leg.estoque.repository.ProdutoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProdutoServiceTest {

    @Mock
    private ProdutoRepository produtoRepository;

    @InjectMocks
    private ProdutoService produtoService;

    @Test
    @DisplayName("listar: deve retornar todos os produtos")
    void listar_deveRetornarTodosOsProdutos() {
        List<Produto> produtos = List.of(mock(Produto.class), mock(Produto.class));
        when(produtoRepository.findAll()).thenReturn(produtos);

        List<Produto> resultado = produtoService.listar();

        assertEquals(2, resultado.size());
        assertSame(produtos, resultado);
        verify(produtoRepository).findAll();
    }

    @Test
    @DisplayName("listar: deve retornar lista vazia quando não há produtos")
    void listar_deveRetornarListaVazia() {
        when(produtoRepository.findAll()).thenReturn(List.of());

        List<Produto> resultado = produtoService.listar();

        assertTrue(resultado.isEmpty());
        verify(produtoRepository).findAll();
    }

    @Test
    @DisplayName("listarPorId: deve retornar o produto quando existir")
    void listarPorId_deveRetornarProduto() {
        Produto produto = mock(Produto.class);
        when(produtoRepository.findById(1L)).thenReturn(Optional.of(produto));

        Produto resultado = produtoService.listarPorId(1L);

        assertSame(produto, resultado);
        verify(produtoRepository).findById(1L);
    }

    @Test
    @DisplayName("listarPorId: deve lançar NaoEncontrado quando não existir")
    void listarPorId_deveLancarNaoEncontrado() {
        when(produtoRepository.findById(99L)).thenReturn(Optional.empty());

        NaoEncontrado ex = assertThrows(NaoEncontrado.class, () -> produtoService.listarPorId(99L));

        assertEquals("Produto não encontrado!", ex.getMessage());
        verify(produtoRepository).findById(99L);
    }

    @Test
    @DisplayName("salvar: deve delegar ao repository")
    void salvar_deveChamarSave() {
        Produto produto = mock(Produto.class);

        produtoService.salvar(produto);

        verify(produtoRepository).save(produto);
        verifyNoMoreInteractions(produtoRepository);
    }

    @Test
    @DisplayName("excluir: deve chamar deleteById com o id informado")
    void excluir_deveChamarDeleteById() {
        produtoService.excluir(1L);

        verify(produtoRepository).deleteById(1L);
        verifyNoMoreInteractions(produtoRepository);
    }
}