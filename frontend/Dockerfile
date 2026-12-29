FROM node:24-alpine AS build

WORKDIR /workspace

COPY package.json package-lock.json ./
RUN npm ci --ignore-scripts

COPY . .

ARG VITE_API_URL=/
ENV VITE_API_URL=${VITE_API_URL}

RUN npm run build

FROM cgr.dev/chainguard/nginx:latest

COPY --chown=65532:65532 nginx-main.conf /etc/nginx/nginx.conf
COPY --chown=65532:65532 nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build --chown=65532:65532 /workspace/dist /usr/share/nginx/html

USER 65532

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=3s --start-period=5s --retries=5 \
    CMD ["/usr/bin/nginx", "-t", "-c", "/etc/nginx/nginx.conf"]
