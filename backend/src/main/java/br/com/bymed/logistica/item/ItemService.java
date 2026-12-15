package br.com.bymed.logistica.item;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.category.Category;
import br.com.bymed.logistica.category.CategoryRepository;
import br.com.bymed.logistica.item.dto.ItemRequest;
import br.com.bymed.logistica.item.dto.ItemResponse;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Implementa as regras de negócio relacionadas a `Item`.
 */
@Service
public class ItemService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final ItemRepository itemRepository;
    private final CategoryRepository categoryRepository;
    private final MovementRepository movementRepository;
    private final AuditEventPublisher auditPublisher;
    private final ObjectMapper objectMapper;

    public ItemService(
        ItemRepository itemRepository,
        CategoryRepository categoryRepository,
        MovementRepository movementRepository,
        AuditEventPublisher auditPublisher,
        ObjectMapper objectMapper
    ) {
        this.itemRepository = itemRepository;
        this.categoryRepository = categoryRepository;
        this.movementRepository = movementRepository;
        this.auditPublisher = auditPublisher;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<ItemResponse> listar(String termo) {
        List<Item> itens = termo == null || termo.isBlank()
            ? itemRepository.findByAtivoTrue()
            : itemRepository.pesquisar(termo.trim());

        return itens.stream().map(ItemResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ItemResponse buscar(Long id) {
        return ItemResponse.from(buscarEntidade(id));
    }

    @Transactional
    public ItemResponse criar(ItemRequest request, String usuario) {
        validarNome(request.nome());
        validarValoresNaoNegativos(request);

        if (request.categoriaId() == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Selecione a categoria."
            );
        }

        Category categoria = buscarCategoria(request.categoriaId());
        String letras = normalizar(request.letras());

        if (letras.length() != 3) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Informe exatamente 3 caracteres para o código interno."
            );
        }

        String codigo = normalizar(categoria.getDigitos()) + letras;
        validarCodigoDisponivel(codigo, null);

        String especificacao = normalizarEspecificacao(request.especificacao());

        Item item = new Item();
        item.nome = request.nome().trim();
        item.categoria = categoria;
        item.codigoInterno = codigo;
        item.valorComercial = valorOuZero(request.valorComercial());
        item.imagemUrl = request.imagemUrl();
        item.estoqueMinimo = valorOuZero(request.estoqueMinimo());
        item.entradas = ZERO;
        item.saidas = ZERO;
        item.quantidadeEstoque = ZERO;
        item.quantidadeDefeito = ZERO;
        item.quantidadeReservada = ZERO;
        item.especificacao = especificacao;
        item.custoMontagem = "montagem".equals(especificacao)
            ? valorOuZero(request.custoMontagem())
            : null;
        item.limiteCriticoPct = request.limiteCriticoPct() != null
            ? request.limiteCriticoPct() : new BigDecimal("50");
        item.limiteBomPct = request.limiteBomPct() != null
            ? request.limiteBomPct() : new BigDecimal("100");
        item.ativo = true;
        item.createdBy = usuario;

        Item salvo = itemRepository.save(item);
        auditPublisher.publicar(AuditActions.ITEM_CREATED, Map.of("id", salvo.id, "codigo", salvo.codigoInterno));
        return ItemResponse.from(salvo);
    }

    @Transactional
    public ItemResponse atualizar(Long id, ItemRequest request) {
        validarValoresNaoNegativos(request);
        Item item = buscarEntidade(id);

        if (request.nome() != null) {
            validarNome(request.nome());
            item.nome = request.nome().trim();
        }

        if (request.categoriaId() != null || request.letras() != null) {
            Category categoria = request.categoriaId() != null
                ? buscarCategoria(request.categoriaId())
                : item.categoria;

            String letras = request.letras() != null
                ? normalizar(request.letras())
                : normalizar(item.codigoInterno.substring(
                    Math.max(0, item.codigoInterno.length() - 3)
                ));

            if (letras.length() != 3) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Informe exatamente 3 caracteres para o código interno."
                );
            }

            String codigo = normalizar(categoria.getDigitos()) + letras;
            validarCodigoDisponivel(codigo, id);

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
            item.especificacao = normalizarEspecificacao(request.especificacao());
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
        if (request.ativo() != null) {
            item.ativo = request.ativo();
        }

        if (!"montagem".equals(item.especificacao)) {
            item.custoMontagem = null;
        }

        Item salvo = itemRepository.save(item);
        auditPublisher.publicar(AuditActions.ITEM_UPDATED, Map.of("id", salvo.id, "codigo", salvo.codigoInterno));
        return ItemResponse.from(salvo);
    }

    @Transactional
    public void excluir(Long id) {
        Item item = buscarEntidade(id);

        if (positivo(item.quantidadeEstoque) || positivo(item.quantidadeDefeito) || positivo(item.quantidadeReservada)) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "O item só pode ser excluído sem saldo físico, defeito ou reserva em estoque."
            );
        }

        String codigo = item.codigoInterno != null ? item.codigoInterno : "";
        boolean possuiMovimentacao = movementRepository.existsByItemReference(item.id, codigo);

        if (possuiMovimentacao) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "O item possui movimentações vinculadas e não pode ser excluído."
            );
        }

        itemRepository.delete(item);
        auditPublisher.publicar(AuditActions.ITEM_DEACTIVATED, Map.of("id", id, "codigo", codigo));
    }

    @Transactional
    public void reclassificar(Long id, String especificacao) {
        if (!"produto".equals(especificacao) && !"montagem".equals(especificacao)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Especificação inválida."
            );
        }

        Item item = buscarEntidade(id);
        item.especificacao = especificacao;

        if (!"montagem".equals(especificacao)) {
            item.custoMontagem = null;
        }

        itemRepository.save(item);

        String codigo = item.codigoInterno != null ? item.codigoInterno : "";
        for (Movement movimento : movementRepository.findAllByItemReference(item.id, codigo)) {
            JsonNode original = movimento.itensJson;

            if (original == null || !original.isArray()) {
                continue;
            }

            ArrayNode atualizados = objectMapper.createArrayNode();
            boolean alterado = false;

            for (JsonNode linha : original) {
                JsonNode copia = linha.deepCopy();

                if (copia instanceof ObjectNode objeto && referenciaLinha(objeto, item)) {
                    objeto.put("especificacao", especificacao);
                    alterado = true;
                }

                atualizados.add(copia);
            }

            if (alterado) {
                movimento.itensJson = atualizados;
                movementRepository.save(movimento);
            }
        }

        auditPublisher.publicar(AuditActions.ITEM_RECLASSIFIED, Map.of("id", id, "especificacao", especificacao));
    }

    private void validarValoresNaoNegativos(ItemRequest r) {
        if (negativo(r.valorComercial()) || negativo(r.estoqueMinimo())
            || negativo(r.custoMontagem()) || negativo(r.limiteCriticoPct())
            || negativo(r.limiteBomPct())) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Valores monetários, estoque mínimo e percentuais não podem ser negativos."
            );
        }
        if (r.limiteCriticoPct() != null && r.limiteBomPct() != null
            && r.limiteCriticoPct().compareTo(r.limiteBomPct()) > 0) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "O limite crítico percentual não pode ser maior que o limite bom."
            );
        }
    }

    private Item buscarEntidade(Long id) {
        return itemRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Item não encontrado."
            ));
    }

    private Category buscarCategoria(Long id) {
        return categoryRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Categoria inválida."
            ));
    }

    private void validarCodigoDisponivel(String codigo, Long idAtual) {
        itemRepository.findByCodigoInterno(codigo).ifPresent(outro -> {
            if (idAtual == null || !outro.id.equals(idAtual)) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Código interno " + codigo + " já existe."
                );
            }
        });
    }

    private void validarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Informe o nome do item."
            );
        }
    }

    private String normalizarEspecificacao(String valor) {
        return "montagem".equalsIgnoreCase(valor) ? "montagem" : "produto";
    }

    private String normalizar(String valor) {
        if (valor == null) return "";
        return valor.replaceAll("[^A-Za-z0-9]", "")
            .toUpperCase(Locale.ROOT);
    }

    private BigDecimal valorOuZero(BigDecimal valor) {
        return valor != null ? valor : ZERO;
    }

    private boolean positivo(BigDecimal valor) {
        return valor != null && valor.compareTo(ZERO) > 0;
    }

    private boolean negativo(BigDecimal valor) {
        return valor != null && valor.compareTo(ZERO) < 0;
    }

    private boolean referenciaLinha(JsonNode linha, Item item) {
        String itemId = linha.path("item_id").asText("");
        String codigo = linha.path("codigo").asText("");

        return String.valueOf(item.id).equals(itemId)
            || (item.codigoInterno != null && item.codigoInterno.equals(codigo));
    }
}
