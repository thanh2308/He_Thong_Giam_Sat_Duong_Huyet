FROM node:22-alpine AS build
WORKDIR /app
COPY doctor-web/package*.json ./doctor-web/
WORKDIR /app/doctor-web
RUN npm ci
COPY doctor-web/ .
COPY shared/ /app/shared/
RUN npm run build
FROM nginxinc/nginx-unprivileged:1.28-alpine
COPY doctor-web/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/doctor-web/dist /usr/share/nginx/html
EXPOSE 8080
