
# Stage 1: Build the React application.
FROM node:22-alpine AS build

WORKDIR /app

# Copy dependency manifests.
COPY package*.json ./

# Install dependencies.
RUN npm ci

# Copy source code and build.
COPY . .
RUN npm run build


# Stage 2: Serve the built application using Nginx.
FROM nginx:alpine

# Copy the production build into Nginx's web directory.
COPY --from=build /app/dist /usr/share/nginx/html

# Copy custom Nginx configuration.
COPY nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80
