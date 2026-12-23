# =====================================================================
# Frontend - Build de PRODUÇÃO (multi-stage) servido pelo Nginx na porta 80
# A configuração do Nginx (nginx/nginx.conf) é montada pelo docker-compose
# em /etc/nginx/conf.d/default.conf.
# =====================================================================

# ---------- Estágio 1: build do React/Vite ----------
FROM node:20-alpine AS build
WORKDIR /app

COPY package*.json ./
RUN npm ci --no-audit --no-fund

COPY . .

# O bundle usa caminhos RELATIVOS (/api e /ws-chamados), portanto funciona
# em qualquer IP da intranet sem precisar recompilar.
RUN npm run build

# ---------- Estágio 2: Nginx servindo os arquivos estáticos ----------
FROM nginx:1.27-alpine

# Remove a configuração padrão; a do projeto é montada via volume
# (./nginx/nginx.conf -> /etc/nginx/conf.d/default.conf).
RUN rm -f /etc/nginx/conf.d/default.conf

COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80 443

CMD ["nginx", "-g", "daemon off;"]
