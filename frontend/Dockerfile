# --- build ---
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
ENV VITE_API_BASE_URL=/api-proxy
RUN npm run build

# --- serve ---
FROM nginx:1.31-alpine
COPY --from=build /app/dist /usr/share/nginx/html
# The UI dictionaries as plain files: the api renders crawler text for the static pages
# (about, methodology, sources...) from them, in each language (?lng=ru / ?lng=en), so bots read
# exactly what people read.
COPY --from=build /app/src/i18n/locales/et.json /usr/share/nginx/html/i18n/et.json
COPY --from=build /app/src/i18n/locales/ru.json /usr/share/nginx/html/i18n/ru.json
COPY --from=build /app/src/i18n/locales/en.json /usr/share/nginx/html/i18n/en.json
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
