# syntax=docker/dockerfile:1

FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY tsconfig.json tsconfig.build.json ./
COPY src ./src
RUN npm run build:prod

FROM node:22-bookworm-slim AS emulator-node
FROM eclipse-temurin:25-jre AS emulators
COPY --from=emulator-node /usr/local/ /usr/local/
WORKDIR /app
ENV CI=true
RUN npm install --global --no-audit --no-fund firebase-tools@15.39.0 \
    && firebase setup:emulators:firestore
COPY firebase.compose.json ./firebase.json
COPY firestore ./firestore
CMD ["firebase", "emulators:start", "--only", "auth,firestore", "--project", "demo-paymentalert-local"]

FROM node:22-alpine AS runtime
WORKDIR /app
ENV NODE_ENV=production \
    PAYMENTALERT_ENV=production \
    PORT=8080
COPY package.json package-lock.json ./
RUN npm ci --omit=dev --no-audit --no-fund && npm cache clean --force
COPY --from=build /app/dist/src ./dist/src
USER node
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
  CMD node -e "fetch('http://127.0.0.1:'+(process.env.PORT||8080)+'/health').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"
CMD ["node", "dist/src/standalone.js"]
