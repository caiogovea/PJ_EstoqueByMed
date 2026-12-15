package br.com.bymed.logistica.inventory;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
import br.com.bymed.logistica.security.CurrentUserContext;
import br.com.bymed.logistica.user.UserAccount;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Implementa as regras de negócio relacionadas a `Inventory`.
 */
@Service
public class InventoryService {
    private final InventoryRepository repository;
    private final ItemRepository itemRepository;
    private final MovementRepository movementRepository;
    private final CurrentUserContext currentUserContext;
    private final AuditEventPublisher auditPublisher;
    private final ObjectMapper objectMapper;

    public InventoryService(
        InventoryRepository repository,
        ItemRepository itemRepository,
        MovementRepository movementRepository,
        CurrentUserContext currentUserContext,
        AuditEventPublisher auditPublisher,
        ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.itemRepository = itemRepository;
        this.movementRepository = movementRepository;
        this.currentUserContext = currentUserContext;
        this.auditPublisher = auditPublisher;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<Inventory> listar(String status) {
        if (status != null && !status.isBlank()) {
            return repository.findByStatusIgnoreCaseOrderByCreatedAtDesc(status);
        }
        return repository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Inventory buscar(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventário não encontrado."));
    }

    @Transactional
    public Inventory criar(InventoryRequest request) {
        if (request.contagensJson() == null || !request.contagensJson().isArray() || request.contagensJson().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe ao menos um item na contagem do inventário.");
        }

        UserAccount solicitante = currentUserContext.requireAccount();

        Inventory inventory = new Inventory();
        inventory.contagensJson = request.contagensJson();
        inventory.ajustesJson = request.ajustesJson() != null ? request.ajustesJson() : objectMapper.createArrayNode();
        inventory.userId = solicitante.getId();
        inventory.usuarioNome = solicitante.getNome();
        inventory.status = "PENDENTE";

        Inventory saved = repository.save(inventory);
        auditPublisher.publicar(AuditActions.INVENTORY_CREATED, Map.of("inventoryId", saved.id));
        return saved;
    }

    @Transactional
    public Inventory aprovar(Long id) {
        Inventory inventory = repository.findByIdForUpdate(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Inventário não encontrado."
            ));
        validarPendente(inventory);

        UserAccount aprovador = currentUserContext.requireAccount();
        LocalDateTime agora = LocalDateTime.now();

        JsonNode fonte = (inventory.ajustesJson != null && inventory.ajustesJson.isArray() && !inventory.ajustesJson.isEmpty())
            ? inventory.ajustesJson
            : inventory.contagensJson;

        Map<Long, JsonNode> linhasPorItem = new TreeMap<>();
        if (fonte != null && fonte.isArray()) {
            for (JsonNode node : fonte) {
                Long itemId = extrairItemId(node);
                if (itemId != null) {
                    linhasPorItem.put(itemId, node);
                }
            }
        }

        ArrayNode ajustesAplicados = objectMapper.createArrayNode();

        if (!linhasPorItem.isEmpty()) {
            itemRepository.findAllByIdForUpdate(linhasPorItem.keySet());

            for (Map.Entry<Long, JsonNode> entry : linhasPorItem.entrySet()) {
                Item item = itemRepository.findById(entry.getKey())
                    .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Item " + entry.getKey() + " não encontrado."
                    ));

                JsonNode node = entry.getValue();
                BigDecimal saldoAnterior = item.quantidadeEstoque != null ? item.quantidadeEstoque : BigDecimal.ZERO;
                BigDecimal novoSaldo = extrairNovoSaldo(node, saldoAnterior);

                if (novoSaldo.compareTo(BigDecimal.ZERO) < 0) {
                    throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "O saldo ajustado do item " + item.codigoInterno + " não pode ser negativo."
                    );
                }

                if (novoSaldo.compareTo(item.quantidadeReservada) < 0) {
                    throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "O novo saldo de " + item.codigoInterno + " é menor que a quantidade já reservada (" + item.quantidadeReservada + ")."
                    );
                }

