package br.com.bymed.logistica.category;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.category.dto.CategoryRequest;
import br.com.bymed.logistica.category.dto.CategoryResponse;
import br.com.bymed.logistica.user.UserAccount;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Implementa as regras de negócio relacionadas a `Category`.
 */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final JdbcTemplate jdbcTemplate;
    private final AuditEventPublisher auditPublisher;

    public CategoryService(
        CategoryRepository categoryRepository,
        JdbcTemplate jdbcTemplate,
        AuditEventPublisher auditPublisher
    ) {
        this.categoryRepository = categoryRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.auditPublisher = auditPublisher;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return categoryRepository.findAllByAtivoTrueOrderByNomeAsc().stream().map(CategoryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse findById(Long id) {
        return CategoryResponse.from(findActiveCategory(id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request, UserAccount currentUser) {
        String nome = normalizeName(request.nome());
        String digitos = normalizeCharacters(request.digitos());
        String cor = normalizeColor(request.cor());
        validateCharacters(digitos);

        if (categoryRepository.existsByDigitos(digitos)) {
            throw new IllegalArgumentException("A combinação \"" + digitos + "\" já está em uso. Tente outra.");
        }

        Category category = new Category();
        category.update(nome, digitos, cor);
        category.setCreatedBy(String.valueOf(currentUser.getId()));

        try {
            Category saved = categoryRepository.save(category);
            auditPublisher.publicar(AuditActions.CATEGORY_CREATED, Map.of("id", saved.getId(), "digitos", saved.getDigitos()));
            return CategoryResponse.from(saved);
        } catch (DataIntegrityViolationException exception) {
            throw new IllegalArgumentException("Já existe uma categoria com esses caracteres.");
        }
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = findActiveCategory(id);
        String nome = normalizeName(request.nome());
        String digitos = normalizeCharacters(request.digitos());
        String cor = normalizeColor(request.cor());
        validateCharacters(digitos);

        if (!category.getDigitos().equals(digitos)) {
            if (countLinkedItems(id) > 0) {
                throw new IllegalArgumentException("Não é permitido alterar os caracteres: há itens cadastrados nesta categoria.");
            }
            if (categoryRepository.existsByDigitosAndIdNot(digitos, id)) {
                throw new IllegalArgumentException("A combinação \"" + digitos + "\" já está em uso. Tente outra.");
            }
        }

        category.update(nome, digitos, cor);
        try {
            Category saved = categoryRepository.save(category);
            auditPublisher.publicar(AuditActions.CATEGORY_UPDATED, Map.of("id", saved.getId(), "digitos", saved.getDigitos()));
            return CategoryResponse.from(saved);
        } catch (DataIntegrityViolationException exception) {
            throw new IllegalArgumentException("A combinação de caracteres já está em uso.");
        }
    }

    @Transactional
    public void delete(Long id) {
        Category category = findActiveCategory(id);
        if (countLinkedItems(id) > 0) {
            throw new IllegalArgumentException("Categoria só pode ser excluída se não houver itens vinculados nem saldo.");
        }
        category.deactivate();
        categoryRepository.save(category);
        auditPublisher.publicar(AuditActions.CATEGORY_DEACTIVATED, Map.of("id", id));
    }

    private Category findActiveCategory(Long id) {
        return categoryRepository.findByIdAndAtivoTrue(id)
            .orElseThrow(() -> new EntityNotFoundException("Categoria não encontrada."));
    }

    private long countLinkedItems(Long categoryId) {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM itens WHERE categoria_id = ?", Long.class, categoryId);
        return count == null ? 0 : count;
    }

    private String normalizeCharacters(String value) {
        return value == null ? "" : value.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    }

    private void validateCharacters(String digitos) {
        if (digitos.length() != 2) {
            throw new IllegalArgumentException("Informe exatamente 2 caracteres identificadores (letras ou números).");
        }
    }

    private String normalizeName(String nome) {
        if (nome == null || nome.isBlank()) throw new IllegalArgumentException("Informe o nome da categoria.");
        return nome.trim();
    }

    private String normalizeColor(String cor) {
        if (cor == null || cor.isBlank()) return "#e8ea19";
        String normalized = cor.trim();
        if (!normalized.matches("^#[0-9a-fA-F]{6}$")) {
            throw new IllegalArgumentException("Informe uma cor hexadecimal válida.");
        }
        return normalized.toLowerCase(Locale.ROOT);
    }
}
