package br.gov.to.prefeitura.colinas.sistema_chamados_ti.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PushSubscriptionRequestDTO {

    @NotBlank(message = "O endpoint da inscrição é obrigatório.")
    private String endpoint;

    @NotBlank(message = "A chave p256dh da inscrição é obrigatória.")
    private String p256dh;

    @NotBlank(message = "A chave auth da inscrição é obrigatória.")
    private String auth;
}
