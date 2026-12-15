package br.com.bymed.logistica;

import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.entry.NFEntry;
import br.com.bymed.logistica.entry.NFEntryRepository;
import br.com.bymed.logistica.entry.NFEntryResponse;
import br.com.bymed.logistica.entry.NFEntryService;
import br.com.bymed.logistica.inventory.Inventory;
import br.com.bymed.logistica.inventory.InventoryRepository;
import br.com.bymed.logistica.inventory.InventoryRequest;
import br.com.bymed.logistica.inventory.InventoryService;
import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.lot.SaleLot;
import br.com.bymed.logistica.lot.SaleLotRepository;
import br.com.bymed.logistica.lot.TransferLot;
import br.com.bymed.logistica.lot.TransferLotRepository;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
import br.com.bymed.logistica.product.ProductRepository;
import br.com.bymed.logistica.sale.SaleLotService;
import br.com.bymed.logistica.security.CurrentUserContext;
import br.com.bymed.logistica.transfer.TransferService;
import br.com.bymed.logistica.user.UserAccount;
import br.com.bymed.logistica.user.UserRole;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Verifica o comportamento de `BusinessFlowsUnitTest` e protege os fluxos cobertos por esta suíte.
 */
@ExtendWith(MockitoExtension.class)
class BusinessFlowsUnitTest {

    @Mock private SaleLotRepository saleLotRepository;
    @Mock private TransferLotRepository transferLotRepository;
    @Mock private InventoryRepository inventoryRepository;
    @Mock private NFEntryRepository nfEntryRepository;
    @Mock private ItemRepository itemRepository;
    @Mock private ProductRepository productRepository;
    @Mock private MovementRepository movementRepository;
    @Mock private CurrentUserContext currentUserContext;
    @Mock private AuditEventPublisher auditPublisher;

    private final ObjectMapper mapper = new ObjectMapper();

    private UserAccount buildUser(Long id, String nome, UserRole role) {
        UserAccount u = new UserAccount();
        ReflectionTestUtils.setField(u, "id", id);
        u.setNome(nome);
        u.setEmail("teste@bymed.com.br");
        u.setRole(role);
        u.setAtivo(true);
        return u;
    }

    @Test
    void confirmacaoDuplicadaDeLoteDeVendaEhIdempotente() {
        SaleLotService service = new SaleLotService(
            saleLotRepository, itemRepository, productRepository,
            movementRepository, currentUserContext, auditPublisher, mapper
        );
        SaleLot lote = new SaleLot();
        lote.id = 50L;
        lote.barcode = "VENDA-IDEMP01";
        lote.status = "bipado";

        when(saleLotRepository.findByBarcodeForUpdate("VENDA-IDEMP01")).thenReturn(Optional.of(lote));
        Map<String, Object> result = service.confirmarBipagem("VENDA-IDEMP01", null);

        assertThat(result).containsEntry("success", true).containsEntry("idempotent", true);
        verify(itemRepository, never()).save(any());
        verify(movementRepository, never()).save(any());
    }

