# Firefly Importer MCP

MCP server for the [Firefly III Data Importer](https://github.com/firefly-iii/data-importer), built with Spring Boot 4.2.1, Spring AI MCP 2.1.1, and Gradle.

Wraps the importer's JSON API and its secret-gated auto-import endpoints.

## Requirements

- Java 25+
- Docker (optional)

## Transport

Streamable HTTP only.

| Transport | Endpoint |
| --- | --- |
| Streamable HTTP | `http://localhost:8080/mcp` |

## Tools

| Tool | Importer endpoint | Notes |
| --- | --- | --- |
| `list_import_flows` | `GET /api/import-flows` | Providers, keys, enabled state |
| `validate_import_flow` | `GET /api/import-flows/validate/{flow}` | Returns `OK`, `NOK`, `NODATA` |
| `auto_upload` | `POST /autoupload` | Uploads config JSON + optional importable file |
| `ping` | (none) | Placeholder health check |

`auto_upload` takes file contents in the tool arguments: `configJson` is the full configuration JSON text, `importableFileBase64` is the optional base64-encoded importable file, and `importableFileName` is its optional filename. No filesystem access or Docker mounts are needed on the MCP server. The directory-based `autoimport` endpoint is not exposed.

`auto_upload` reads the secret from `FIREFLY_IMPORTER_AUTO_IMPORT_SECRET`; the secret is never a tool argument. Importer requirements:

- `AUTO_IMPORT_SECRET` set, at least 16 characters, equal to the MCP server value
- `CAN_POST_FILES=true`

Imports are synchronous. The default request timeout is 10 minutes.

## Authentication

Selected with `MCP_AUTH_MODE`.

### Bearer mode (default)

Two tokens:

| Token | Env var | Direction |
| --- | --- | --- |
| MCP access token | `MCP_BEARER_TOKEN` | Open WebUI/client → MCP |
| Firefly Personal Access Token | `FIREFLY_III_ACCESS_TOKEN` | MCP → importer → Firefly III |

In Open WebUI MCP connection settings:

- **URL**: `http://host.docker.internal:8080/mcp` (or the MCP service name)
- **Auth**: `Bearer`
- **Key**: value of `MCP_BEARER_TOKEN`

Missing or wrong token on `/mcp` gets `401 Unauthorized`. `/actuator/health` is public. If `MCP_BEARER_TOKEN` is empty, MCP auth is disabled (local dev only; a warning is logged).

`FIREFLY_III_ACCESS_TOKEN` is sent to the importer as `Authorization: Bearer <token>` on every request. The importer's `SecretManager` uses it for Firefly API calls, so the importer web UI can still use OAuth login. The two tokens may be the same value.

### OAuth mode (Open WebUI OAuth 2.1 Static)

Set:

```bash
MCP_AUTH_MODE=oauth
MCP_PUBLIC_URL=http://localhost:8080      # reachable by browser and Open WebUI
FIREFLY_III_URL=https://firefly.example   # browser-facing, used for OAuth authorize redirect
FIREFLY_III_INTERNAL_URL=http://firefly:8080  # optional, used server-side for /oauth/token
```

`FIREFLY_III_INTERNAL_URL` is optional. When empty, the server-side token proxy also uses `FIREFLY_III_URL`. Set it when the browser and container reach Firefly through different URLs, e.g. public HTTPS vs internal Docker network.

Then:

1. Add the MCP server in Open WebUI with Auth `OAuth 2.1 (Static)`. Enter the Firefly OAuth client ID and secret (secret may be empty for a public client).
2. Click **Register Client**. Open WebUI shows the redirect URI:
   `<WEBUI_URL>/oauth/clients/mcp:<Connection ID>/callback`
3. Create a Firefly III OAuth client with that exact callback URL. Public/PKCE (no secret) or confidential (with secret) both work.
4. Save the Open WebUI connection and connect your account. The browser goes to MCP `/oauth/authorize`, which redirects to Firefly's login page.
5. After login, Firefly redirects to Open WebUI's callback. Open WebUI exchanges the code at MCP `/oauth/token`, which proxies to Firefly `/oauth/token`. Firefly issues the access + refresh tokens; Open WebUI stores and refreshes them per user.
6. Open WebUI sends `Authorization: Bearer <Firefly access token>` to `/mcp`. MCP forwards the token to the importer, and the importer calls Firefly III as that user.

MCP serves the OAuth metadata:

- `/.well-known/oauth-protected-resource` (and `/mcp` path variant)
- `/.well-known/oauth-authorization-server` (and `/.well-known/openid-configuration`)

and proxies `/oauth/authorize` and `/oauth/token` to Firefly. The RFC 8707 `resource` parameter is stripped before forwarding because Firefly does not use it. No tokens are stored by MCP in OAuth mode; `MCP_BEARER_TOKEN` is ignored. `FIREFLY_III_ACCESS_TOKEN` is not needed.

If Firefly III is behind an external auth provider such as Authelia, Firefly OAuth clients do not work; use bearer mode with a PAT.

## Build

```bash
./gradlew build
```

The runnable jar is `build/libs/app.jar`.

## Run locally

```bash
MCP_BEARER_TOKEN=change-me \
FIREFLY_III_ACCESS_TOKEN=your-firefly-pat \
FIREFLY_IMPORTER_BASE_URL=http://localhost:8081 \
java -jar build/libs/app.jar
```

Health: `http://localhost:8080/actuator/health`

MCP endpoint: `http://localhost:8080/mcp` (requires `Authorization: Bearer <MCP_BEARER_TOKEN>`)

OAuth mode:

```bash
MCP_AUTH_MODE=oauth \
MCP_PUBLIC_URL=http://localhost:8080 \
FIREFLY_III_URL=https://firefly.example \
FIREFLY_IMPORTER_BASE_URL=http://localhost:8081 \
java -jar build/libs/app.jar
```

## Docker

Build:

```bash
docker build -t firefly-importer-mcp:local .
```

Run:

```bash
docker run --rm -p 8080:8080 \
  -e MCP_BEARER_TOKEN=change-me \
  -e FIREFLY_III_ACCESS_TOKEN=your-firefly-pat \
  -e FIREFLY_IMPORTER_BASE_URL=http://host.docker.internal:8081 \
  firefly-importer-mcp:local
```

OAuth mode:

```bash
docker run --rm -p 8080:8080 \
  -e MCP_AUTH_MODE=oauth \
  -e MCP_PUBLIC_URL=http://localhost:8080 \
  -e FIREFLY_III_URL=https://firefly.example \
  -e FIREFLY_IMPORTER_BASE_URL=http://host.docker.internal:8081 \
  firefly-importer-mcp:local
```

Compose:

```bash
cp .env.example .env   # fill in tokens
docker compose up --build
```

## MCP client configuration

Generic HTTP client:

```json
{
  "mcpServers": {
    "firefly-importer": {
      "type": "http",
      "url": "http://localhost:8080/mcp",
      "headers": {
        "Authorization": "Bearer change-me"
      }
    }
  }
}
```

Client config syntax varies. Some clients use `"streamableHttp"` or `"transport": "http"` instead of `"type": "http"`, or have a dedicated Bearer auth field.

## Configuration

| Environment variable | Default | Description |
| --- | --- | --- |
| `MCP_AUTH_MODE` | `bearer` | `bearer` (static key + PAT) or `oauth` (Open WebUI OAuth 2.1 against Firefly) |
| `MCP_BEARER_TOKEN` | (empty) | Bearer mode: token required on `/mcp`; empty disables MCP auth |
| `MCP_PUBLIC_URL` | `http://localhost:8080` | Public MCP base URL used in OAuth metadata and redirects |
| `FIREFLY_III_URL` | (empty) | OAuth mode: browser-facing Firefly III base URL for the authorize redirect |
| `FIREFLY_III_INTERNAL_URL` | (empty) | OAuth mode: optional server-side Firefly III URL for the token proxy; defaults to `FIREFLY_III_URL` |
| `FIREFLY_III_ACCESS_TOKEN` | (empty) | Bearer mode: Firefly PAT forwarded to the importer |
| `SERVER_PORT` | `8080` | HTTP port |
| `FIREFLY_IMPORTER_BASE_URL` | `http://localhost:8081` | Base URL of the data importer |
| `FIREFLY_IMPORTER_AUTO_IMPORT_SECRET` | (empty) | Matches importer `AUTO_IMPORT_SECRET`; used by `auto_upload` |
| `FIREFLY_IMPORTER_REQUEST_TIMEOUT` | `10m` | HTTP read timeout for importer calls |
| `JAVA_OPTS` | (empty) | Extra JVM options in Docker |

MCP server settings live under `spring.ai.mcp.server` in `src/main/resources/application.yaml`.

## Project layout

```text
src/main/java/stream/happyhobo/fireflyimporter/mcp
├── FireflyImporterMcpApplication.java
├── auth/BearerTokenAuthFilter.java    # MCP endpoint auth (bearer/oauth)
├── auth/McpTransportContextConfiguration.java  # per-request bearer token
├── auth/RequestTokenResolver.java
├── client/ImporterClient.java         # importer HTTP calls + Firefly bearer header
├── config/FireflyOAuthProperties.java # firefly.oauth.* settings
├── config/McpProperties.java          # mcp.public-url
├── config/ImporterProperties.java     # firefly.importer.* settings
├── config/McpAuthProperties.java      # mcp.auth.* settings
├── config/ImporterClientConfiguration.java
├── config/FireflyOAuthConfiguration.java
├── oauth/OAuthController.java         # metadata + authorize/token proxy
└── tools/                             # @McpTool beans
    ├── ImporterApiTools.java
    ├── AutoUploadTools.java
    └── ServerInfoTools.java
src/main/resources
├── application.yaml
└── logback-spring.xml                 # logs to stderr
```

Add tools as Spring beans with `@McpTool` methods under `tools/`. Resources use `@McpResource`; prompts use `@McpPrompt`.

## Security

- `/mcp` requires the configured bearer token in bearer mode when `MCP_BEARER_TOKEN` is set.
- In OAuth mode `/mcp` requires a non-empty Bearer token but does not validate it locally; Firefly/importer reject invalid tokens on Firefly calls. `list_import_flows` and `validate_import_flow` do not call Firefly.
- `/actuator/health` is public.
- OAuth metadata and `/oauth/authorize` / `/oauth/token` proxy endpoints are public.
- Use TLS or a reverse proxy if the server is reachable beyond localhost.
- The Firefly PAT and OAuth tokens grant full Firefly API access as that user; keep them in `.env`/Open WebUI, not in prompts.

## Logging

Logs go to stderr (visible through `docker logs`). Request logs include method, path, HTTP status and duration. Query strings, request bodies, headers, bearer tokens, secrets and file contents are never logged. OAuth redirects log only the target scheme/host/path, and importer calls log only the request path and status.
