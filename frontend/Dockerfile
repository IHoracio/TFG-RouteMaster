# Stage 1: Build the Angular app using Node 24
FROM node:24-alpine AS build
WORKDIR /app

COPY package*.json ./
RUN npm ci

COPY . .
RUN npx ng build --configuration=production

# Stage 2: Serve static files and proxy the API with Nginx, without root.
# The official image gets the security fixes weeks before nginx-unprivileged does.
FROM nginx:alpine-slim
RUN sed -i -e '/^user /d' -e 's,^pid .*,pid /tmp/nginx.pid;,' /etc/nginx/nginx.conf
USER nginx

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY error.json /usr/share/nginx/errores/error.json
COPY --from=build /app/dist/angular/browser /usr/share/nginx/html

# 8080: web. 8081: API
EXPOSE 8080 8081
