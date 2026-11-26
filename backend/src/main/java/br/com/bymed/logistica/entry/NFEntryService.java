package br.com.bymed.logistica.entry;

import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class NFEntryService {

    private final NFEntryRepository nfEntryRepository;
    private final ItemRepository itemRepository;
    private final MovementRepository movementRepository;
    private final ObjectMapper objectMapper;

    public NFEntryService(
            NFEntryRepository nfEntryRepository,
            ItemRepository itemRepository,
            MovementRepository movementRepository,
            ObjectMapper objectMapper
    ) {
        this.nfEntryRepository = nfEntryRepository;
        this.itemRepository = itemRepository;
        this.movementRepository = movementRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<NFEntryResponse> listar() {
        return nfEntryRepository.findAll()
                .stream()
                .map(NFEntryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public NFEntryResponse buscar(Long id) {
        return NFEntryResponse.from(obterEntrada(id));
    }

    @Transactional(readOnly = true)
    public List<NFEntryResponse> listarPorItem(Long itemId) {
        return nfEntryRepository.findByItemIdOrderByCreatedAtDesc(itemId)
                .stream()
                .map(NFEntryResponse::from)
                .toList();
    }

    @Transactional
    public NFEntryResponse registrar(NFEntryRequest request) {
        Item item = itemRepository.findByIdForUpdate(request.itemId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Item não encontrado."
                ));

        BigDecimal quantidade = request.quantidade();

        if (quantidade == null || quantidade.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Quantidade inválida."
            );
        }

        if (request.numeroNf() == null || request.numeroNf().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Número da NF obrigatório."
            );
        }

        LocalDateTime agora = LocalDateTime.now();

        // 1. Registra a entrada da nota fiscal.
        NFEntry entrada = new NFEntry();
        entrada.item = item;
        entrada.codigoInterno = item.codigoInterno;
        entrada.numeroNf = request.numeroNf().trim();
        entrada.chaveNf = request.chaveNf();
        entrada.quantidade = quantidade;
        entrada.fornecedor = request.fornecedor();
        entrada.dataRecebida = request.dataRecebida() != null
                ? request.dataRecebida()
                : LocalDate.now();
        entrada.estornada = false;

        entrada = nfEntryRepository.save(entrada);

        // 2. Atualiza os saldos e indicadores do item.
        item.quantidadeEstoque = valorOuZero(item.quantidadeEstoque)
                .add(quantidade);

        item.entradas = valorOuZero(item.entradas)
                .add(quantidade);

        item.ultimaMovimentacao = agora;

        itemRepository.save(item);

        // 3. Registra a movimentação correspondente.
        Movement movimento = new Movement();
        movimento.tipo = "entrada_nf";
        movimento.classe = "NF";
        movimento.motivo = "Entrada NF " + entrada.numeroNf;
        movimento.referenciaId = entrada.id;
        movimento.estornada = false;

        movimento.itensJson = objectMapper.valueToTree(
                List.of(new ItemMovement(
                        item.id,
                        item.codigoInterno,
                        item.nome,
                        quantidade
                ))
        );

        movimento.detalhes = objectMapper.valueToTree(request);

        movementRepository.save(movimento);

        return NFEntryResponse.from(entrada);
    }

    private NFEntry obterEntrada(Long id) {
        return nfEntryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Entrada NF não encontrada."
                ));
    }

    private BigDecimal valorOuZero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private record ItemMovement(
            Long item_id,
            String codigo,
            String nome,
            BigDecimal qtd
    ) {}
}