    @Test
    void inventarioIgnoraNomeFalsoEPreservaIdentidadeRealAtualizandoEstoqueNaAprovacao() {
        InventoryService service = new InventoryService(
            inventoryRepository, itemRepository, movementRepository,
            currentUserContext, auditPublisher, mapper
        );
        when(currentUserContext.requireAccount()).thenReturn(buildUser(7L, "Operador Verdadeiro", UserRole.OPERACIONAL));
        when(inventoryRepository.save(any(Inventory.class))).thenAnswer(inv -> {
            Inventory saved = inv.getArgument(0);
            if (saved.id == null) saved.id = 99L;
            return saved;
        });

        ArrayNode contagens = mapper.createArrayNode();
        ObjectNode itemNode = mapper.createObjectNode();
        itemNode.put("item_id", 10L);
        itemNode.put("qtd_contada", new BigDecimal("25.000"));
        contagens.add(itemNode);

        Inventory criado = service.criar(new InventoryRequest(contagens, null, "Nome Falso Injetado"));
        assertThat(criado.userId).isEqualTo(7L);
        assertThat(criado.usuarioNome).isEqualTo("Operador Verdadeiro");

        when(currentUserContext.requireAccount()).thenReturn(buildUser(1L, "Admin Aprovador", UserRole.ADMINISTRADOR));
        when(inventoryRepository.findByIdForUpdate(99L)).thenReturn(Optional.of(criado));

        Item item = new Item();
        item.id = 10L;
        item.codigoInterno = "CB001";
        item.nome = "Cabo ECG";
        item.quantidadeEstoque = new BigDecimal("20.000");
        item.quantidadeReservada = BigDecimal.ZERO;
        item.entradas = new BigDecimal("20.000");
        item.saidas = BigDecimal.ZERO;

        when(itemRepository.findAllByIdForUpdate(any())).thenReturn(List.of(item));
        when(itemRepository.findById(10L)).thenReturn(Optional.of(item));

        Inventory aprovado = service.aprovar(99L);
        assertThat(aprovado.status).isEqualTo("APROVADO");
        assertThat(aprovado.aprovadoPor).isEqualTo(1L);
        assertThat(item.quantidadeEstoque).isEqualByComparingTo("25.000");
        verify(movementRepository, times(1)).save(any(Movement.class));
    }

    @Test
    void cancelamentoDeTransferenciaDevolveQuantidadeReservada() {
        TransferService service = new TransferService(
            transferLotRepository, itemRepository, productRepository,
            movementRepository, currentUserContext, auditPublisher, mapper
        );
        ArrayNode itensJson = mapper.createArrayNode();
        ObjectNode linha = mapper.createObjectNode();
        linha.put("item_id", 5L);
        linha.put("qtd", new BigDecimal("4.000"));
        itensJson.add(linha);

        TransferLot lote = new TransferLot();
        lote.id = 12L;
        lote.barcode = "TRF-CANC01";
        lote.status = "reservado";
        lote.itensJson = itensJson;

        Item item = new Item();
        item.id = 5L;
        item.codigoInterno = "SN005";
        item.quantidadeEstoque = new BigDecimal("10.000");
        item.quantidadeReservada = new BigDecimal("4.000");

        when(transferLotRepository.findByBarcodeForUpdate("TRF-CANC01")).thenReturn(Optional.of(lote));
        when(itemRepository.findAllByIdForUpdate(any())).thenReturn(List.of(item));
        when(itemRepository.findById(5L)).thenReturn(Optional.of(item));

        Map<String, Object> res = service.cancelar("TRF-CANC01");
        assertThat(res).containsEntry("status", "cancelado");
        assertThat(item.quantidadeReservada).isEqualByComparingTo("0.000");
    }

    @Test
    void estornoDeNotaFiscalReverteSaldoEMarcaEstornada() {
        NFEntryService service = new NFEntryService(
            nfEntryRepository, itemRepository, movementRepository,
            currentUserContext, auditPublisher, mapper
        );
        Item item = new Item();
        item.id = 3L;
        item.codigoInterno = "OX003";
        item.nome = "Sensor Oximetria";
        item.quantidadeEstoque = new BigDecimal("15.000");
        item.quantidadeReservada = new BigDecimal("2.000");
        item.entradas = new BigDecimal("15.000");

        NFEntry entry = new NFEntry();
        entry.id = 77L;
        entry.item = item;
        entry.codigoInterno = "OX003";
        entry.numeroNf = "12345";
        entry.quantidade = new BigDecimal("10.000");
        entry.estornada = false;

        when(nfEntryRepository.findByIdForUpdate(77L)).thenReturn(Optional.of(entry));
        when(itemRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(item));
        when(movementRepository.findFirstByTipoAndReferenciaIdAndEstornadaFalse("entrada_nf", 77L))
            .thenReturn(Optional.empty());

        NFEntryResponse response = service.estornar(77L);
        assertThat(response.estornada()).isTrue();
        assertThat(item.quantidadeEstoque).isEqualByComparingTo("5.000");
        verify(movementRepository, times(1)).save(any(Movement.class));
    }
}
