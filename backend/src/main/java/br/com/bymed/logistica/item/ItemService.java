package br.com.bymed.logistica.item;

import br.com.bymed.logistica.audit.AuditLog;
import br.com.bymed.logistica.audit.AuditLogRepository;
import br.com.bymed.logistica.category.Category;
import br.com.bymed.logistica.category.CategoryRepository;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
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
import java.util.List;
import java.util.Locale;

@Service
public class ItemService {

    private final ItemRepository itemRepository;
    private final CategoryRepository categoryRepository;
    private final MovementRepository movementRepository;
    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public ItemService(
            ItemRepository itemRepository,
            CategoryRepository categoryRepository,
            MovementRepository movementRepository,
            AuditLogRepository auditLogRepository,
            ObjectMapper objectMapper) {
        this.itemRepository = itemRepository;
        this.categoryRepository = categoryRepository;
        this.movementRepository = movementRepository;
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<Item> listar() {
        return itemRepository.findByAtivoTrue();
    }

    @Transactional(readOnly = true)
    public Item buscar(Long id) {
        return itemRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Item não encontrado."));
    }

    @Transactional
    public Item criar(ItemRequest request, String usuario) {

        if (request.nome() == null || request.nome().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Informe o nome do item.");
        }

        if (request.categoriaId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Selecione a categoria.");
        }

        String letras = normalizar(request.letras());

        if (letras.length() != 3) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Informe exatamente 3 caracteres para o código interno.");
        }

        Category categoria = categoryRepository.findById(request.categoriaId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Categoria inválida."));

        String codigo = normalizar(categoria.getDigitos()) + letras;

        if (itemRepository.existsByCodigoInterno(codigo)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Código interno " + codigo + " já existe.");
        }

        String especificacao =
                "montagem".equalsIgnoreCase(request.especificacao())
                        ? "montagem" : "produto";

        Item item = new Item();

        item.nome = request.nome().trim();
        item.categoria = categoria;
        item.codigoInterno = codigo;
        item.valorComercial = valorOuZero(request.valorComercial());
        item.imagemUrl = request.imagemUrl();
        item.estoqueMinimo = valorOuZero(request.estoqueMinimo());
        item.entradas = BigDecimal.ZERO;
        item.saidas = BigDecimal.ZERO;
        item.quantidadeEstoque = BigDecimal.ZERO;
        item.quantidadeDefeito = BigDecimal.ZERO;
        item.quantidadeReservada = BigDecimal.ZERO;
        item.especificacao = especificacao;
        item.custoMontagem = "montagem".equals(especificacao)
                ? valorOuZero(request.custoMontagem()) : null;
        item.limiteCriticoPct = request.limiteCriticoPct() != null
                ? request.limiteCriticoPct() : new BigDecimal("50");
        item.limiteBomPct = request.limiteBomPct() != null
                ? request.limiteBomPct() : new BigDecimal("100");
        item.ativo = true;
        item.createdAt = LocalDateTime.now();
        item.createdBy = usuario;

        Item salvo = itemRepository.save(item);

        registrarAuditoria(usuario, "createItem",
                "Item criado: " + salvo.codigoInterno);

        return salvo;
    }

    @Transactional
    public Item atualizar(Long id, ItemRequest request, String usuario) {

        Item item = buscar(id);

        if (request.nome() != null && !request.nome().isBlank()) {
            item.nome = request.nome().trim();
        }

        if (request.categoriaId() != null || request.letras() != null) {

            Long categoriaId = request.categoriaId() != null
                    ? request.categoriaId() : item.categoria.getId();

            Category categoria = categoryRepository.findById(categoriaId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Categoria inválida."));

            String letras = request.letras() != null
                    ? normalizar(request.letras())
                    : normalizar(item.codigoInterno.substring(
                            item.codigoInterno.length() - 3));

            if (letras.length() != 3) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Informe exatamente 3 caracteres.");
            }

            String codigo = normalizar(categoria.getDigitos()) + letras;

            itemRepository.findByCodigoInterno(codigo)
                    .filter(outro -> !outro.id.equals(id))
                    .ifPresent(outro -> {
                        throw new ResponseStatusException(
                                HttpStatus.CONFLICT,
                                "Código interno já utilizado.");
                    });

            item.categoria = categoria;
            item.codigoInterno = codigo;
        }

        if (request.valorComercial() != null) {
            item.valorComercial = request.valorComercial();
        }

        if (request.imagemUrl() != null) {
            item.imagemUrl = request.imagemUrl();
        }

        if (request.estoqueMinimo() != null) {
            item.estoqueMinimo = request.estoqueMinimo();
        }

        if (request.especificacao() != null) {
            if (!request.especificacao().equals("produto")
                    && !request.especificacao().equals("montagem")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Especificação inválida.");
            }
            item.especificacao = request.especificacao();
        }

        if (request.custoMontagem() != null) {
            item.custoMontagem = request.custoMontagem();
        }

        if (request.limiteCriticoPct() != null) {
            item.limiteCriticoPct = request.limiteCriticoPct();
        }

        if (request.limiteBomPct() != null) {
            item.limiteBomPct = request.limiteBomPct();
        }

        Item salvo = itemRepository.save(item);

        registrarAuditoria(usuario, "updateItem",
                "Item atualizado: " + salvo.codigoInterno);

        return salvo;
    }

    @Transactional
    public void excluir(Long id, String usuario) {

        Item item = buscar(id);

        if (valorOuZero(item.quantidadeEstoque).compareTo(BigDecimal.ZERO) > 0
                || valorOuZero(item.quantidadeDefeito).compareTo(BigDecimal.ZERO) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Item só pode ser excluído sem saldo em estoque.");
        }

        boolean possuiMovimentacao = movementRepository.findAll()
                .stream()
                .anyMatch(movimento -> contemItem(movimento, item));

        if (possuiMovimentacao) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Item possui movimentações vinculadas e não pode ser excluído.");
        }

        itemRepository.delete(item);

        registrarAuditoria(usuario, "deleteItem",
                "Item excluído: " + item.codigoInterno);
    }

