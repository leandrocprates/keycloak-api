# Spring API + Keycloak (OAuth2 / JWT)

API REST em **Spring Boot 3.3** (Java 21) que demonstra a proteção de endpoints com **OAuth2 Resource Server**, validando tokens **JWT** emitidos por um servidor de autorização externo (**Keycloak**).

Projeto de estudo / POC para entender a integração entre uma API Spring Boot e o Keycloak atuando como Identity Provider.

---

## Stack

- **Java 21**
- **Spring Boot 3.3.0**
  - `spring-boot-starter-web` — endpoints REST
  - `spring-boot-starter-security` — segurança
  - `spring-boot-starter-oauth2-resource-server` — validação de JWT
- **Maven** (com `spring-boot-maven-plugin`)
- **springdoc-openapi 2.5.0** — documentação interativa via Swagger UI / OpenAPI 3
- **Keycloak 24** (via Docker Compose)
- **PostgreSQL 15** (banco do Keycloak)

---

## Estrutura do projeto

```
spring-api/
├── pom.xml
├── docker-compose.yml
└── src/
    └── main/
        ├── java/com/example/demo/
        │   ├── Application.java          # Bootstrap Spring Boot
        │   ├── config/
        │   │   └── SecurityConfig.java   # SecurityFilterChain + OAuth2 JWT
        │   └── controller/
        │       └── TestController.java   # Endpoints de teste
        └── resources/
            └── application.yml           # issuer-uri do Keycloak
```

---

## Endpoints

| Método | Rota           | Acesso        | Descrição                          |
|--------|----------------|---------------|------------------------------------|
| GET    | `/api/public`  | Público       | Não exige autenticação             |
| GET    | `/api/secure`  | Autenticado   | Exige `Authorization: Bearer <JWT>`|
| GET    | `/swagger-ui.html` | Público   | Interface Swagger UI               |
| GET    | `/v3/api-docs` | Público       | Especificação OpenAPI 3 (JSON)     |

A API roda na porta **`8085`**.

---

## 📖 Documentação da API (Swagger / OpenAPI)

O projeto utiliza o **springdoc-openapi** para gerar a documentação da API automaticamente.

Após subir a aplicação, acesse:

