package br.com.bymed.logistica.item;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.category.Category;
import br.com.bymed.logistica.category.CategoryRepository;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Implementa as regras de negócio relacionadas a `ItemImport`.
 */
@Service
public class ItemImportService {

    private final ItemRepository itemRepository;
    private final CategoryRepository categoryRepository;
    private final AuditEventPublisher auditPublisher;

    public ItemImportService(
        ItemRepository itemRepository,
        CategoryRepository categoryRepository,
        AuditEventPublisher auditPublisher
    ) {
        this.itemRepository = itemRepository;
        this.categoryRepository = categoryRepository;
        this.auditPublisher = auditPublisher;
    }

    @Transactional
    public Map<String, Object> importar(
        List<Map<String, Object>> linhas,
        String usuario
    ) {
        if (linhas == null || linhas.isEmpty()) {
            throw erro("A planilha não possui registros para importar.");
        }

        if (linhas.size() > 2000) {
            throw erro("O limite é de 2.000 itens por importação.");
        }

        List<Category> categorias = categoryRepository.findAll();
        Set<String> codigosParaBuscar = new HashSet<>();
        for (Map<String, Object> linha : linhas) {
            if (linha == null || linha.isEmpty()) continue;
            String codigo = texto(linha, "codigo_interno", "codigo interno", "codigo", "cod interno")
                .toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
            if (!codigo.isBlank()) codigosParaBuscar.add(codigo);
        }
        Map<String, Item> itensExistentes = new HashMap<>();
        if (!codigosParaBuscar.isEmpty()) {
            itemRepository.findByCodigoInternoIn(codigosParaBuscar)
                .forEach(item -> itensExistentes.put(item.codigoInterno, item));
        }
        Set<String> codigosPlanilha = new HashSet<>();

        int criados = 0;
        int atualizados = 0;
        int numeroLinha = 1;

        for (Map<String, Object> linha : linhas) {
            numeroLinha++;

            if (linha == null || linha.isEmpty()) {
                continue;
            }

            String nome = texto(linha, "nome", "produto", "item", "nome do item");
            if (nome.isBlank()) {
                throw erro("Linha " + numeroLinha + ": nome do item não informado.");
            }

            String codigo = texto(
                linha,
                "codigo_interno",
                "codigo interno",
                "codigo",
                "cod interno"
            ).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");

            if (codigo.isBlank()) {
                throw erro("Linha " + numeroLinha + ": código interno não informado.");
            }

            if (!codigosPlanilha.add(codigo)) {
                throw erro("Linha " + numeroLinha + ": código duplicado na planilha: " + codigo);
            }

            Category categoria = localizarOuCriarCategoria(
                linha,
                categorias,
                codigo,
                usuario,
                numeroLinha
            );

            String digitos = categoria.getDigitos()
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]", "");

            if (!codigo.startsWith(digitos) || codigo.length() <= digitos.length()) {
                throw erro(
                    "Linha " + numeroLinha
                    + ": o código " + codigo
                    + " não corresponde à categoria " + categoria.getNome()
                    + " (" + digitos + ")."
                );
            }

            Item item = itensExistentes.get(codigo);
            boolean novo = item == null;

            if (novo) {
                item = new Item();
                item.createdBy = usuario;
            }

            item.nome = nome.trim();
            item.categoria = categoria;
            item.codigoInterno = codigo;

            item.valorComercial = decimal(
                linha, BigDecimal.ZERO,
                "valor_comercial", "valor comercial", "preco", "valor"
            );

            item.imagemUrl = textoNulo(
                linha, "imagem_url", "imagem url", "url imagem", "imagem"
            );

            item.estoqueMinimo = decimal(
                linha, BigDecimal.ZERO,
                "estoque_minimo", "estoque minimo", "minimo", "estoque min"
            );

            item.especificacao = especificacao(
                texto(linha, "especificacao", "especificação", "tipo")
            );

            item.custoMontagem = decimalNulo(
                linha, "custo_montagem", "custo montagem"
            );

            if (!"montagem".equals(item.especificacao)) {
                item.custoMontagem = null;
            }

            item.limiteCriticoPct = decimal(
                linha, new BigDecimal("30"),
                "limite_critico_pct", "limite critico pct", "limite critico"
            );

            item.limiteBomPct = decimal(
                linha, new BigDecimal("70"),
                "limite_bom_pct", "limite bom pct", "limite bom"
            );

            item.ativo = booleano(linha, true, "ativo", "status");

            // Saldos históricos da planilha: importados diretamente,
            // sem criar movimentações fictícias.
            item.entradas = decimal(
                linha, BigDecimal.ZERO, "entradas", "total entradas"
            );

            item.saidas = decimal(
                linha, BigDecimal.ZERO, "saidas", "saídas", "total saidas"
            );

            item.quantidadeEstoque = decimal(
                linha, BigDecimal.ZERO,
                "qtd_estoque", "quantidade estoque", "estoque atual", "estoque"
            );

            item.quantidadeDefeito = decimal(
                linha, BigDecimal.ZERO,
                "qtd_defeito", "quantidade defeito", "defeitos", "avarias"
            );

            item.quantidadeReservada = decimal(
                linha, BigDecimal.ZERO,
                "qtd_reservada", "quantidade reservada", "reservado"
            );

            item.ultimaMovimentacao = data(
                valor(linha, "ultima_movimentacao", "ultima movimentacao", "ultima movimentação")
            );

            itemRepository.save(item);

            if (novo) {
                criados++;
            } else {
                atualizados++;
            }
        }

