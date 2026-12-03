package leg.estoque.service;

import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.Produto;
import leg.estoque.repository.ProdutoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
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
    @DisplayName("listar: deve retornar a página do repository aplicando os filtros")
    void listar_deveRetornarPagina() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Produto> pagina = new PageImpl<>(List.of(mock(Produto.class), mock(Produto.class)), pageable, 2);
        when(produtoRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(pagina);

        Page<Produto> resultado = produtoService.listar(
                "teclado", new BigDecimal("10"), new BigDecimal("200"), true, pageable);

        assertSame(pagina, resultado);
        assertEquals(2, resultado.getTotalElements());
        verify(produtoRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    @DisplayName("listar: deve funcionar sem nenhum filtro")
    void listar_semFiltros() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Produto> pagina = new PageImpl<>(List.of(mock(Produto.class)), pageable, 1);
        when(produtoRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(pagina);

        Page<Produto> resultado = produtoService.listar(null, null, null, null, pageable);

        assertEquals(1, resultado.getContent().size());
        verify(produtoRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    @DisplayName("listar: deve retornar página vazia quando nada corresponde aos filtros")
    void listar_paginaVazia() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Produto> vazia = new PageImpl<>(List.of(), pageable, 0);
        when(produtoRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(vazia);

        Page<Produto> resultado = produtoService.listar("inexistente", null, null, null, pageable);

        assertTrue(resultado.isEmpty());
        assertEquals(0, resultado.getTotalElements());
    }

    @Test
    @DisplayName("listar: deve repassar o Pageable recebido ao repository")
    void listar_repassaPageable() {
        Pageable pageable = PageRequest.of(2, 5);
        when(produtoRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        produtoService.listar(null, null, null, null, pageable);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(produtoRepository).findAll(any(Specification.class), captor.capture());
        assertEquals(2, captor.getValue().getPageNumber());
        assertEquals(5, captor.getValue().getPageSize());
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