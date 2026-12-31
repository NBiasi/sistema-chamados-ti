import { useEffect, useState } from 'react';

const INTERVALO_VERIFICACAO = 5 * 60 * 1000; // 5 minutos

export function useAutoUpdate({ recarregarAutomaticamente = false } = {}) {
  const [novaVersaoDisponivel, setNovaVersaoDisponivel] = useState(false);

  useEffect(() => {
    // Executa apenas no build de produção
    if (!import.meta.env.PROD) return;

    const verificarVersao = async () => {
      try {
        const resposta = await fetch(`/version.json?t=${Date.now()}`, {
          cache: 'no-store',
        });

        if (!resposta.ok) return;

        const dados = await resposta.json();

        if (dados.version && dados.version !== __APP_VERSION__) {
          if (recarregarAutomaticamente) {
            window.location.reload();
          } else {
            setNovaVersaoDisponivel(true);
          }
        }
      } catch {
        // Ignora quedas momentâneas de rede
      }
    };

    const aoVoltarParaAba = () => {
      if (document.visibilityState === 'visible') {
        verificarVersao();
      }
    };

    const aoFalharCarregamento = () => {
      window.location.reload();
    };

    verificarVersao();
    const temporizador = setInterval(verificarVersao, INTERVALO_VERIFICACAO);

    document.addEventListener('visibilitychange', aoVoltarParaAba);
    window.addEventListener('vite:preloadError', aoFalharCarregamento);

    return () => {
      clearInterval(temporizador);
      document.removeEventListener('visibilitychange', aoVoltarParaAba);
      window.removeEventListener('vite:preloadError', aoFalharCarregamento);
    };
  }, [recarregarAutomaticamente]);

  return {
    novaVersaoDisponivel,
    atualizarAgora: () => window.location.reload(),
  };
}
