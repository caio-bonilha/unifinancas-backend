# UniFinanças — Backend

API REST do **UniFinanças**, sistema de gestão financeira pessoal e multiambiente para pessoas físicas e
famílias (não é voltado a empresas). Este repositório contém **apenas o backend**.

> Projeto da disciplina **Projeto de Extensão em Web Back-End** · Autor: Caio Cesar Bonilha dos Santos

## Visão geral

- Monólito modular em camadas (`domain` → `application` → `infrastructure` → `presentation`), com a regra de
  dependência verificada automaticamente por ArchUnit.
- Multi-tenant lógico: cada dado pertence a um **Ambiente Financeiro** e todo repositório recebe
  `ambienteFinanceiroId` explicitamente (isolamento entre tenants).
- API versionada (`/v1`), autenticação JWT (RS256) com refresh token rotativo.
- Processamento assíncrono por tabela de jobs (`job_execucao`) com worker interno — sem broker de mensagens.

## Stack

| Item | Tecnologia |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 3.3.4 (Web, Data JPA, Security, Validation, AOP, Mail) |
| Banco | PostgreSQL 18 (migrações com Flyway, IDs UUID v7) |
| Segurança | JWT (jjwt), bcrypt |
| Storage de documentos | Amazon S3 (MinIO no ambiente local) |
| Integrações | Resend/SMTP (e-mail), Firebase Cloud Messaging (push), Gemini/OpenAI (OCR com IA, opcional) |
| Documentos | Apache PDFBox, Tesseract (subprocesso), Apache POI |
| Resiliência / logs | Resilience4j, Logback JSON (logstash encoder) |
| Documentação da API | springdoc-openapi 2.6 (OpenAPI 3 + Swagger UI) |
| Testes | JUnit 5, Mockito, Spring Security Test, Testcontainers, ArchUnit |

## Pré-requisitos

