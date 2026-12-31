package br.gov.to.prefeitura.colinas.sistema_chamados_ti.controller;

import br.gov.to.prefeitura.colinas.sistema_chamados_ti.dto.request.PushSubscriptionRequestDTO;
import br.gov.to.prefeitura.colinas.sistema_chamados_ti.entity.Usuario;
import br.gov.to.prefeitura.colinas.sistema_chamados_ti.service.NotificacaoPushService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/notificacoes")
public class NotificacaoPushController {

    private final NotificacaoPushService notificacaoPushService;

    public NotificacaoPushController(NotificacaoPushService notificacaoPushService) {
        this.notificacaoPushService = notificacaoPushService;
    }

    @GetMapping("/vapid-public-key")
    public ResponseEntity<Map<String, Object>> obterChavePublicaVapid() {
        return ResponseEntity.ok(Map.of(
                "publicKey", notificacaoPushService.getVapidPublicKey(),
                "habilitado", notificacaoPushService.isHabilitado()
        ));
    }

    @PostMapping("/inscricoes")
    public ResponseEntity<Map<String, String>> registrarInscricao(
            @AuthenticationPrincipal Usuario usuarioLogado,
            @RequestBody @Valid PushSubscriptionRequestDTO dto,
            HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        notificacaoPushService.salvarInscricao(usuarioLogado, dto, userAgent);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("mensagem", "Inscrição de notificações registrada com sucesso."));
    }

    @DeleteMapping("/inscricoes")
    public ResponseEntity<Void> removerInscricao(
            @RequestParam(required = false) String endpoint,
            @RequestBody(required = false) Map<String, String> body) {
        String endpointAlvo = (endpoint != null && !endpoint.isBlank())
                ? endpoint
                : (body != null ? body.get("endpoint") : null);

        if (endpointAlvo != null && !endpointAlvo.isBlank()) {
            notificacaoPushService.removerInscricao(endpointAlvo);
        }

        return ResponseEntity.noContent().build();
    }
}
