// src/utils/jwt.js

export const EVENTO_SESSAO_EXPIRADA = 'tifacil:sessao-expirada';

/**
 * Decodifica o payload de um token JWT tratando corretamente Base64URL e UTF-8.
 * Retorna null se o token for ausente ou malformado.
 */
export function decodificarPayloadJwt(token) {
  if (!token || typeof token !== 'string') {
    return null;
  }

  try {
    const tokenLimpo = token.replace(/^"|"$/g, '').trim();
    const partes = tokenLimpo.split('.');
    if (partes.length !== 3 || !partes[1]) {
      return null;
    }

    const base64Url = partes[1];
    const padding = '='.repeat((4 - (base64Url.length % 4)) % 4);
    const base64 = (base64Url + padding).replace(/-/g, '+').replace(/_/g, '/');

    const binario = window.atob(base64);
    const bytes = new Uint8Array(binario.length);
    for (let i = 0; i < binario.length; i += 1) {
      bytes[i] = binario.charCodeAt(i);
    }

    const jsonTexto =
      typeof TextDecoder !== 'undefined'
        ? new TextDecoder('utf-8').decode(bytes)
        : decodeURIComponent(escape(binario));

    return JSON.parse(jsonTexto);
  } catch {
    return null;
  }
}

/**
 * Verifica se um token JWT está inválido ou expirado com base no campo `exp`.
 */
export function tokenJwtExpirado(token) {
  const payload = decodificarPayloadJwt(token);
  if (!payload || typeof payload.exp !== 'number') {
    return true;
  }

  return Date.now() >= payload.exp * 1000;
}

/**
 * Limpa apenas as chaves de sessão no localStorage (preservando inscrição de Web Push).
 */
export function limparSessaoLocal() {
  localStorage.removeItem('token');
  localStorage.removeItem('usuario');
}