    @Transactional
    public void reclassificar(Long id, String especificacao, String usuario) {

        if (!"produto".equals(especificacao)
                && !"montagem".equals(especificacao)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Especificação inválida.");
        }

        Item item = buscar(id);
        item.especificacao = especificacao;

        for (Movement movimento : movementRepository.findAll()) {

            JsonNode original = movimento.itensJson;

            if (original == null || !original.isArray()) {
                continue;
            }

            ArrayNode itens = (ArrayNode) original.deepCopy();
            boolean alterado = false;

            for (JsonNode node : itens) {

                if (!(node instanceof ObjectNode objeto)) {
                    continue;
                }

                boolean mesmoId = objeto.has("item_id")
                        && objeto.get("item_id").asText().equals(id.toString());

                boolean mesmoCodigo = objeto.has("codigo")
                        && objeto.get("codigo").asText().equals(item.codigoInterno);

                if (mesmoId || mesmoCodigo) {
                    objeto.put("especificacao", especificacao);
                    alterado = true;
                }
            }

            if (alterado) {
                movimento.itensJson = itens;
                movementRepository.save(movimento);
            }
        }

        registrarAuditoria(usuario, "reclassifyItem",
                "Item " + id + " reclassificado para " + especificacao);
    }

    private boolean contemItem(Movement movimento, Item item) {

        JsonNode itens = movimento.itensJson;

        if (itens == null || !itens.isArray()) {
            return false;
        }

        for (JsonNode node : itens) {

            String itemId = node.path("item_id").asText("");
            String codigo = node.path("codigo").asText("");

            if (itemId.equals(item.id.toString())
                    || codigo.equals(item.codigoInterno)) {
                return true;
            }
        }

        return false;
    }

    private String normalizar(String valor) {
        if (valor == null) return "";

        return valor.replaceAll("[^A-Za-z0-9]", "")
                .toUpperCase(Locale.ROOT);
    }

    private BigDecimal valorOuZero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private void registrarAuditoria(
            String usuario, String acao, String detalhe) {

        AuditLog log = new AuditLog();
        log.usuario = usuario;
        log.acao = acao;
        log.detalhe = objectMapper.valueToTree(
                java.util.Map.of("descricao", detalhe));

        auditLogRepository.save(log);
    }
}
