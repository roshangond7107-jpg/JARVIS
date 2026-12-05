# JARVIS backend

This is a small Node.js 20+ backend for the Android app. It keeps the model-provider key on the server, authenticates app requests with a separate bearer token, validates chat input, limits request size, and provides a basic per-process rate limit.

## Endpoints

- `GET /health` — public, non-secret service status.
- `GET /health/auth` — requires the app bearer token and confirms AI-provider configuration before returning success.
- `POST /chat` — accepts the Android app's role-tagged conversation payload and returns `{"reply":"..."}`.

When `webSearch` is true, the server enables the Responses API `web_search` tool and appends available URL citations to the reply. Search is not enabled when the toggle is off.

## Required environment

Copy `.env.example` into your hosting provider's environment settings. Set:

- `OPENAI_API_KEY`: provider API key, server-side only.
- `JARVIS_CLIENT_TOKEN`: a long random token shared with the app's BACKEND settings.
- `JARVIS_MODEL`: optional model override; default is `gpt-6.2-astra`.
- `PORT` and `HOST`: optional server binding values.

Never commit a real `.env` file, provider key, or client token. Never put the provider key in Android build configuration or the APK.

## Run locally

```bash
node --version
npm test
npm start
```

The app requires an HTTPS endpoint. For local development, use a trusted HTTPS development host or deploy behind a hosting platform that terminates TLS. Do not disable the Android HTTPS check for convenience.

## Container

Build from the repository root:

```bash
docker build -f server/Dockerfile -t jarvis-backend ./server
```

Configure the environment variables in the hosting platform and expose the configured port. Keep the service behind HTTPS.

## Connect the Android app

1. Deploy this server to a trusted HTTPS host.
2. Configure `OPENAI_API_KEY` and `JARVIS_CLIENT_TOKEN` as server-side secrets.
3. Open JARVIS → BACKEND.
4. Enter the HTTPS base URL and the same client token.
5. Select **Test connection** in BACKEND settings. A successful result confirms the token and provider configuration.
6. Save, then send a test message.

The Android app encrypts the saved client token with Android Keystore. The token is still a client-held credential; it is not a substitute for server-side abuse controls.

## Operational limitations

The included rate limiter is in-memory and per process. It resets on restart and is not shared across multiple server instances. For public or multi-instance deployment, add rate limiting at the hosting edge or use a shared store, add monitoring and usage limits, and rotate the client token if it is exposed. Terminate TLS at a trusted host or reverse proxy. The health endpoint intentionally reveals only whether required configuration is present.

This repository contains a deployable backend foundation, not a deployed service. No API key or live server is included.
