// src/services/pushNotifications.js
import api from './api';

const CHAVE_PREFERENCIA_ALERTAS = 'tifacil_alertas_tecnico_ativos';

let audioContextInstancia = null;

export function suportaWebPush() {
  return (
    typeof window !== 'undefined' &&
    'serviceWorker' in navigator &&
    'PushManager' in window &&
    'Notification' in window
  );
}

export function isIphoneForaDoModoInstalado() {
  if (typeof window === 'undefined' || typeof navigator === 'undefined') {
    return false;
  }

  const ua = navigator.userAgent || '';
  const isIos =
    /iPhone|iPad|iPod/i.test(ua) ||
    (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);

  if (!isIos) return false;

  const isStandalone =
    (window.matchMedia && window.matchMedia('(display-mode: standalone)').matches) ||
    window.navigator.standalone === true;

  return !isStandalone;
}

export function base64UrlParaUint8Array(base64Url) {
  const padding = '='.repeat((4 - (base64Url.length % 4)) % 4);
  const base64 = (base64Url + padding).replace(/-/g, '+').replace(/_/g, '/');
  const rawData = window.atob(base64);
  const outputArray = new Uint8Array(rawData.length);
  for (let i = 0; i < rawData.length; i += 1) {
    outputArray[i] = rawData.charCodeAt(i);
  }
  return outputArray;
}

