FROM node:22-alpine AS build
WORKDIR /app
ARG VITE_AUTH_AUTHORITY
ARG VITE_AUTH_CLIENT_ID
ENV VITE_AUTH_AUTHORITY=$VITE_AUTH_AUTHORITY VITE_AUTH_CLIENT_ID=$VITE_AUTH_CLIENT_ID
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build
RUN ["node", "-e", "const fs = require('fs'); const origin = process.env.VITE_AUTH_AUTHORITY ? new URL(process.env.VITE_AUTH_AUTHORITY).origin : ''; fs.writeFileSync('nginx.generated.conf', fs.readFileSync('nginx.conf', 'utf8').replaceAll('OIDC_CONNECT_ORIGIN', origin));"]

FROM nginxinc/nginx-unprivileged:1.28-alpine
COPY --from=build /app/nginx.generated.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
