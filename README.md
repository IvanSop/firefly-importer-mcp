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

`auto_upload` reads files on the MCP server and sends them over HTTP to the importer. With Docker, mount the files into the container. The directory-based `autoimport` endpoint is not exposed.

`auto_upload` reads the secret from `FIREFLY_IMPORTER_AUTO_IMPORT_SECRET`; the secret is never a tool argument. Importer requirements:

- `AUTO_IMPORT_SECRET` set, at least 16 characters, equal to the MCP server value
- `CAN_POST_FILES=true`

Imports are synchronous. The default request timeout is 10 minutes.

## Authentication

Two independent bearer tokens.

| Token | Env var | Direction | Purpose |
| --- | --- | --- | --- |
| MCP access token | `MCP_BEARER_TOKEN` | Open WebUI/client → MCP | Protects `/mcp` with `Authorization: Bearer <token>` |
| Firefly Personal Access Token | `FIREFLY_III_ACCESS_TOKEN` | MCP → importer → Firefly III | Importer uses it for Firefly API calls |

### MCP access token
Set `MCP_BEARER_TOKEN` and configure the client to send it. In Open WebUI MCP connection settings:

- **URL**: `http://host.docker.internal:8080/mcp` (or the MCP service name)
- **Auth**: `Bearer`
- **Key**: value of `MCP_BEARER_TOKEN`

All requests to `/mcp` without the correct token get `401 Unauthorized`. `/actuator/health` stays public. If `MCP_BEARER_TOKEN` is empty, the MCP endpoint is unauthenticated (local development only; a warning is logged at startup).

### Firefly token
Create a Personal Access Token in Firefly III and set `FIREFLY_III_ACCESS_TOKEN` on the MCP server. The MCP server sends it to the importer as `Authorization: Bearer <token>` on every request. The importer's `SecretManager` uses the incoming bearer token for Firefly API calls.

This lets MCP work while the importer web UI keeps using OAuth login. MCP does not run OAuth itself.

The two tokens may be the same value, but they serve different purposes. If `FIREFLY_III_ACCESS_TOKEN` is empty, the importer falls back to its own configured token or OAuth session (which MCP requests cannot use).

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

For `auto_upload`, mount the directory containing the files and pass paths inside the container:

```bash
docker run --rm -p 8080:8080 \
  -v /host/imports:/imports:ro \
  ... \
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
| `MCP_BEARER_TOKEN` | (empty) | Bearer token required on `/mcp`; empty disables MCP auth |
| `FIREFLY_III_ACCESS_TOKEN` | (empty) | Firefly III Personal Access Token forwarded to the importer |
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
├── auth/BearerTokenAuthFilter.java    # MCP endpoint bearer auth
├── client/ImporterClient.java         # importer HTTP calls + Firefly bearer header
├── config/ImporterProperties.java     # firefly.importer.* settings
├── config/McpAuthProperties.java      # mcp.auth.* settings
├── config/ImporterClientConfiguration.java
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

- `/mcp` requires the configured bearer token when `MCP_BEARER_TOKEN` is set.
- `/actuator/health` is public.
- Use TLS or a reverse proxy if the server is reachable beyond localhost.
- The Firefly PAT grants full Firefly API access as that user; keep it in `.env` or secrets, not in prompts.