- **Swagger UI:** [http://localhost:8085/swagger-ui.html](http://localhost:8085/swagger-ui.html)
- **OpenAPI JSON:** [http://localhost:8085/v3/api-docs](http://localhost:8085/v3/api-docs)

As rotas do Swagger estão **liberadas no `SecurityConfig`** (acesso público), portanto podem ser acessadas sem token JWT:

```java
.requestMatchers(
        "/swagger-ui.html",
        "/swagger-ui/**",
        "/v3/api-docs",
        "/v3/api-docs/**",
        "/swagger-resources/**",
        "/webjars/**"
).permitAll()
```

> 💡 Para testar o endpoint `/api/secure` diretamente pelo Swagger UI, clique em **Authorize** e informe o token no formato `Bearer <access_token>` obtido do Keycloak.

---

## Como funciona o fluxo de autenticação

1. O cliente solicita um **JWT** ao Keycloak (`http://localhost:8080`, realm `meurealm`).
2. Envia a requisição para a API com o header:
   ```
   Authorization: Bearer <access_token>
   ```
3. O Spring obtém as chaves públicas do Keycloak via `issuer-uri` (endpoint JWKS) e valida automaticamente:
   - Assinatura do token
   - Expiração (`exp`)
   - Emissor (`iss`)
4. Se o token for válido → a requisição prossegue. Caso contrário → `401 Unauthorized`.

---

## Pré-requisitos

- **Java 21**
- **Maven 3.9+**
- **Docker** e **Docker Compose** (para subir o Keycloak)

---

## Como executar

### 1. Subir o Keycloak + PostgreSQL

```bash
docker-compose up -d
```

Isso inicia:
- **PostgreSQL** em `localhost:5432`
- **Keycloak** em `http://localhost:8080` (admin / admin)

### 2. Configurar o realm no Keycloak

1. Acesse `http://localhost:8080` e faça login com `admin` / `admin`.
2. Crie um realm chamado **`meurealm`**.
3. Crie um **client** (ex.: `spring-api-client`) e um usuário para testes.

### 3. Rodar a aplicação Spring Boot

```bash
./mvnw spring-boot:run
```

A API ficará disponível em `http://localhost:8085`.

### 4. Testar os endpoints

**Endpoint público:**
```bash
curl http://localhost:8085/api/public
```

**Endpoint protegido (sem token → 401):**
```bash
curl -i http://localhost:8085/api/secure
```

**Endpoint protegido (com token):**
```bash
# Obtenha um token no Keycloak
TOKEN=$(curl -s -X POST \
  http://localhost:8080/realms/meurealm/protocol/openid-connect/token \
  -d "grant_type=password" \
  -d "client_id=spring-api-client" \
  -d "username=<usuario>" \
  -d "password=<senha>" | jq -r .access_token)

curl -H "Authorization: Bearer $TOKEN" http://localhost:8085/api/secure
```

---

## Configuração relevante

**`application.yml`**
```yaml
server:
  port: 8085

spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: http://localhost:8080/realms/meurealm
```

**`SecurityConfig.java`** define:
- CSRF desabilitado (API stateless)
- `/api/public/**` liberado
- Qualquer outra rota exige JWT válido
- Validação delegada ao `oauth2ResourceServer().jwt()`

---

## Testes Automatizados

Os testes cobrem os dois endpoints da API, incluindo os cenários de autenticação via JWT, sem depender de um Keycloak em execução.

### Estratégia

- `@WebMvcTest` — sobe apenas a camada web (sem contexto completo), tornando os testes rápidos.
- `@Import(SecurityConfig.class)` — inclui a configuração real de segurança nos testes.
- `@MockBean JwtDecoder` — substitui o bean de decodificação JWT por um mock, evitando que o Spring tente contatar o Keycloak para buscar as chaves JWKS.
- `SecurityMockMvcRequestPostProcessors.jwt()` — injeta diretamente um `JwtAuthenticationToken` válido no `SecurityContext`, simulando um usuário autenticado sem precisar gerar um JWT real.

### Casos de teste

| Teste | Endpoint | Token | HTTP esperado |
|-------|----------|-------|---------------|
| `publicEndpoint_semToken_retorna200` | `GET /api/public` | Nenhum | 200 OK |
| `secureEndpoint_semToken_retorna401` | `GET /api/secure` | Nenhum | 401 Unauthorized |
| `secureEndpoint_comJwtValido_retorna200` | `GET /api/secure` | JWT mockado (padrão) | 200 OK |
| `secureEndpoint_comJwtComClaims_retorna200` | `GET /api/secure` | JWT mockado com `sub`, `iss`, `email` | 200 OK |

### Arquivo de teste

```
src/test/java/com/example/demo/controller/TestControllerTest.java
```

### Como executar

```bash
mvn test
```

Saída esperada:

```
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Dependências de teste adicionadas ao `pom.xml`

```xml
<!-- JUnit 5, MockMvc, AssertJ -->
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-test</artifactId>
  <scope>test</scope>
</dependency>

<!-- SecurityMockMvcRequestPostProcessors.jwt() -->
<dependency>
  <groupId>org.springframework.security</groupId>
  <artifactId>spring-security-test</artifactId>
  <scope>test</scope>
</dependency>
```

---

## Próximos passos / ideias

- [ ] Autorização baseada em **roles/scopes** do JWT
- [ ] Configuração de **CORS**
- [ ] Dockerizar a própria API (Dockerfile + serviço no `docker-compose.yml`)
- [ ] Tratamento global de erros (`@RestControllerAdvice`)

---

## Licença

Projeto de estudo — uso livre.
