package br.gov.to.prefeitura.colinas.sistema_chamados_ti.service;

import br.gov.to.prefeitura.colinas.sistema_chamados_ti.dto.request.PushSubscriptionRequestDTO;
import br.gov.to.prefeitura.colinas.sistema_chamados_ti.dto.response.ChamadoResponseDTO;
import br.gov.to.prefeitura.colinas.sistema_chamados_ti.entity.PushSubscription;
import br.gov.to.prefeitura.colinas.sistema_chamados_ti.entity.Usuario;
import br.gov.to.prefeitura.colinas.sistema_chamados_ti.repository.PushSubscriptionRepository;
import jakarta.annotation.PostConstruct;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.apache.http.HttpResponse;
import org.apache.http.util.EntityUtils;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Security;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificacaoPushService {

    private static final Logger log = LoggerFactory.getLogger(NotificacaoPushService.class);

    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final ObjectMapper objectMapper;

    @Value("${app.vapid.public-key:}")
    private String vapidPublicKey;

    @Value("${app.vapid.private-key:}")
    private String vapidPrivateKey;

    @Value("${app.vapid.subject:mailto:ti@colinas.to.gov.br}")
    private String vapidSubject;

    private PushService pushService;

    public NotificacaoPushService(PushSubscriptionRepository pushSubscriptionRepository,
                                  ObjectMapper objectMapper) {
        this.pushSubscriptionRepository = pushSubscriptionRepository;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void inicializar() {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }

        if (vapidPublicKey == null || vapidPublicKey.isBlank()
                || vapidPrivateKey == null || vapidPrivateKey.isBlank()) {
            log.warn("Chaves VAPID não configuradas (APP_VAPID_PUBLIC_KEY / APP_VAPID_PRIVATE_KEY). Notificações Web Push estão desativadas até a configuração das chaves.");
            this.pushService = null;
            return;
        }

        String subject = (vapidSubject == null || vapidSubject.isBlank())
                ? "mailto:ti@colinas.to.gov.br"
                : vapidSubject.trim();

        try {
            this.pushService = new PushService(vapidPublicKey.trim(), vapidPrivateKey.trim(), subject);
            log.info("Serviço de notificações Web Push (VAPID) inicializado com sucesso.");
        } catch (GeneralSecurityException e) {
            log.error("Falha ao inicializar serviço Web Push com as chaves VAPID fornecidas. Notificações Web Push permanecerão desativadas.", e);
            this.pushService = null;
        }
    }

    public String getVapidPublicKey() {
        return vapidPublicKey != null ? vapidPublicKey.trim() : "";
    }

    public boolean isHabilitado() {
        return this.pushService != null;
    }

    @Transactional
    public PushSubscription salvarInscricao(Usuario usuarioLogado, PushSubscriptionRequestDTO dto, String userAgent) {
        if (usuarioLogado == null || !"TECNICO".equalsIgnoreCase(usuarioLogado.getRole())) {
            throw new AccessDeniedException("Apenas usuários com perfil TECNICO podem assinar notificações de novos chamados.");
        }

        String endpointLimpo = dto.getEndpoint().trim();
        String p256dhLimpo = dto.getP256dh().trim();
        String authLimpo = dto.getAuth().trim();
        String userAgentLimitado = truncarUserAgent(userAgent);

        PushSubscription subscription = pushSubscriptionRepository.findByEndpoint(endpointLimpo)
                .orElseGet(PushSubscription::new);

        subscription.setUsuario(usuarioLogado);
        subscription.setEndpoint(endpointLimpo);
        subscription.setP256dh(p256dhLimpo);
        subscription.setAuth(authLimpo);
        subscription.setUserAgent(userAgentLimitado);
        subscription.setAtivo(true);

        return pushSubscriptionRepository.save(subscription);
    }

    @Transactional
    public void removerInscricao(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            return;
        }
        pushSubscriptionRepository.deleteByEndpoint(endpoint.trim());
    }

    /**
     * Monta o payload operacional de novo chamado em conformidade com a LGPD
     * (sem dados pessoais do solicitante: sem nome, telefone ou e-mail).
     */
    public Map<String, Object> montarPayloadOperacionalNovoChamado(ChamadoResponseDTO chamado) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tipo", "NOVO_CHAMADO");
        payload.put("id", chamado.getId());
        payload.put("protocolo", chamado.getProtocolo());
        payload.put("titulo", chamado.getTitulo());
        payload.put("categoria", chamado.getCategoria() != null ? chamado.getCategoria().name() : null);
        payload.put("prioridade", chamado.getPrioridade());
        payload.put("local", chamado.getNomeLocal() != null ? chamado.getNomeLocal() : chamado.getLocalVisitante());
        payload.put("url", "/");
        return payload;
    }

    @Async
    public void notificarTecnicosNovoChamado(ChamadoResponseDTO chamado) {
        if (this.pushService == null || chamado == null) {
            return;
        }

        List<PushSubscription> inscricoes = pushSubscriptionRepository.findAllAtivasDeTecnicos();
        if (inscricoes.isEmpty()) {
            return;
        }

        byte[] payloadBytes;
        try {
            Map<String, Object> payload = montarPayloadOperacionalNovoChamado(chamado);
            String jsonPayload = objectMapper.writeValueAsString(payload);
            payloadBytes = jsonPayload.getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("Erro ao serializar payload de notificação Web Push para o chamado {}.", chamado.getId(), e);
            return;
        }

        for (PushSubscription inscricao : inscricoes) {
            try {
                Notification notification = new Notification(
                        inscricao.getEndpoint(),
                        inscricao.getP256dh(),
                        inscricao.getAuth(),
                        payloadBytes
                );

                HttpResponse response = this.pushService.send(notification);
                int statusCode = response.getStatusLine().getStatusCode();
                EntityUtils.consumeQuietly(response.getEntity());

                if (statusCode == 404 || statusCode == 410) {
                    log.info("Inscrição Web Push expirada/revogada (HTTP {}). Removendo inscrição id={}.", statusCode, inscricao.getId());
                    pushSubscriptionRepository.deleteById(inscricao.getId());
                } else if (statusCode < 200 || statusCode >= 300) {
                    log.warn("Falha ao enviar Web Push para inscrição id={}. HTTP status={}.", inscricao.getId(), statusCode);
                }
            } catch (Exception e) {
                log.warn("Erro ao enviar Web Push para inscrição id={}: {}", inscricao.getId(), e.getMessage());
            }
        }
    }

    private String truncarUserAgent(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return null;
        }
        String limpo = userAgent.trim();
        return limpo.length() > 255 ? limpo.substring(0, 255) : limpo;
    }
}
