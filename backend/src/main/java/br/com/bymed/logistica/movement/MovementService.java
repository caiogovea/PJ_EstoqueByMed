package br.com.bymed.logistica.movement;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.movement.dto.ManualEntryRequest;
import br.com.bymed.logistica.security.CurrentUserContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Implementa as regras de negócio relacionadas a `Movement`.
 */
@Service
public class MovementService {

    private final MovementRepository repository;
    private final ItemRepository itemRepository;
    private final CurrentUserContext currentUserContext;
    private final AuditEventPublisher auditPublisher;
    private final ObjectMapper objectMapper;

    public MovementService(
        MovementRepository repository,
        ItemRepository itemRepository,
        CurrentUserContext currentUserContext,
        AuditEventPublisher auditPublisher,
        ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.itemRepository = itemRepository;
        this.currentUserContext = currentUserContext;
        this.auditPublisher = auditPublisher;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public Page<Movement> listar(String tipo, String pedidoNumero, String barcode, boolean incluirEstornadas, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 200));
        if (barcode != null && !barcode.isBlank()) return repository.findByBarcodeOrderByCreatedAtDesc(barcode.trim(), pageable);
        if (pedidoNumero != null && !pedidoNumero.isBlank()) return repository.findByPedidoNumeroOrderByCreatedAtDesc(pedidoNumero.trim(), pageable);
        if (tipo != null && !tipo.isBlank()) return repository.findByTipoIgnoreCaseOrderByCreatedAtDesc(tipo.trim(), pageable);
        return incluirEstornadas
            ? repository.findAllByOrderByCreatedAtDesc(pageable)
            : repository.findByEstornadaFalseOrderByCreatedAtDesc(pageable);
    }

    @Transactional(readOnly = true)
    public Movement buscar(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movimentação não encontrada."));
    }

    @Transactional
    public Movement registrarEntradaManual(ManualEntryRequest request) {
        String classeNorm = normalizarClasse(request.classe());
        Item item = localizarItemComLock(request.itemId(), request.codigo());
        BigDecimal qtd = request.quantidade();
        LocalDateTime agora = LocalDateTime.now();

        if ("Avaria".equals(classeNorm)) {
            item.quantidadeDefeito = nz(item.quantidadeDefeito).add(qtd);
        } else {
            item.quantidadeEstoque = nz(item.quantidadeEstoque).add(qtd);
            item.entradas = nz(item.entradas).add(qtd);
        }
        item.ultimaMovimentacao = agora;
        itemRepository.save(item);

        ArrayNode itensJson = objectMapper.createArrayNode();
        ObjectNode linha = objectMapper.createObjectNode();
        linha.put("item_id", item.id);
        linha.put("codigo", item.codigoInterno);
        linha.put("nome", item.nome);
        linha.put("qtd", qtd);
        linha.put("especificacao", item.especificacao == null ? "" : item.especificacao);
        itensJson.add(linha);

        Movement mov = new Movement();
        mov.tipo = "entrada";
        mov.classe = classeNorm;
        mov.origem = "Entrada Manual (" + classeNorm + ")";
        mov.pedidoNumero = request.pedidoNumero() != null && !request.pedidoNumero().isBlank() ? request.pedidoNumero().trim() : null;
        mov.motivo = request.motivo() != null && !request.motivo().isBlank() ? request.motivo().trim() : classeNorm;
        mov.itensJson = itensJson;
        mov.userId = currentUserContext.currentUserIdOrNull();
        mov.estornada = false;
        mov.detalhes = objectMapper.valueToTree(Map.of("classe", classeNorm, "codigo", item.codigoInterno, "qtd", qtd));

        Movement saved = repository.save(mov);
        auditPublisher.publicar("MANUAL_ENTRY_CREATED", Map.of("movementId", saved.id, "classe", classeNorm, "itemId", item.id, "qtd", qtd));
        return saved;
    }

    @Transactional
    public Movement estornar(Long id, String motivo) {
        Movement original = buscar(id);
        if (Boolean.TRUE.equals(original.estornada)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta movimentação já foi estornada.");
        }
        if ("estorno".equalsIgnoreCase(original.tipo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Não é possível estornar um registro de estorno.");
        }

        List<JsonNode> linhas = new ArrayList<>();
        SortedSet<Long> itemIds = new TreeSet<>();
        if (original.itensJson != null && original.itensJson.isArray()) {
            for (JsonNode node : original.itensJson) {
                linhas.add(node);
                if (node.hasNonNull("item_id")) itemIds.add(node.get("item_id").asLong());
            }
        }
        if (!itemIds.isEmpty()) itemRepository.findAllByIdForUpdate(itemIds);

        boolean ehSaida = "saida".equalsIgnoreCase(original.tipo);
        boolean ehAvaria = "Avaria".equalsIgnoreCase(original.classe);
        LocalDateTime agora = LocalDateTime.now();
        ArrayNode itensEstornados = objectMapper.createArrayNode();

        for (JsonNode node : linhas) {
            if (!node.hasNonNull("item_id")) continue;
            Item item = itemRepository.findById(node.get("item_id").asLong())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item não encontrado para estorno."));
            BigDecimal qtd = node.path("qtd").decimalValue().abs();
            if (qtd.compareTo(BigDecimal.ZERO) <= 0) continue;

            if (ehSaida) {
                item.quantidadeEstoque = nz(item.quantidadeEstoque).add(qtd);
                BigDecimal novasSaidas = nz(item.saidas).subtract(qtd);
                item.saidas = novasSaidas.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : novasSaidas;
            } else if (ehAvaria) {
                if (nz(item.quantidadeDefeito).compareTo(qtd) < 0) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Saldo de defeito insuficiente para estornar " + item.codigoInterno);
                }
                item.quantidadeDefeito = nz(item.quantidadeDefeito).subtract(qtd);
            } else {
                if (item.getEstoqueDisponivel().compareTo(qtd) < 0) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Saldo disponível insuficiente para estornar " + item.codigoInterno);
                }
                item.quantidadeEstoque = nz(item.quantidadeEstoque).subtract(qtd);
                BigDecimal novasEntradas = nz(item.entradas).subtract(qtd);
                item.entradas = novasEntradas.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : novasEntradas;
            }

            item.ultimaMovimentacao = agora;
            itemRepository.save(item);

            ObjectNode copy = (ObjectNode) node.deepCopy();
            copy.put("qtd", ehSaida ? qtd : qtd.negate());
            itensEstornados.add(copy);
        }

        original.estornada = true;
        repository.save(original);

        Movement estorno = new Movement();
        estorno.tipo = "estorno";
        estorno.classe = "Estorno " + original.classe;
        estorno.origem = "Estorno #" + original.id;
        estorno.barcode = original.barcode;
        estorno.pedidoNumero = original.pedidoNumero;
        estorno.movimentacaoOrigemId = original.id;
        estorno.referenciaId = original.referenciaId;
        estorno.motivo = (motivo != null && !motivo.isBlank()) ? motivo.trim() : "Estorno da movimentação #" + original.id;
        estorno.itensJson = itensEstornados;
        estorno.userId = currentUserContext.currentUserIdOrNull();
        estorno.estornada = false;
        estorno.detalhes = objectMapper.valueToTree(Map.of("movimentacao_origem_id", original.id, "tipo_original", original.tipo));

        Movement saved = repository.save(estorno);
        auditPublisher.publicar(AuditActions.MOVEMENT_REVERSED, Map.of("originalId", original.id, "estornoId", saved.id));
        return saved;
    }

    private Item localizarItemComLock(Long itemId, String codigo) {
        if (itemId != null) {
            return itemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item não encontrado."));
        }
        if (codigo != null && !codigo.isBlank()) {
            Item found = itemRepository.findByCodigoInterno(codigo.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item não encontrado pelo código: " + codigo));
            return itemRepository.findByIdForUpdate(found.id).orElse(found);
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe item_id ou codigo do item.");
    }

    private String normalizarClasse(String raw) {
        String v = raw.trim().toLowerCase(Locale.ROOT);
        if (v.contains("retorn")) return "Retorno";
        if (v.contains("avari")) return "Avaria";
        if (v.contains("inclus")) return "Inclusao";
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Classe inválida. Use Retorno, Avaria ou Inclusao.");
    }

    private BigDecimal nz(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }
}