function arrayBufferParaBase64Url(buffer) {
  if (!buffer) return '';
  const bytes = new Uint8Array(buffer);
  let binary = '';
  for (let i = 0; i < bytes.byteLength; i += 1) {
    binary += String.fromCharCode(bytes[i]);
  }
  return window.btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function extrairDadosInscricao(subscription) {
  const json = typeof subscription.toJSON === 'function' ? subscription.toJSON() : {};
  const p256dh =
    json?.keys?.p256dh ||
    arrayBufferParaBase64Url(subscription.getKey ? subscription.getKey('p256dh') : null);
  const auth =
    json?.keys?.auth ||
    arrayBufferParaBase64Url(subscription.getKey ? subscription.getKey('auth') : null);

  return {
    endpoint: subscription.endpoint,
    p256dh,
    auth,
  };
}

export function lerPreferenciaAlertas() {
  try {
    return localStorage.getItem(CHAVE_PREFERENCIA_ALERTAS) === 'true';
  } catch {
    return false;
  }
}

export function salvarPreferenciaAlertas(ativo) {
  try {
    if (ativo) {
      localStorage.setItem(CHAVE_PREFERENCIA_ALERTAS, 'true');
    } else {
      localStorage.removeItem(CHAVE_PREFERENCIA_ALERTAS);
    }
  } catch {
    // Ignora falhas de acesso ao storage
  }
}

async function obterOuRegistrarServiceWorker() {
  const existente = await navigator.serviceWorker.getRegistration('/');
  if (existente) {
    return existente;
  }
  await navigator.serviceWorker.register('/sw.js', { scope: '/' });
  return navigator.serviceWorker.ready;
}

export async function ativarNotificacoesPush() {
  if (isIphoneForaDoModoInstalado()) {
    return {
      ok: false,
      codigo: 'IOS_INSTALAR_PWA',
      mensagem:
        'No iPhone, toque em Compartilhar > "Adicionar à Tela de Início", abra o TIfacil pelo ícone criado e ative os alertas.',
    };
  }

  if (!suportaWebPush()) {
    salvarPreferenciaAlertas(true);
    return {
      ok: true,
      webPushAtivo: false,
      codigo: 'SEM_WEB_PUSH',
      mensagem:
        'Alertas visuais e sonoros no painel ativados (este navegador não suporta Web Push em segundo plano).',
    };
  }

  let permissao = Notification.permission;
  if (permissao === 'default') {
    permissao = await Notification.requestPermission();
  }

  if (permissao !== 'granted') {
    return {
      ok: false,
      codigo: 'PERMISSAO_NEGADA',
      mensagem:
        'Permissão de notificações bloqueada no navegador. Libere as notificações nas configurações do site para ativar os alertas.',
    };
  }

  try {
    const { data } = await api.get('/notificacoes/vapid-public-key');

    if (!data?.habilitado || !data?.publicKey) {
      salvarPreferenciaAlertas(true);
      return {
        ok: true,
        webPushAtivo: false,
        codigo: 'VAPID_DESATIVADO',
        mensagem:
          'Alertas visuais e sonoros no painel ativados. Web Push em segundo plano aguarda configuração das chaves VAPID no servidor.',
      };
    }

    const registration = await obterOuRegistrarServiceWorker();
    let subscription = await registration.pushManager.getSubscription();

    if (!subscription) {
      subscription = await registration.pushManager.subscribe({
        userVisibleOnly: true,
        applicationServerKey: base64UrlParaUint8Array(data.publicKey),
      });
    }

    const dados = extrairDadosInscricao(subscription);
    await api.post('/notificacoes/inscricoes', dados);
    salvarPreferenciaAlertas(true);

    return {
      ok: true,
      webPushAtivo: true,
      mensagem:
        'Alertas ativados! Você receberá notificações de novos chamados mesmo com o navegador fechado.',
    };
  } catch (error) {
    console.error('Erro ao ativar notificações Web Push:', error);
    return {
      ok: false,
      codigo: 'ERRO_ATIVACAO',
      mensagem:
        'Não foi possível ativar as notificações Web Push. Verifique se o acesso está em HTTPS válido e tente novamente.',
    };
  }
}

export async function desativarNotificacoesPush() {
  salvarPreferenciaAlertas(false);

  if (typeof navigator === 'undefined' || !('serviceWorker' in navigator)) {
    return { ok: true };
  }

  try {
    const registration = await navigator.serviceWorker.getRegistration('/');
    const subscription = await registration?.pushManager?.getSubscription();

    if (subscription) {
      try {
        await api.delete(
          `/notificacoes/inscricoes?endpoint=${encodeURIComponent(subscription.endpoint)}`,
          {
            body: JSON.stringify({ endpoint: subscription.endpoint }),
          }
        );
      } catch (apiErr) {
        console.warn('Falha ao remover inscrição Web Push no backend:', apiErr);
      }

      await subscription.unsubscribe();
    }
  } catch (err) {
    console.warn('Erro ao desativar inscrição Web Push no navegador:', err);
  }

  return { ok: true };
}

export async function sincronizarInscricaoPushExistente() {
  const preferenciaAtiva = lerPreferenciaAlertas();
  if (!preferenciaAtiva) {
    return { ativo: false, sincronizado: false };
  }

  if (!suportaWebPush()) {
    return { ativo: true, sincronizado: false };
  }

  if (Notification.permission !== 'granted') {
    salvarPreferenciaAlertas(false);
    return { ativo: false, sincronizado: false };
  }

  try {
    const { data } = await api.get('/notificacoes/vapid-public-key');
    if (!data?.habilitado || !data?.publicKey) {
      return { ativo: true, sincronizado: false };
    }

    const registration = await obterOuRegistrarServiceWorker();
    let subscription = await registration.pushManager.getSubscription();

    if (!subscription) {
      subscription = await registration.pushManager.subscribe({
        userVisibleOnly: true,
        applicationServerKey: base64UrlParaUint8Array(data.publicKey),
      });
    }

    const dados = extrairDadosInscricao(subscription);
    await api.post('/notificacoes/inscricoes', dados);

    return { ativo: true, sincronizado: true };
  } catch (err) {
    console.warn('Erro ao sincronizar inscrição Web Push existente:', err);
    return { ativo: preferenciaAtiva, sincronizado: false };
  }
}

export function destravarAudioAlerta() {
  try {
    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    if (!AudioCtx) return;

    if (!audioContextInstancia) {
      audioContextInstancia = new AudioCtx();
    }
    if (audioContextInstancia.state === 'suspended') {
      audioContextInstancia.resume().catch(() => {});
    }
  } catch {
    // Ignora caso o navegador bloqueie AudioContext
  }
}

export function tocarBipeNovoChamado() {
  try {
    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    if (!AudioCtx) return;

    if (!audioContextInstancia) {
      audioContextInstancia = new AudioCtx();
    }

    if (audioContextInstancia.state === 'suspended') {
      audioContextInstancia.resume().catch(() => {});
    }

    const agora = audioContextInstancia.currentTime;
    const osc = audioContextInstancia.createOscillator();
    const gain = audioContextInstancia.createGain();

    osc.type = 'sine';
    osc.frequency.setValueAtTime(880, agora);
    osc.frequency.setValueAtTime(1174.66, agora + 0.11);

    gain.gain.setValueAtTime(0.001, agora);
    gain.gain.exponentialRampToValueAtTime(0.18, agora + 0.02);
    gain.gain.exponentialRampToValueAtTime(0.001, agora + 0.28);

    osc.connect(gain);
    gain.connect(audioContextInstancia.destination);

    osc.start(agora);
    osc.stop(agora + 0.3);
  } catch {
    // Ignora se o navegador ainda não permitiu reprodução de áudio
  }
}