                BigDecimal diferenca = novoSaldo.subtract(saldoAnterior);
                if (diferenca.compareTo(BigDecimal.ZERO) != 0) {
                    item.quantidadeEstoque = novoSaldo;
                    if (diferenca.compareTo(BigDecimal.ZERO) > 0) {
                        item.entradas = item.entradas.add(diferenca);
                    } else {
                        item.saidas = item.saidas.add(diferenca.abs());
                    }
                    item.ultimaMovimentacao = agora;
                    itemRepository.save(item);

                    ObjectNode ajuste = objectMapper.createObjectNode();
                    ajuste.put("item_id", item.id);
                    ajuste.put("codigo", item.codigoInterno);
                    ajuste.put("nome", item.nome);
                    ajuste.put("saldo_anterior", saldoAnterior);
                    ajuste.put("saldo_novo", novoSaldo);
                    ajuste.put("qtd", diferenca);
                    ajustesAplicados.add(ajuste);
                }
            }
        }

        inventory.ajustesJson = ajustesAplicados;
        inventory.status = "APROVADO";
        inventory.aprovadoPor = aprovador.getId();
        inventory.aprovadoPorNome = aprovador.getNome();
        inventory.aprovadoAt = agora;

        Inventory saved = repository.save(inventory);

        if (!ajustesAplicados.isEmpty()) {
            Movement movimento = new Movement();
            movimento.tipo = "ajuste_inventario";
            movimento.classe = "Inventario";
            movimento.origem = "Inventário #" + saved.id;
            movimento.motivo = "Ajuste aprovado no inventário #" + saved.id;
            movimento.referenciaId = saved.id;
            movimento.userId = aprovador.getId();
            movimento.itensJson = ajustesAplicados;
            movimento.estornada = false;
            movimento.detalhes = objectMapper.valueToTree(Map.of(
                "inventario_id", saved.id,
                "aprovado_por", aprovador.getNome()
            ));
            movementRepository.save(movimento);
        }

        auditPublisher.publicar(AuditActions.INVENTORY_APPROVED, Map.of(
            "inventoryId", saved.id,
            "ajustesAplicados", ajustesAplicados.size()
        ));

        return saved;
    }

    @Transactional
    public Inventory rejeitar(Long id, String motivo) {
        Inventory inventory = repository.findByIdForUpdate(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Inventário não encontrado."
            ));
        validarPendente(inventory);

        if (motivo == null || motivo.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o motivo da rejeição.");
        }

        UserAccount aprovador = currentUserContext.requireAccount();
        inventory.status = "REJEITADO";
        inventory.aprovadoPor = aprovador.getId();
        inventory.aprovadoPorNome = aprovador.getNome();
        inventory.aprovadoAt = LocalDateTime.now();
        inventory.rejeitadoMotivo = motivo.trim();

        Inventory saved = repository.save(inventory);
        auditPublisher.publicar(AuditActions.INVENTORY_REJECTED, Map.of(
            "inventoryId", saved.id,
            "motivo", saved.rejeitadoMotivo
        ));
        return saved;
    }

    private Long extrairItemId(JsonNode node) {
        if (node.hasNonNull("item_id")) {
            return node.get("item_id").asLong();
        }
        if (node.hasNonNull("itemId")) {
            return node.get("itemId").asLong();
        }
        String codigo = node.path("codigo").asText(node.path("codigo_interno").asText(""));
        if (!codigo.isBlank()) {
            return itemRepository.findByCodigoInterno(codigo.trim()).map(i -> i.id).orElse(null);
        }
        return null;
    }

    private BigDecimal extrairNovoSaldo(JsonNode node, BigDecimal saldoAnterior) {
        for (String campoAbsoluto : List.of("qtd_contada", "contagem", "saldo_novo", "quantidade_fisica", "qtd_estoque")) {
            if (node.hasNonNull(campoAbsoluto)) {
                return node.get(campoAbsoluto).decimalValue();
            }
        }
        for (String campoDelta : List.of("diferenca", "ajuste", "delta")) {
            if (node.hasNonNull(campoDelta)) {
                return saldoAnterior.add(node.get(campoDelta).decimalValue());
            }
        }
        if (node.hasNonNull("qtd")) {
            return node.get("qtd").decimalValue();
        }
        return saldoAnterior;
    }

    private void validarPendente(Inventory inventory) {
        if (!"PENDENTE".equalsIgnoreCase(inventory.status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este inventário já foi processado.");
        }
    }
}
