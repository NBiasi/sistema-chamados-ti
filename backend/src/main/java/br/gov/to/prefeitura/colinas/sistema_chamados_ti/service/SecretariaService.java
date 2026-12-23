package br.gov.to.prefeitura.colinas.sistema_chamados_ti.service;

import br.gov.to.prefeitura.colinas.sistema_chamados_ti.dto.request.SecretariaRequestDTO;
import br.gov.to.prefeitura.colinas.sistema_chamados_ti.entity.Secretaria;
import br.gov.to.prefeitura.colinas.sistema_chamados_ti.repository.SecretariaRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SecretariaService {

    private final SecretariaRepository secretariaRepository;

    public SecretariaService(SecretariaRepository secretariaRepository) {
        this.secretariaRepository = secretariaRepository;
    }

    @Transactional(readOnly = true)
    public List<Secretaria> listarAtivas() {
        return secretariaRepository.findByAtivoTrueOrderByNomeAsc();
    }

    @Transactional(readOnly = true)
    public Secretaria buscarPorId(Long id) {
        return secretariaRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Secretaria não encontrada com o ID: " + id));
    }

    @Transactional
    public Secretaria criar(SecretariaRequestDTO dto) {
        String nome = dto.getNome().trim();
        String sigla = dto.getSigla().trim().toUpperCase();
        String descricao = dto.getDescricao() != null ? dto.getDescricao().trim() : null;

        if (secretariaRepository.existsByNomeOrSigla(nome, sigla)) {
            throw new IllegalArgumentException("Já existe uma secretaria com esse nome ou sigla.");
        }

        Secretaria secretaria = new Secretaria();
        secretaria.setNome(nome);
        secretaria.setSigla(sigla);
        secretaria.setDescricao(descricao);
        return secretariaRepository.save(secretaria);
    }

    @Transactional
    public Secretaria atualizar(Long id, SecretariaRequestDTO dto) {
        Secretaria secretaria = buscarPorId(id);

        String nome = dto.getNome().trim();
        String sigla = dto.getSigla().trim().toUpperCase();
        String descricao = dto.getDescricao() != null ? dto.getDescricao().trim() : null;

        if (secretariaRepository.existsByNomeIgnoreCaseAndIdNot(nome, id)
                || secretariaRepository.existsBySiglaIgnoreCaseAndIdNot(sigla, id)) {
            throw new IllegalArgumentException("Já existe outra secretaria cadastrada com este nome ou sigla.");
        }

        secretaria.setNome(nome);
        secretaria.setSigla(sigla);
        secretaria.setDescricao(descricao);
        return secretariaRepository.save(secretaria);
    }

    @Transactional
    public void desativar(Long id) {
        Secretaria secretaria = buscarPorId(id);
        secretaria.setAtivo(false);
        secretariaRepository.save(secretaria);
    }
}