/*
 * Service Worker do TIfacil — Exclusivo para Notificações Web Push.
 *
 * REGRA CRÍTICA: Este Service Worker NÃO intercepta requisições `fetch` e NÃO
 * faz cache de HTML, assets ou chamadas de API, garantindo compatibilidade total
 * com o atualizador automático de versão.
 */

self.addEventListener('install', () => {
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(self.clients.claim());
});

self.addEventListener('push', (event) => {
  let dados = {};

  if (event.data) {
    try {
      dados = event.data.json();
    } catch {
      dados = { titulo: event.data.text() };
    }
  }

  const titulo = 'Novo chamado na fila — TIfacil';

  const partesCorpo = [];
  if (dados.protocolo) partesCorpo.push(`[${dados.protocolo}]`);
  if (dados.titulo) partesCorpo.push(dados.titulo);

  const detalhes = [];
  if (dados.categoria) detalhes.push(dados.categoria);
  if (dados.prioridade) detalhes.push(`Prioridade: ${dados.prioridade}`);
  if (dados.local) detalhes.push(`Local: ${dados.local}`);

  let corpo = partesCorpo.join(' ');
  if (detalhes.length > 0) {
    corpo = corpo ? `${corpo} • ${detalhes.join(' | ')}` : detalhes.join(' | ');
  }
  if (!corpo) {
    corpo = 'Um novo chamado entrou na fila geral de atendimento.';
  }

  const opcoes = {
    body: corpo,
    icon: '/logo.png',
    badge: '/logo.png',
    tag: 'chamado-' + (dados.id || dados.protocolo || Date.now()),
    renotify: true,
    vibrate: [200, 100, 200],
    data: {
      url: dados.url || '/',
    },
  };

  event.waitUntil(self.registration.showNotification(titulo, opcoes));
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();

  const urlDestino = (event.notification.data && event.notification.data.url) || '/';

  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((janelas) => {
      for (const janela of janelas) {
        if (janela.url && janela.url.startsWith(self.location.origin) && 'focus' in janela) {
          return janela.focus();
        }
      }
      if (self.clients.openWindow) {
        return self.clients.openWindow(urlDestino);
      }
      return undefined;
    })
  );
});
