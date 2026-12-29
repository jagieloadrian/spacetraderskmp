FROM nginxinc/nginx-unprivileged:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY composeApp/build/dist/wasmJs/productionExecutable /usr/share/nginx/html
USER 10001
