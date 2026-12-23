package br.gov.to.prefeitura.colinas.sistema_chamados_ti.dto.response;

import br.gov.to.prefeitura.colinas.sistema_chamados_ti.entity.CategoriaChamado;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * DTO sanitizado da fila pública de chamados (LGPD).
 * Expõe apenas os campos estritamente necessários para acompanhamento da fila,
 * sem dados pessoais sensíveis de terceiros (sem nome/contato de solicitantes,
 * descrição detalhada, observação ou solução).
 */
@Data
public class FilaChamadoResponseDTO {

    private Long id;
    private String protocolo;
    private String titulo;
    private CategoriaChamado categoria;
    private String prioridade;
    private String status;
    private LocalDateTime dataAbertura;
    private String nomeSecretaria;
    private String nomeTecnico;
    private boolean meuChamado;
}