- JDK 21
- Docker (PostgreSQL e MinIO locais; também usado pelos testes de integração via Testcontainers)
- Opcional: Tesseract (idioma `por`) para o OCR local de imagens; [k6](https://k6.io) para os testes de carga

## Como rodar localmente

```bash
# 1. variáveis do Docker Compose
cp .env.example .env          # Windows: Copy-Item .env.example .env

# 2. PostgreSQL + MinIO (cria o bucket de documentos)
docker compose up -d

# 3. API em http://localhost:8080 (profile "local" aponta o storage para o MinIO)
SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run
# PowerShell: $env:SPRING_PROFILES_ACTIVE = "local"; ./mvnw spring-boot:run
```

Em desenvolvimento, se `JWT_CHAVE_PRIVADA`/`JWT_CHAVE_PUBLICA` não forem definidas, a aplicação gera um
par RSA efêmero a cada start (os tokens deixam de valer ao reiniciar). **Não use isso em produção.**

### Comandos

| Objetivo | Comando |
|---|---|
| Compilar e empacotar | `./mvnw clean package` (gera `target/unifinancas-0.0.1-SNAPSHOT.jar`) |
| Rodar as migrations | automático: o Flyway aplica as migrations pendentes ao iniciar a API |
| Testes unitários + ArchUnit | `./mvnw test` |
| Todos os testes | `./mvnw verify` (exige Docker) |
| Subir o serviço | `./mvnw spring-boot:run` ou `java -jar target/unifinancas-0.0.1-SNAPSHOT.jar` |
| Imagem Docker | `docker build -t unifinancas-api .` e `docker run --env-file .env -p 8080:8080 unifinancas-api` |

### Variáveis de ambiente

Todas têm padrão para desenvolvimento em `src/main/resources/application.yml`. Nenhum valor abaixo é
credencial real.

| Variável | Padrão | Uso |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | `localhost`, `5432`, `unifinancas` | Endereço do PostgreSQL |
| `DB_USER`, `DB_PASSWORD` | `unifinancas` | Credenciais do banco |
| `JWT_CHAVE_PRIVADA`, `JWT_CHAVE_PUBLICA` | vazio | Par RSA em PEM para assinar o JWT |
| `JWT_KEY_ID` | `unifinancas-dev` | `kid` do token |
| `CORS_ORIGENS_PERMITIDAS` | `http://localhost:5173,http://localhost:5174` | Origens web autorizadas |
| `APP_URL_BASE` | `http://localhost:5173` | Base do link de redefinição de senha |
| `AUTH_REDEFINICAO_SENHA_VALIDADE` | `1h` | Validade do token de redefinição |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | vazio, `587` | SMTP (fallback de e-mail) |
| `MAIL_REMETENTE` | `unifinancas@example.com` | Remetente |
| `RESEND_API_KEY` | vazio | E-mail via Resend; vazio usa só SMTP |
| `FCM_CREDENCIAIS_PATH` | vazio | Credenciais do Firebase; vazio desliga o push |
| `STORAGE_S3_BUCKET`, `STORAGE_S3_REGION` | `unifinancas-documentos`, `us-east-1` | Bucket dos documentos |
| `STORAGE_S3_ENDPOINT_OVERRIDE`, `STORAGE_S3_ACCESS_KEY`, `STORAGE_S3_SECRET_KEY` | vazio | Endpoint e credenciais (MinIO local) |
| `STORAGE_S3_URL_VALIDADE_MINUTOS` | `15` | Validade da URL assinada |
| `DOCUMENTOS_PURGA_RETENCAO_DIAS` | `30` | Dias até apagar em definitivo um documento excluído |
| `JOBS_PURGA_DOCUMENTO_CRON` | `0 30 3 * * *` | Horário da purga |
| `OCR_CONFIANCA_MINIMA` | `0.60` | Confiança mínima do OCR local |
| `OCR_TESSERACT_COMANDO`, `OCR_TESSERACT_IDIOMA`, `OCR_TESSERACT_DPI`, `OCR_TESSERACT_TIMEOUT` | `tesseract`, `por`, `300`, `60s` | OCR local |
| `OCR_IA_PROVEDOR` | `gemini` | Provedor da etapa de IA (`gemini` ou `openai`) |
| `GEMINI_API_KEY`, `GEMINI_MODELO`, `GEMINI_BASE_URL`, `GEMINI_TIMEOUT` | vazio, `gemini-2.0-flash`, API Google, `30s` | IA de visão (opcional) |
| `OPENAI_API_KEY`, `OPENAI_MODELO`, `OPENAI_BASE_URL`, `OPENAI_TIMEOUT` | vazio, `gpt-4o-mini`, API OpenAI, `30s` | IA de visão (alternativa) |
| `SWAGGER_HABILITADO` | `true` | Liga ou desliga o Swagger UI e a especificação OpenAPI |

O `.env.example` também define as variáveis do Docker Compose (`POSTGRES_*`, `MINIO_*`).

## Testes

```bash
./mvnw -B verify    # unitários + ArchUnit + integração (Testcontainers; exige Docker ligado)
./mvnw test         # só unitários e ArchUnit
```

Com Docker Engine recente, o Testcontainers 1.19.8 (vindo do Spring Boot 3.3.4) não consegue falar com o
Docker; e a suíte de integração completa precisa de uma JVM por classe, porque cada classe recria o contêiner
PostgreSQL. Nesses casos, rode:

```bash
./mvnw verify -Dtestcontainers.version=1.21.4 -DreuseForks=false
```

O ArchUnit (`src/test/java/.../architecture/ArchitectureTest.java`) falha o build se `domain` importar
`infrastructure`/`presentation` ou se um repositório for declarado sem `ambienteFinanceiroId`.
A integração contínua está em `.github/workflows/ci.yml` (build, testes e revisão de dependências em PR).

Teste de carga leve (RPerf-03, p95 < 400 ms): ver [`perf/k6/README.md`](perf/k6/README.md).

## Estrutura

```text
src/main/java/br/com/unifinancas/
 ├── domain/          # entidades, regras de negócio, eventos, interfaces de repositório
 ├── application/     # casos de uso e portas para a infraestrutura
 ├── infrastructure/  # JPA, segurança, storage, OCR, notificações, jobs
 ├── presentation/    # controllers REST, DTOs, tratamento de erros
 └── shared/          # configuração e utilitários sem regra de negócio
src/main/resources/db/migration/   # migrações Flyway (V1 … V37)
perf/k6/                           # teste de carga
```

## API

Todas as rotas ficam sob `/v1`. Exceto `/v1/auth/*`, exigem `Authorization: Bearer <token>` e o header
`X-Ambiente-Financeiro-Id` (tenant ativo). Grupos de recursos:

`auth` · `ambientes` (+ membros e convites) · `contas-bancarias` · `movimentacoes` · `lancamentos` ·
`lancamentos-recorrentes` · `categorias` · `contatos` · `orcamentos-metas` · `notificacoes` · `dispositivos` ·
`dashboard` · `relatorios` · `cartoes` (+ faturas) · `compras` · `vendas` · `documentos` · `importacoes` ·
`usuarios/me`.

### Swagger / OpenAPI

Com a API rodando, a documentação interativa fica em:

- **Swagger UI:** <http://localhost:8080/swagger-ui.html>
- **Especificação OpenAPI (JSON):** <http://localhost:8080/v3/api-docs>

As duas rotas são públicas. Para testar rotas protegidas pelo Swagger UI: faça `POST /v1/auth/login` (ou
`/v1/auth/cadastro`), clique em **Authorize** e cole o `accessToken`; nas rotas que pedem, informe o
`X-Ambiente-Financeiro-Id` devolvido no cadastro (ou listado em `GET /v1/ambientes`). Para desligar a
documentação num ambiente, use `SWAGGER_HABILITADO=false`.

## Documentação

O Levantamento Técnico de Necessidades e a Documentação Técnica do backend (requisitos, arquitetura,
modelo de dados, API, testes e operação) são entregues como documentos separados e referenciam este repositório.

## Licença

Projeto acadêmico. Nenhuma licença de uso foi definida.
