FROM node:22-alpine AS build

WORKDIR /app

COPY frontend/order-management-frontend/package*.json ./

RUN npm ci

COPY frontend/order-management-frontend/ ./

RUN npm run build

FROM nginx:1.27-alpine

COPY --from=build /app/dist/order-management-frontend/browser /usr/share/nginx/html

COPY frontend/order-management-frontend/nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
