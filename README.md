# 🎲 RPG Campaign Manager API

🇧🇷 [Leia em português](README.pt-BR.md)

[![CI/CD](https://github.com/DioMenuzzo/rpg-campaign-manager-api/actions/workflows/ci.yml/badge.svg)](https://github.com/DioMenuzzo/rpg-campaign-manager-api/actions/workflows/ci.yml)

Backend for managing tabletop RPG campaigns (D&D 5e, Ordem Paranormal, 3D&T Alpha and others): campaigns, player characters, NPCs and session scheduling/history.

A personal project with two goals: to be a real tool I use as a game master, and to serve as a portfolio piece covering the stack commonly required for backend/cloud developer roles.

**Stack:** Java 21 · Spring Boot 3.5 · Spring Data JPA · PostgreSQL 17 · Flyway · Spring Data MongoDB · MongoDB 8 · Spring Security + JWT · Bean Validation · springdoc-openapi · JUnit 5 + Mockito + Testcontainers · Docker · GitHub Actions · AWS (EC2, RDS, Systems Manager, IAM OIDC) · MongoDB Atlas · GHCR

---

## Roadmap

| Stage | Deliverable | Status |
|---|---|---|
| 1 | REST API (CRUD for Campaign, Character, NPC and Session) with Spring Boot + PostgreSQL on Docker | ✅ |
| 2 | Flexible character sheets in **MongoDB** (each RPG system has a different structure) | ✅ |
| 3 | **AWS** deployment: Docker on EC2 + RDS PostgreSQL + MongoDB Atlas, with automated CI/CD (GitHub Actions → GHCR → SSM) | ✅ |
| 4 | **Accounts and permissions:** sign-up/login with JWT, game master and player roles per campaign, invite codes | ✅ |
| 5 | Inventory and abilities with quick actions (use an item, spend a use, short/long rest) | ⏳ |
| 6 | Mobile-first web app (**React + TypeScript**, installable as a PWA) so players can check their character at the table | ⏳ |
| 7 | HTTPS with a domain (Nginx + Let's Encrypt) | ⏳ |
| 8 | Asynchronous notifications for scheduled sessions via a message queue (**RabbitMQ** or **SQS**) | ⏳ |
| 9 | Extras: dice roller, initiative tracker, campaign journal, images on S3, Prometheus + Grafana, ELK, minikube | ⏳ |

---

## Deployment (AWS) and CI/CD

The API runs on AWS and is redeployed automatically on every push to `main`.

```mermaid
flowchart LR
    dev([git push main]) --> gh

    subgraph gh [GitHub Actions]
        direction TB
        t[Build + tests<br/>Testcontainers] --> img[Build image<br/>push to GHCR] --> dep[Deploy job]
    end

    dep -- "OIDC: short-lived credentials<br/>(no stored AWS keys)" --> sts[AWS STS]
    dep -- "ssm:SendCommand" --> ssm[AWS Systems Manager]

    subgraph aws [AWS us-east-1]
        direction TB
        ec2[EC2 t3.micro<br/>Docker container<br/>Elastic IP, port 80]
        rds[(RDS PostgreSQL 17<br/>private, no public access)]
        ec2 --> rds
    end

    ssm -- "docker pull + restart" --> ec2
    ghcr[(GHCR image)] -.-> ec2
    ec2 --> atlas[(MongoDB Atlas<br/>IP allowlist)]
    users([Clients]) -- HTTP --> ec2
```

**Pipeline** (`.github/workflows/ci.yml`):

1. **Build and tests:** `mvn verify` with real PostgreSQL and MongoDB containers (Testcontainers). Pull requests stop here.
2. **Image:** builds the Docker image and publishes it to the GitHub Container Registry, tagged `latest` and with the commit SHA.
3. **Deploy:** assumes an IAM role through **GitHub OIDC** (no long-lived AWS keys in the repository), sends a command to the instance through **AWS Systems Manager** (`docker pull` + recreate the container, no inbound SSH needed), then polls `/actuator/health/readiness` until the new version answers.

**Infrastructure and security decisions:**

- **Least privilege for CI:** the deploy role trusts only this repository's `main` branch (matched by the immutable owner/repository IDs in the OIDC `sub` claim) and may only run `AWS-RunShellScript` on this one instance.
- **No secrets in the image or repository:** database credentials live only on the server (`/home/ec2-user/rpg.env`, mode 600) and reach the container as environment variables.
- **Network isolation:** RDS has no public access; only the instance's security group can reach it. MongoDB Atlas accepts connections only from the instance's Elastic IP. SSH is open only to the maintainer's IP.
- **Zero-cost setup:** AWS free plan (t3.micro + db.t4g.micro + gp3 storage, covered by free-tier credits) and the MongoDB Atlas free cluster, with a zero-spend budget alert. ECS + load balancer was deliberately left for a later stage, since an ALB alone would consume most of the credits.
- **Same container everywhere:** the image that passed the tests is the one deployed; local, CI and production all run PostgreSQL 17 and the same Spring profiles, differing only by environment variables.

---

## Running locally

### Option 1 — everything in Docker (only Docker required)

```bash
docker compose up --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

Compose starts PostgreSQL, MongoDB and the API with the `dev` profile, which loads sample data (two campaigns, characters, an NPC and sessions).
To start without sample data: `SPRING_PROFILES_ACTIVE=default docker compose up --build`.

### Option 2 — database in Docker, API in your IDE

```bash
docker compose up -d postgres mongo
```

Then import it as an existing Maven project and run `RpgManagerApplication` (add `-Dspring.profiles.active=dev` to the VM arguments for sample data), or from the command line:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### Tests

```bash
mvn verify
```

Integration tests use **Testcontainers**: they start real PostgreSQL and MongoDB containers, run the Flyway migrations and exercise the API through MockMvc. Docker must be running.

---

## Accounts and permissions

Every route except sign-up, login, health checks and Swagger requires a token: `Authorization: Bearer <token>`. In Swagger UI, call `/api/auth/login`, copy `accessToken` and paste it into **Authorize**.

Roles are **per campaign**: whoever creates a campaign is its game master (`GM`), and people who join with the invite code are players (`PLAYER`). The same person can run one table and play at another.

| Action | Game master | Player | Not a member |
|---|---|---|---|
| See the campaign, characters, sheets, NPCs and sessions | ✅ | ✅ | `404` |
| See NPC secret notes | ✅ | hidden | `404` |
| Edit the campaign, NPCs and sessions; manage invites | ✅ | `403` | `404` |
| Create a character | ✅ | ✅ (owned by the player) | `404` |
| Edit or delete a character and its sheet | ✅ any | ✅ only their own | `404` |

Non-members get `404` rather than `403`, so nobody can discover other people's campaigns by probing ids. Passwords are stored as BCrypt hashes; tokens are HS256 JWTs signed with `RPG_JWT_SECRET` and expire after 7 days by default.

In the `dev` profile the seed creates two accounts: `mestre@rpg.local` / `mestre123` (game master of both sample campaigns) and `jogador@rpg.local` / `jogador123` (player in "A Maldição de Valdren", invite code `VALDREN7`).

## Endpoints

Child resources are nested under their campaign, so a character, NPC or session can only be reached through the campaign it belongs to.

| Method | Route | Description |
|---|---|---|
| POST | `/api/auth/register` | Create an account (returns a token) |
| POST | `/api/auth/login` | Log in (returns a token) |
| GET | `/api/auth/me` | Current user |
| GET | `/api/me/characters` | My characters across all campaigns |
| POST | `/api/campaigns/join` | Join a campaign with an invite code |
| GET | `/api/campaigns/{id}/members` | Game master and players |
| DELETE | `/api/campaigns/{id}/members/{userId}` | Remove a player (GM) or leave (the player) |
| POST / DELETE | `/api/campaigns/{id}/invite-code` | Generate a new invite code / disable invites (GM) |
| GET | `/api/campaigns?gameSystem=&status=&page=&size=&sort=` | My campaigns, with my role in each (optional filters) |
| POST | `/api/campaigns` | Create a campaign (you become its GM) |
| GET / PUT / DELETE | `/api/campaigns/{id}` | Get / update / delete (cascading delete) |
| GET / POST | `/api/campaigns/{id}/characters` | List / create characters |
| GET / PUT / DELETE | `/api/campaigns/{id}/characters/{characterId}` | |
| PUT | `/api/campaigns/{id}/characters/{characterId}/owner` | Assign the character to a player (GM) |
| GET / PUT / DELETE | `/api/campaigns/{id}/characters/{characterId}/sheet` | Character sheet (MongoDB), with derived values |
| GET / POST | `/api/campaigns/{id}/npcs?attitude=` | List (filter by attitude) / create NPCs |
| GET / PUT / DELETE | `/api/campaigns/{id}/npcs/{npcId}` | |
| GET / POST | `/api/campaigns/{id}/sessions?status=` | List (filter by status) / schedule sessions |
| GET / PUT / DELETE | `/api/campaigns/{id}/sessions/{sessionId}` | Reschedule, complete with a summary, cancel |

### Examples

```bash
# Log in and keep the token
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"mestre@rpg.local","password":"mestre123"}' | jq -r .accessToken)

# Create a campaign
curl -X POST localhost:8080/api/campaigns -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Protocolo Silêncio","gameSystem":"ORDEM_PARANORMAL","gameMaster":"GM"}'

# Add an NPC
curl -X POST localhost:8080/api/campaigns/1/npcs -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Dr. Halvorsen","role":"Informant","attitude":"NEUTRAL","secretNotes":"Works for the cult"}'

# Schedule a session
curl -X POST localhost:8080/api/campaigns/1/sessions -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"sessionNumber":3,"title":"The lost file","scheduledAt":"2026-12-05T20:00:00-03:00"}'
```

### Character sheets

Each campaign has a game system, and a character's sheet must match it. The `system` field selects the format:

| `system` | Format |
|---|---|
| `DND_5E` | Species, classes (multiclass supported), ability scores, HP, AC, saving throws, skills (proficiency/expertise), spell slots, spells, inventory, features |
| `ORDEM_PARANORMAL` | Class, origin, trail, NEX (0 allowed for civilians), attributes, PV/PE/Sanity, skills with training degree, rituals by element and circle, powers, inventory |
| `TRES_D_T_ALPHA` | 3D&T Alpha: the five characteristics (F, H, R, A, PdF), PV/PM, advantages and disadvantages with point costs, skills, spells, kit, inventory |
| `OTHER` | Free-form `fields` object, for systems without a dedicated model |

Ordem Paranormal enum values keep the game's official Portuguese terms (`OCULTISTA`, `TREINADO`, `CONHECIMENTO`...). For 3D&T Alpha, derived values include melee/ranged attack (FA) and defense (FD) before the 1d6 roll, base PV/PM (R×5) and points spent/remaining.

```bash
curl -X PUT localhost:8080/api/campaigns/1/characters/1/sheet -H "Content-Type: application/json" -d '{
  "system": "DND_5E",
  "species": "Halfling",
  "classes": [{"name": "Rogue", "subclass": "Thief", "level": 5}],
  "abilities": {"strength": 8, "dexterity": 16, "constitution": 14, "intelligence": 10, "wisdom": 13, "charisma": 12},
  "hitPoints": {"max": 33, "current": 33},
  "armorClass": 15,
  "savingThrowProficiencies": ["DEX", "INT"],
  "skills": [{"skill": "STEALTH", "level": "EXPERTISE"}, {"skill": "PERCEPTION"}]
}'
```

The response echoes the sheet and adds computed values, so clients don't need to reimplement the rules:

```json
"derived": {
  "totalLevel": 5,
  "proficiencyBonus": 3,
  "abilityModifiers": { "STR": -1, "DEX": 3, "CON": 2, "INT": 0, "WIS": 1, "CHA": 1 },
  "skills": { "STEALTH": 9, "PERCEPTION": 4, "...": "..." },
  "initiative": 3,
  "passivePerception": 14
}
```

### Errors (RFC 9457 — Problem Details)

```json
{
  "type": "about:blank",
  "title": "Dados inválidos",
  "status": 400,
  "detail": "Um ou mais campos não passaram na validação.",
  "instance": "/api/campaigns",
  "errors": { "name": "must not be blank", "gameSystem": "must not be null" }
}
```

`401` without a valid token, `403` when your role doesn't allow the action, `404` for missing resources (or resources from another campaign, or a campaign you're not part of), `409` for conflicts (e.g. a duplicate session number or a concurrent sheet edit), `422` for business rule violations (e.g. a D&D sheet in an Ordem Paranormal campaign). Error messages are currently in Portuguese, the language of the tables I run.

---

## Architecture and design decisions

```
src/main/java/com/rpgmanager
├── auth/         Sign-up, login, JWT issuing/validation, Spring Security config
├── user/         AppUser
├── membership/   CampaignMember (GM/PLAYER), CampaignAccess (permission rules), invites
├── campaign/     Campaign, CampaignService, CampaignController, dto/
├── character/    PlayerCharacter (PC), ...
├── npc/          Npc, ...
├── session/      GameSession (schedule + history), ...
├── sheet/        Character sheets in MongoDB: model/dnd, model/ordem, FreeformSheet
├── common/       BaseEntity, exceptions and global handler
└── config/       OpenAPI
```

- **Package by feature** (not by layer): each module keeps its entity, repository, service, controller and DTOs together, which makes it easier to extract a module into its own service later.
- **DTOs as `record`s**: the API never exposes JPA entities; validation lives on the input DTOs.
- **Flyway owns the schema** (`ddl-auto: validate`): database changes are versioned and reviewable. Sample data lives in a repeatable migration loaded only by the `dev` profile.
- **Cascading deletes in the database** (`ON DELETE CASCADE`) instead of JPA collections on the campaign, so deleting a campaign doesn't load entire child lists into memory.
- **`PlayerCharacter`** instead of `Character`, to avoid clashing with `java.lang.Character`.
- **Configuration via environment variables** (`RPG_DB_URL`, `RPG_DB_USERNAME`, `RPG_DB_PASSWORD`, `RPG_MONGO_URI`, `RPG_JWT_SECRET`, `RPG_JWT_TTL`, `RPG_PORT`), prefixed with `RPG_` so they never collide with variables already set on the host, used unchanged in production (RDS + Atlas).
- **Stateless authentication with Spring's own resource server:** the API issues and validates its own HS256 JWTs (Nimbus), no external identity provider and no extra JWT library. The app refuses to start without a secret of at least 32 bytes.
- **Authorization lives in the domain, not in URL rules:** Spring Security only answers "who are you?"; `CampaignAccess` answers "what can you do in this campaign?", because the answer depends on your role in each campaign.
- **Actuator health probes** (`/actuator/health/liveness` and `/readiness`), used by the Docker `HEALTHCHECK` and by the deploy job to confirm a new version is up.
- **Polyglot persistence:** relational, strongly linked data (campaigns, characters, NPCs, sessions) lives in PostgreSQL; character sheets, whose shape changes per game system, live in MongoDB. Each store is used where its model fits.
- **One contract for API and storage:** sheets are typed Java records with Bean Validation, deserialized polymorphically by Jackson from the `system` field. The same mapping converts them to and from the Mongo document, so the database never stores Java class names and adding a sheet field needs no migration.
- **Cross-store consistency without distributed transactions:** deleting a character or campaign publishes a domain event; a `@TransactionalEventListener(AFTER_COMMIT)` removes the matching sheets from MongoDB only after PostgreSQL commits. A failed cleanup leaves a harmless orphan (sheets are always accessed through an existing character), an explicit eventual-consistency trade-off.
- **Optimistic locking** (`@Version`) on sheets: two concurrent edits return `409` instead of silently overwriting each other.
- **Derived values are computed, never stored** (modifiers, proficiency bonus, skill bonuses), so they can't drift from the sheet.
- **Sessions store `scheduledAt` in UTC** with a `(status, scheduled_at)` index, the basis for the notifications job that finds upcoming sessions and publishes them to the queue.

### Hooks for upcoming stages

- **New game systems (e.g. 3DeT Victory):** a new record implementing `CharacterSheetData`, registered in `@JsonSubTypes`, plus a value in `GameSystem` (with a Flyway migration for the check constraint).
- **Notifications (queue):** `GameSessionService.create/update` publishes a `SessionScheduled` event when a session is `SCHEDULED`; a consumer sends the notification.
