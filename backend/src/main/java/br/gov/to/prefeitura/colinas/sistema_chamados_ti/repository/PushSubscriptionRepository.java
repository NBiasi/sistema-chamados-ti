package br.gov.to.prefeitura.colinas.sistema_chamados_ti.repository;

import br.gov.to.prefeitura.colinas.sistema_chamados_ti.entity.PushSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    Optional<PushSubscription> findByEndpoint(String endpoint);

    @Query("SELECT p FROM PushSubscription p JOIN p.usuario u WHERE p.ativo = true AND UPPER(u.role) = 'TECNICO' AND u.ativo = true")
    List<PushSubscription> findAllAtivasDeTecnicos();

    void deleteByEndpoint(String endpoint);
}