        itemRepository.flush();

        auditPublisher.publicar(
            "ITEMS_IMPORTED",
            Map.of(
                "recebidos", linhas.size(),
                "criados", criados,
                "atualizados", atualizados
            )
        );

        return Map.of(
            "recebidos", linhas.size(),
            "criados", criados,
            "atualizados", atualizados,
            "mensagem", "Importação concluída."
        );
    }

    private Category localizarOuCriarCategoria(
        Map<String, Object> linha,
        List<Category> categorias,
        String codigo,
        String usuario,
        int numeroLinha
    ) {
        String nomeOriginal = texto(
            linha, "categoria_nome", "categoria", "nome_categoria"
        ).trim();

        String nomeNormalizado = normalizar(nomeOriginal);

        // 1. Reutiliza a categoria pelo nome, quando já existe.
        if (!nomeNormalizado.isBlank()) {
            for (Category categoria : categorias) {
                if (normalizar(categoria.getNome()).equals(nomeNormalizado)) {
                    return categoria;
                }
            }

            // 2. Categoria nova: utiliza o prefixo do código do item.
            if (codigo.length() <= 2) {
                throw erro(
                    "Linha " + numeroLinha
                    + ": o código " + codigo
                    + " precisa ter pelo menos 3 caracteres para criar a categoria "
                    + nomeOriginal + "."
                );
            }

            String digitos = codigo.substring(0, 2).toUpperCase(Locale.ROOT);

            // Não permite associar o prefixo a duas categorias diferentes.
            for (Category existente : categorias) {
                String digitosExistentes = existente.getDigitos()
                    .toUpperCase(Locale.ROOT)
                    .replaceAll("[^A-Z0-9]", "");

                if (digitos.equals(digitosExistentes)) {
                    throw erro(
                        "Linha " + numeroLinha
                        + ": não foi possível criar a categoria "
                        + nomeOriginal
                        + ". O identificador " + digitos
                        + " já pertence à categoria "
                        + existente.getNome() + "."
                    );
                }
            }

            Category nova = Category.novaCategoria(
                nomeOriginal,
                digitos,
                usuario
            );

            nova = categoryRepository.save(nova);
            categorias.add(nova);

            auditPublisher.publicar(
                AuditActions.CATEGORY_CREATED,
                Map.of(
                    "id", nova.getId(),
                    "digitos", nova.getDigitos(),
                    "origem", "importacao"
                )
            );

            return nova;
        }

        // 3. Sem nome de categoria, tenta identificar pelo prefixo do código.
        if (codigo.length() > 2) {
            String prefixo = codigo.substring(0, 2);

            for (Category categoria : categorias) {
                if (categoria.getDigitos().equalsIgnoreCase(prefixo)) {
                    return categoria;
                }
            }
        }

        // 4. Último recurso: ID antigo da planilha.
        String idTexto = texto(linha, "categoria_id", "id_categoria");

        if (!idTexto.isBlank()) {
            try {
                Long id = new BigDecimal(idTexto).longValueExact();

                for (Category categoria : categorias) {
                    if (categoria.getId().equals(id)) {
                        return categoria;
                    }
                }
            } catch (RuntimeException ignored) {
                // O ID antigo pode não existir neste banco.
            }
        }

        throw erro(
            "Linha " + numeroLinha
            + ": não foi possível identificar a categoria. "
            + "Informe o nome da categoria ou um código interno válido."
        );
    }

    private Object valor(Map<String, Object> linha, String... nomes) {
        for (Map.Entry<String, Object> entry : linha.entrySet()) {
            String chave = normalizar(entry.getKey());
            for (String nome : nomes) {
                if (chave.equals(normalizar(nome))) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    private String texto(Map<String, Object> linha, String... nomes) {
        Object valor = valor(linha, nomes);
        return valor == null ? "" : String.valueOf(valor).trim();
    }

    private String textoNulo(Map<String, Object> linha, String... nomes) {
        String valor = texto(linha, nomes);
        return valor.isBlank() ? null : valor;
    }

    private BigDecimal decimal(
        Map<String, Object> linha,
        BigDecimal padrao,
        String... nomes
    ) {
        BigDecimal valor = decimalNulo(linha, nomes);
        return valor == null ? padrao : valor;
    }

    private BigDecimal decimalNulo(Map<String, Object> linha, String... nomes) {
        Object bruto = valor(linha, nomes);
        if (bruto == null || String.valueOf(bruto).isBlank()) {
            return null;
        }

        if (bruto instanceof Number numero) {
            return new BigDecimal(numero.toString());
        }

        String texto = String.valueOf(bruto)
            .replace("R$", "")
            .replace("%", "")
            .replaceAll("\\s", "");

        if (texto.contains(",") && texto.contains(".")) {
            texto = texto.replace(".", "").replace(",", ".");
        } else if (texto.contains(",")) {
            texto = texto.replace(",", ".");
        }

        try {
            return new BigDecimal(texto);
        } catch (NumberFormatException ex) {
            throw erro("Valor numérico inválido na planilha: " + bruto);
        }
    }

    private boolean booleano(
        Map<String, Object> linha,
        boolean padrao,
        String... nomes
    ) {
        Object bruto = valor(linha, nomes);
        if (bruto == null || String.valueOf(bruto).isBlank()) {
            return padrao;
        }

        String valor = normalizar(String.valueOf(bruto));
        return !(valor.equals("false")
            || valor.equals("0")
            || valor.equals("nao")
            || valor.equals("inativo")
            || valor.equals("inativa"));
    }

    private String especificacao(String valor) {
        return "montagem".equalsIgnoreCase(valor.trim())
            ? "montagem"
            : "produto";
    }

    private LocalDateTime data(Object bruto) {
        if (bruto == null || String.valueOf(bruto).isBlank()) {
            return null;
        }

        if (bruto instanceof Date date) {
            return new java.sql.Timestamp(date.getTime()).toLocalDateTime();
        }

        String valor = String.valueOf(bruto).trim();

        try {
            return LocalDateTime.parse(valor);
        } catch (RuntimeException ignored) {
            // Continua tentando outros formatos.
        }

        try {
            return OffsetDateTime.parse(valor)
                .atZoneSameInstant(ZoneId.of("America/Sao_Paulo"))
                .toLocalDateTime();
        } catch (RuntimeException ignored) {
            // Tenta formatos comuns de planilhas.
        }

        List<DateTimeFormatter> formatos = new ArrayList<>();
        formatos.add(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        formatos.add(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        formatos.add(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        for (DateTimeFormatter formato : formatos) {
            try {
                if (valor.length() <= 10) {
                    return LocalDate.parse(valor, formato).atStartOfDay();
                }
                return LocalDateTime.parse(valor, formato);
            } catch (RuntimeException ignored) {
                // Tenta o próximo formato.
            }
        }

        try {
            return LocalDate.parse(valor).atStartOfDay();
        } catch (RuntimeException ex) {
            throw erro("Data de última movimentação inválida: " + valor);
        }
    }

    private String normalizar(String valor) {
        if (valor == null) return "";
        return Normalizer.normalize(valor, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .trim()
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]", "");
    }

    private ResponseStatusException erro(String mensagem) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensagem);
    }
}
