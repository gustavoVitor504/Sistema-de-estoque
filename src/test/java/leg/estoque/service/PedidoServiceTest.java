package leg.estoque.service;

import leg.estoque.dto.ItemRequest;
import leg.estoque.dto.PedidoRequest;
import leg.estoque.dto.PedidoResponse;
import leg.estoque.exception.EstoqueInsuficiente;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.Pedido;
import leg.estoque.model.Produto;
import leg.estoque.repository.PedidoRepository;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private ProdutoRepository produtoRepository;

    @InjectMocks
    private PedidoService pedidoService;

    // ---------- criar ----------

    @Test
    @DisplayName("criar: deve calcular o total, salvar o pedido e retornar 201")
    void criar_deveCriarPedidoComSucesso() {
        Produto p1 = mock(Produto.class);
        when(p1.getEstoque()).thenReturn(10);
        when(p1.getPreco()).thenReturn(new BigDecimal("5.00"));

        Produto p2 = mock(Produto.class);
        when(p2.getEstoque()).thenReturn(5);
        when(p2.getPreco()).thenReturn(new BigDecimal("10.00"));

        when(produtoRepository.findById(1L)).thenReturn(Optional.of(p1));
        when(produtoRepository.findById(2L)).thenReturn(Optional.of(p2));

        PedidoRequest request = new PedidoRequest(List.of(
                new ItemRequest(1L, 2),   // 2 x 5,00  = 10,00
                new ItemRequest(2L, 3)    // 3 x 10,00 = 30,00
        ));

        ResponseEntity<PedidoResponse> response = pedidoService.criar(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(0, new BigDecimal("40.00").compareTo(response.getBody().valor()));

        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository).save(captor.capture());
        assertEquals(0, new BigDecimal("40.00").compareTo(captor.getValue().getValor()));
        assertEquals(2, captor.getValue().getItens().size());
    }

    @Test
    @DisplayName("criar: deve lançar NaoEncontrado quando o produto não existe")
    void criar_produtoNaoEncontrado() {
        when(produtoRepository.findById(99L)).thenReturn(Optional.empty());

        PedidoRequest request = new PedidoRequest(List.of(new ItemRequest(99L, 1)));

        NaoEncontrado ex = assertThrows(NaoEncontrado.class, () -> pedidoService.criar(request));

        assertEquals("Produto não encontrado", ex.getMessage());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("criar: deve lançar EstoqueInsuficiente quando a quantidade excede o estoque")
    void criar_estoqueInsuficiente() {
        Produto produto = mock(Produto.class);
        when(produto.getEstoque()).thenReturn(1);
        when(produto.getNome()).thenReturn("Teclado");
        when(produtoRepository.findById(1L)).thenReturn(Optional.of(produto));

        PedidoRequest request = new PedidoRequest(List.of(new ItemRequest(1L, 5)));

        EstoqueInsuficiente ex = assertThrows(EstoqueInsuficiente.class, () -> pedidoService.criar(request));

        assertEquals("Estoque insuficiente: Teclado", ex.getMessage());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("criar: pedido sem itens deve ter valor zero")
    void criar_semItens() {
        PedidoRequest request = new PedidoRequest(List.of());

        ResponseEntity<PedidoResponse> response = pedidoService.criar(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(0, BigDecimal.ZERO.compareTo(response.getBody().valor()));
        verify(pedidoRepository).save(any(Pedido.class));
        verifyNoInteractions(produtoRepository);
    }

    // ---------- buscarPorId ----------

    @Test
    @DisplayName("buscarPorId: deve retornar PedidoResponse quando existir")
    void buscarPorId_deveRetornarPedido() {
        Pedido pedido = mock(Pedido.class);
        when(pedido.getId()).thenReturn(1L);
        when(pedido.getValor()).thenReturn(new BigDecimal("50.00"));
        when(pedidoRepository.findById(1L)).thenReturn(Optional.of(pedido));

        PedidoResponse response = pedidoService.buscarPorId(1L);

        assertEquals(1L, response.id());
        assertEquals(new BigDecimal("50.00"), response.valor());
    }

    @Test
    @DisplayName("buscarPorId: deve lançar NaoEncontrado quando não existir")
    void buscarPorId_naoEncontrado() {
        when(pedidoRepository.findById(99L)).thenReturn(Optional.empty());

        NaoEncontrado ex = assertThrows(NaoEncontrado.class, () -> pedidoService.buscarPorId(99L));

        assertEquals("Pedido não encontrado!", ex.getMessage());
    }

    // ---------- listar ----------

    @Test
    @DisplayName("listar: deve mapear a página de pedidos para PedidoResponse")
    void listar_deveMapearPagina() {
        Pageable pageable = PageRequest.of(0, 10);

        Pedido p1 = mock(Pedido.class);
        when(p1.getId()).thenReturn(1L);
        when(p1.getValor()).thenReturn(new BigDecimal("10.00"));

        Pedido p2 = mock(Pedido.class);
        when(p2.getId()).thenReturn(2L);
        when(p2.getValor()).thenReturn(new BigDecimal("20.00"));

        when(pedidoRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(p1, p2), pageable, 2));

        Page<PedidoResponse> resultado = pedidoService.listar(pageable);

        assertEquals(2, resultado.getTotalElements());
        assertEquals(2, resultado.getContent().size());
        assertEquals(1L, resultado.getContent().get(0).id());
        assertEquals(new BigDecimal("10.00"), resultado.getContent().get(0).valor());
        assertEquals(2L, resultado.getContent().get(1).id());
        assertEquals(new BigDecimal("20.00"), resultado.getContent().get(1).valor());
        verify(pedidoRepository).findAll(pageable);
    }

    @Test
    @DisplayName("listar: deve manter os metadados de paginação ao mapear")
    void listar_mantemMetadados() {
        Pageable pageable = PageRequest.of(1, 2);

        Pedido p1 = mock(Pedido.class);
        when(p1.getId()).thenReturn(3L);
        when(p1.getValor()).thenReturn(new BigDecimal("30.00"));

        Pedido p2 = mock(Pedido.class);
        when(p2.getId()).thenReturn(4L);
        when(p2.getValor()).thenReturn(new BigDecimal("40.00"));

        when(pedidoRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(p1, p2), pageable, 5));

        Page<PedidoResponse> resultado = pedidoService.listar(pageable);

        assertEquals(1, resultado.getNumber());
        assertEquals(2, resultado.getSize());
        assertEquals(5, resultado.getTotalElements());
        assertEquals(3, resultado.getTotalPages());
    }

    @Test
    @DisplayName("listar: deve retornar página vazia quando não há pedidos")
    void listar_paginaVazia() {
        Pageable pageable = PageRequest.of(0, 10);
        when(pedidoRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        Page<PedidoResponse> resultado = pedidoService.listar(pageable);

        assertTrue(resultado.isEmpty());
        assertEquals(0, resultado.getTotalElements());
    }

    // ---------- deletar ----------

    @Test
    @DisplayName("deletar: deve deletar e retornar 200 quando o pedido existe")
    void deletar_pedidoExiste() {
        Pedido pedido = mock(Pedido.class);
        when(pedidoRepository.findById(1L)).thenReturn(Optional.of(pedido));

        ResponseEntity<String> response = pedidoService.deletar(1L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Pedido deletado com sucesso", response.getBody());
        verify(pedidoRepository).delete(pedido);
    }

    @Test
    @DisplayName("deletar: deve retornar 404 quando o pedido não existe")
    void deletar_pedidoNaoExiste() {
        when(pedidoRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseEntity<String> response = pedidoService.deletar(99L);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Pedido não encontrado!", response.getBody());
        verify(pedidoRepository, never()).delete(any(Pedido.class));
    }
}