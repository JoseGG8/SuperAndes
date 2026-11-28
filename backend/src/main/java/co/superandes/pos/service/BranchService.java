package co.superandes.pos.service;

import co.superandes.pos.domain.Branch;
import co.superandes.pos.dto.BranchResponse;
import co.superandes.pos.repository.BranchRepository;
import co.superandes.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Servicio público de consulta de sucursales del módulo POS.
 */
@Service
public class BranchService {

    private final BranchRepository branchRepository;

    public BranchService(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    @Transactional(readOnly = true)
    public List<BranchResponse> list() {
        return branchRepository.findAllByOrderByIdAsc().stream()
                .map(BranchResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public BranchResponse getById(Long id) {
        return BranchResponse.from(findEntityOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Map<Long, BranchResponse> mapAllById() {
        return branchRepository.findAllByOrderByIdAsc().stream()
                .map(BranchResponse::from)
                .collect(Collectors.toMap(BranchResponse::id, Function.identity()));
    }

    @Transactional(readOnly = true)
    public Branch findEntityOrThrow(Long id) {
        return branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sucursal no encontrada con id: " + id));
    }
}
