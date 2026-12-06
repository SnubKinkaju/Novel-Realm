# The production image of the web site, in two stages: Node builds the
# static bundle, then nginx serves it. The final image holds no Node, only
# the built files and nginx.

# Stage 1: build the bundle.
FROM node:24-alpine AS build
WORKDIR /app

# The dependency manifests first, so Docker reuses this layer while they do not change.
COPY package*.json ./
RUN npm ci

# Then the rest of the sources, built into /app/dist.
COPY . .
RUN npm run build

# Stage 2: serve the static files.
FROM nginx:alpine AS runtime
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
# nginx starts through the default command of the image.
