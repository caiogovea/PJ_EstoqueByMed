package br.com.bymed.logistica.entry;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
import br.com.bymed.logistica.security.CurrentUserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Implementa as regras de negócio relacionadas a `NFEntry`.
 */
@Service
public class NFEntryService {

    private final NFEntryRepository nfEntryRepository;
    private final ItemRepository itemRepository;
    private final MovementRepository movementRepository;
    private final CurrentUserContext currentUserContext;
    private final AuditEventPublisher auditPublisher;
    private final ObjectMapper objectMapper;

    public NFEntryService(
        NFEntryRepository nfEntryRepository,
        ItemRepository itemRepository,
        MovementRepository movementRepository,
        CurrentUserContext currentUserContext,
        AuditEventPublisher auditPublisher,
        ObjectMapper objectMapper
    ) {
        this.nfEntryRepository = nfEntryRepository;
        this.itemRepository = itemRepository;
        this.movementRepository = movementRepository;
        this.currentUserContext = currentUserContext;
        this.auditPublisher = auditPublisher;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<NFEntryResponse> listar() {
        return nfEntryRepository.findAll().stream().map(NFEntryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public NFEntryResponse buscar(Long id) { return NFEntryResponse.from(obterEntrada(id)); }

    @Transactional(readOnly = true)
    public List<NFEntryResponse> listarPorItem(Long itemId) {
        return nfEntryRepository.findByItemIdOrderByCreatedAtDesc(itemId).stream().map(NFEntryResponse::from).toList();
    }

    @Transactional
    public NFEntryResponse registrar(NFEntryRequest request) {
        Item item = itemRepository.findByIdForUpdate(request.itemId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item não encontrado."));

        BigDecimal quantidade = request.quantidade();
        if (quantidade == null || quantidade.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantidade inválida.");
        }
        if (request.numeroNf() == null || request.numeroNf().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Número da NF obrigatório.");
        }

        LocalDateTime agora = LocalDateTime.now();
        Long userId = currentUserContext.currentUserIdOrNull();

        NFEntry entrada = new NFEntry();
        entrada.item = item;
        entrada.codigoInterno = item.codigoInterno;
        entrada.numeroNf = request.numeroNf().trim();
        entrada.chaveNf = request.chaveNf();
        entrada.quantidade = quantidade;
        entrada.fornecedor = request.fornecedor();
        entrada.dataRecebida = request.dataRecebida() != null ? request.dataRecebida() : LocalDate.now();
        entrada.userId = userId;
        entrada.estornada = false;
        entrada = nfEntryRepository.save(entrada);

        item.quantidadeEstoque = valorOuZero(item.quantidadeEstoque).add(quantidade);
        item.entradas = valorOuZero(item.entradas).add(quantidade);
        item.ultimaMovimentacao = agora;
        itemRepository.save(item);

        Movement movimento = new Movement();
        movimento.tipo = "entrada_nf";
        movimento.classe = "NF";
        movimento.origem = "Entrada NF";
        movimento.motivo = "Entrada NF " + entrada.numeroNf;
        movimento.referenciaId = entrada.id;
        movimento.userId = userId;
        movimento.estornada = false;
        movimento.itensJson = objectMapper.valueToTree(List.of(new ItemMovement(item.id, item.codigoInterno, item.nome, quantidade)));
        movimento.detalhes = objectMapper.valueToTree(request);
        movementRepository.save(movimento);

        auditPublisher.publicar(AuditActions.NF_ENTRY_CREATED, Map.of("entryId", entrada.id, "numeroNf", entrada.numeroNf));
        return NFEntryResponse.from(entrada);
    }

    @Transactional
    public NFEntryResponse estornar(Long id) {
        NFEntry entrada = nfEntryRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entrada NF não encontrada."));

        if (Boolean.TRUE.equals(entrada.estornada)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta entrada de NF já foi estornada.");
        }

        Item item = itemRepository.findByIdForUpdate(entrada.item.id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item não encontrado."));

        BigDecimal qtd = valorOuZero(entrada.quantidade);
        if (item.getEstoqueDisponivel().compareTo(qtd) < 0) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Saldo disponível insuficiente para estornar esta NF (parte do lote já foi reservada ou expedida)."
            );
        }

        LocalDateTime agora = LocalDateTime.now();
        Long userId = currentUserContext.currentUserIdOrNull();

        item.quantidadeEstoque = valorOuZero(item.quantidadeEstoque).subtract(qtd);
        BigDecimal novasEntradas = valorOuZero(item.entradas).subtract(qtd);
        item.entradas = novasEntradas.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : novasEntradas;
        item.ultimaMovimentacao = agora;
        itemRepository.save(item);

        entrada.estornada = true;
        nfEntryRepository.save(entrada);

        Long origemId = movementRepository
            .findFirstByTipoAndReferenciaIdAndEstornadaFalse("entrada_nf", entrada.id)
            .map(orig -> {
                orig.estornada = true;
                movementRepository.save(orig);
                return orig.id;
            })
            .orElse(null);

        Movement estorno = new Movement();
        estorno.tipo = "estorno";
        estorno.classe = "Estorno NF";
        estorno.origem = "Estorno NF " + entrada.numeroNf;
        estorno.motivo = "Estorno da Entrada NF " + entrada.numeroNf;
        estorno.referenciaId = entrada.id;
        estorno.movimentacaoOrigemId = origemId;
        estorno.userId = userId;
        estorno.estornada = false;
        estorno.itensJson = objectMapper.valueToTree(List.of(new ItemMovement(item.id, item.codigoInterno, item.nome, qtd.negate())));
        estorno.detalhes = objectMapper.valueToTree(Map.of("nf_entry_id", entrada.id, "numero_nf", entrada.numeroNf));
        movementRepository.save(estorno);

        auditPublisher.publicar(AuditActions.MOVEMENT_REVERSED, Map.of("nfEntryId", entrada.id, "numeroNf", entrada.numeroNf));
        return NFEntryResponse.from(entrada);
    }

    private NFEntry obterEntrada(Long id) {
        return nfEntryRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entrada NF não encontrada."));
    }

    private BigDecimal valorOuZero(BigDecimal valor) { return valor != null ? valor : BigDecimal.ZERO; }

    /**
     * Transporta os dados de `ItemMovement` como um valor imutável.
     */
    private record ItemMovement(Long item_id, String codigo, String nome, BigDecimal qtd) {}
}
