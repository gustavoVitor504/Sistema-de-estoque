package leg.estoque.service;

import leg.estoque.dto.NotaFiscalResponse;
import leg.estoque.exception.CampoDuplicado;
import leg.estoque.exception.EstoqueInsuficiente;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.ItemNota;
import leg.estoque.model.NotaFiscal;
import leg.estoque.model.Pedido;
import leg.estoque.model.Produto;
import leg.estoque.repository.NotaRepository;
import leg.estoque.repository.PedidoRepository;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotaServiceTest {

    @Mock
    private NotaRepository notaRepository;

    @Mock
    private PedidoRepository pedidoRepository;

    @InjectMocks
    private NotaService notaService;

    // ---------- emitir ----------

    @Test
    @DisplayName("emitir: deve baixar o estoque, salvar a nota e retornar a resposta")
    void emitir_deveEmitirNotaComSucesso() {
        Produto produto = mock(Produto.class);
        when(produto.getEstoque()).thenReturn(10);

        ItemNota item = mock(ItemNota.class);
        when(item.getProduto()).thenReturn(produto);
        when(item.getQuantidade()).thenReturn(3);

        Pedido pedido = mock(Pedido.class);
        when(pedido.getItens()).thenReturn(List.of(item));
        when(pedido.getValor()).thenReturn(new BigDecimal("150.00"));
        when(pedido.getId()).thenReturn(1L);

        when(pedidoRepository.findById(1L)).thenReturn(Optional.of(pedido));
        when(notaRepository.existsByPedidoId(1L)).thenReturn(false);

        NotaFiscalResponse response = notaService.emitir(1L);

        assertEquals(1L, response.pedido_id());
        assertEquals(new BigDecimal("150.00"), response.valor());

        verify(produto).setEstoque(7); // 10 - 3

        ArgumentCaptor<NotaFiscal> captor = ArgumentCaptor.forClass(NotaFiscal.class);
        verify(notaRepository).save(captor.capture());
        assertSame(pedido, captor.getValue().getPedido());
        assertEquals(new BigDecimal("150.00"), captor.getValue().getValor());
    }

    @Test
    @DisplayName("emitir: deve lançar NaoEncontrado quando o pedido não existe")
    void emitir_pedidoNaoEncontrado() {
        when(pedidoRepository.findById(99L)).thenReturn(Optional.empty());

        NaoEncontrado ex = assertThrows(NaoEncontrado.class, () -> notaService.emitir(99L));

        assertEquals("Pedido não encontrado", ex.getMessage());
        verify(notaRepository, never()).save(any(NotaFiscal.class));
    }

    @Test
    @DisplayName("emitir: deve lançar exceção quando o pedido já possui nota fiscal")
    void emitir_pedidoJaPossuiNota() {
        Pedido pedido = mock(Pedido.class);
        when(pedidoRepository.findById(1L)).thenReturn(Optional.of(pedido));
        when(notaRepository.existsByPedidoId(1L)).thenReturn(true);

        CampoDuplicado ex = assertThrows(CampoDuplicado.class, () -> notaService.emitir(1L));

        assertEquals("Pedido já possui nota fiscal", ex.getMessage());
        verify(notaRepository, never()).save(any(NotaFiscal.class));
    }

    @Test
    @DisplayName("emitir: deve lançar EstoqueInsuficiente quando o estoque é menor que a quantidade")
    void emitir_estoqueInsuficiente() {
        Produto produto = mock(Produto.class);
        when(produto.getEstoque()).thenReturn(1);
        when(produto.getNome()).thenReturn("Mouse");

        ItemNota item = mock(ItemNota.class);
        when(item.getProduto()).thenReturn(produto);
        when(item.getQuantidade()).thenReturn(5);

        Pedido pedido = mock(Pedido.class);
        when(pedido.getItens()).thenReturn(List.of(item));

        when(pedidoRepository.findById(1L)).thenReturn(Optional.of(pedido));
        when(notaRepository.existsByPedidoId(1L)).thenReturn(false);

        EstoqueInsuficiente ex = assertThrows(EstoqueInsuficiente.class, () -> notaService.emitir(1L));

        assertEquals("Estoque insuficiente: Mouse", ex.getMessage());
        verify(produto, never()).setEstoque(anyInt());
        verify(notaRepository, never()).save(any(NotaFiscal.class));
    }

    // ---------- listar ----------

    @Test
    @DisplayName("listar: deve mapear a página de notas para NotaFiscalResponse")
    void listar_deveMapearPagina() {
        Pageable pageable = PageRequest.of(0, 10);

        Pedido pedido1 = mock(Pedido.class);
        when(pedido1.getId()).thenReturn(10L);
        Pedido pedido2 = mock(Pedido.class);
        when(pedido2.getId()).thenReturn(20L);

        NotaFiscal n1 = mock(NotaFiscal.class);
        when(n1.getId()).thenReturn(1L);
        when(n1.getPedido()).thenReturn(pedido1);
        when(n1.getValor()).thenReturn(new BigDecimal("100.00"));

        NotaFiscal n2 = mock(NotaFiscal.class);
        when(n2.getId()).thenReturn(2L);
        when(n2.getPedido()).thenReturn(pedido2);
        when(n2.getValor()).thenReturn(new BigDecimal("200.00"));

        when(notaRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(n1, n2), pageable, 2));

        Page<NotaFiscalResponse> resultado = notaService.listar(pageable);

        assertEquals(2, resultado.getTotalElements());
        assertEquals(2, resultado.getContent().size());
        assertEquals(1L, resultado.getContent().get(0).id());
        assertEquals(10L, resultado.getContent().get(0).pedido_id());
        assertEquals(new BigDecimal("100.00"), resultado.getContent().get(0).valor());
        assertEquals(2L, resultado.getContent().get(1).id());
        assertEquals(20L, resultado.getContent().get(1).pedido_id());
        assertEquals(new BigDecimal("200.00"), resultado.getContent().get(1).valor());
        verify(notaRepository).findAll(pageable);
    }

    @Test
    @DisplayName("listar: deve manter os metadados de paginação ao mapear")
    void listar_mantemMetadados() {
        Pageable pageable = PageRequest.of(1, 1);

        Pedido pedido = mock(Pedido.class);
        when(pedido.getId()).thenReturn(10L);

        NotaFiscal nota = mock(NotaFiscal.class);
        when(nota.getId()).thenReturn(2L);
        when(nota.getPedido()).thenReturn(pedido);
        when(nota.getValor()).thenReturn(new BigDecimal("100.00"));

        when(notaRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(nota), pageable, 3));

        Page<NotaFiscalResponse> resultado = notaService.listar(pageable);

        assertEquals(1, resultado.getNumber());
        assertEquals(1, resultado.getSize());
        assertEquals(3, resultado.getTotalElements());
        assertEquals(3, resultado.getTotalPages());
    }

    @Test
    @DisplayName("listar: deve retornar página vazia quando não há notas")
    void listar_paginaVazia() {
        Pageable pageable = PageRequest.of(0, 10);
        when(notaRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        Page<NotaFiscalResponse> resultado = notaService.listar(pageable);

        assertTrue(resultado.isEmpty());
        assertEquals(0, resultado.getTotalElements());
    }

    // ---------- buscarPorId ----------

    @Test
    @DisplayName("buscarPorId: deve retornar NotaFiscalResponse quando existir")
    void buscarPorId_deveRetornarNota() {
        Pedido pedido = mock(Pedido.class);
        when(pedido.getId()).thenReturn(10L);

        NotaFiscal nota = mock(NotaFiscal.class);
        when(nota.getId()).thenReturn(1L);
        when(nota.getPedido()).thenReturn(pedido);
        when(nota.getValor()).thenReturn(new BigDecimal("100.00"));

        when(notaRepository.findById(1L)).thenReturn(Optional.of(nota));

        NotaFiscalResponse response = notaService.buscarPorId(1L);

        assertEquals(1L, response.id());
        assertEquals(10L, response.pedido_id());
        assertEquals(new BigDecimal("100.00"), response.valor());
    }

    @Test
    @DisplayName("buscarPorId: deve lançar NaoEncontrado quando não existir")
    void buscarPorId_naoEncontrada() {
        when(notaRepository.findById(99L)).thenReturn(Optional.empty());

        NaoEncontrado ex = assertThrows(NaoEncontrado.class, () -> notaService.buscarPorId(99L));

        assertEquals("Nota fiscal não encontrada", ex.getMessage());
    }
}