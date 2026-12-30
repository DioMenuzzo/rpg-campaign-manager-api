# 🎲 RPG Campaign Manager API

🇺🇸 [Read in English](README.md)

[![CI/CD](https://github.com/DioMenuzzo/rpg-campaign-manager-api/actions/workflows/ci.yml/badge.svg)](https://github.com/DioMenuzzo/rpg-campaign-manager-api/actions/workflows/ci.yml)

Backend para gerenciar campanhas de RPG de mesa (D&D 5e, Ordem Paranormal, 3D&T Alpha e outros): campanhas, personagens, NPCs e histórico/agenda de sessões.

Projeto com dois objetivos: ser uma ferramenta real de apoio ao mestre e servir de portfólio cobrindo a stack de vagas backend/cloud.

**Stack:** Java 21 · Spring Boot 3.5 · Spring Data JPA · PostgreSQL 17 · Flyway · Spring Data MongoDB · MongoDB 8 · Spring Security + JWT · Bean Validation · springdoc-openapi · JUnit 5 + Mockito + Testcontainers · Docker · GitHub Actions · AWS (EC2, RDS, Systems Manager, IAM OIDC) · MongoDB Atlas · GHCR

---

## Roadmap

| Etapa | Entrega | Status |
|---|---|---|
| 1 | API REST (CRUD de Campanha, Personagem, NPC e Sessão) com Spring Boot + PostgreSQL via Docker | ✅ |
| 2 | Fichas de personagem flexíveis em **MongoDB** (cada sistema tem estrutura diferente) | ✅ |
| 3 | Deploy na **AWS**: Docker no EC2 + RDS PostgreSQL + MongoDB Atlas, com CI/CD automatizado (GitHub Actions → GHCR → SSM) | ✅ |
| 4 | **Contas e permissões:** cadastro e login com JWT, papéis de mestre e jogador por campanha, códigos de convite | ✅ |
| 5 | Inventário e habilidades com ações rápidas (usar item, gastar uso, descanso curto/longo) | ⏳ |
| 6 | Web app pensado para celular (**React + TypeScript**, instalável como PWA) para os jogadores consultarem o personagem na mesa | ⏳ |
| 7 | HTTPS com domínio (Nginx + Let's Encrypt) | ⏳ |
| 8 | Notificação assíncrona de sessão agendada via fila (**RabbitMQ** ou **SQS**) | ⏳ |
| 9 | Extras: rolagem de dados, controle de iniciativa, diário da campanha, imagens no S3, Prometheus + Grafana, ELK, minikube | ⏳ |

---

## Deploy (AWS) e CI/CD

A API roda na AWS e é atualizada automaticamente a cada push no `main`.

```mermaid
flowchart LR
    dev([git push main]) --> gh

    subgraph gh [GitHub Actions]
        direction TB
        t[Build + testes<br/>Testcontainers] --> img[Gera imagem<br/>publica no GHCR] --> dep[Job de deploy]
    end

    dep -- "OIDC: credenciais temporárias<br/>(sem chaves AWS guardadas)" --> sts[AWS STS]
    dep -- "ssm:SendCommand" --> ssm[AWS Systems Manager]

    subgraph aws [AWS us-east-1]
        direction TB
        ec2[EC2 t3.micro<br/>container Docker<br/>Elastic IP, porta 80]
        rds[(RDS PostgreSQL 17<br/>privado, sem acesso público)]
        ec2 --> rds
    end

    ssm -- "docker pull + restart" --> ec2
    ghcr[(Imagem no GHCR)] -.-> ec2
    ec2 --> atlas[(MongoDB Atlas<br/>lista de IPs liberados)]
    users([Clientes]) -- HTTP --> ec2
```

**Pipeline** (`.github/workflows/ci.yml`):

1. **Build e testes:** `mvn verify` com PostgreSQL e MongoDB reais em containers (Testcontainers). Pull requests param aqui.
2. **Imagem:** gera a imagem Docker e publica no GitHub Container Registry, com as tags `latest` e o SHA do commit.
3. **Deploy:** assume um papel do IAM via **OIDC do GitHub** (sem chaves AWS de longa duração no repositório), manda um comando para a instância pelo **AWS Systems Manager** (`docker pull` e recriação do container, sem precisar de SSH de entrada) e consulta o `/actuator/health/readiness` até a nova versão responder.

**Decisões de infraestrutura e segurança:**

- **Menor privilégio no CI:** o papel de deploy só confia na branch `main` deste repositório (identificada pelos IDs imutáveis de dono e repositório no claim `sub` do OIDC) e só pode rodar `AWS-RunShellScript` nesta instância.
- **Nenhum segredo na imagem ou no repositório:** as credenciais dos bancos ficam só no servidor (`/home/ec2-user/rpg.env`, permissão 600) e chegam ao container como variáveis de ambiente.
- **Isolamento de rede:** o RDS não tem acesso público; só o security group da instância chega nele. O MongoDB Atlas só aceita conexões do Elastic IP da instância. O SSH fica aberto apenas para o IP do mantenedor.
- **Custo zero:** plano gratuito da AWS (t3.micro + db.t4g.micro + disco gp3, cobertos pelos créditos) e cluster gratuito do MongoDB Atlas, com alerta de orçamento zero. ECS com load balancer ficou para uma etapa futura de propósito, porque só o ALB consumiria boa parte dos créditos.
- **O mesmo container em todo lugar:** a imagem que passou nos testes é a que vai para produção; local, CI e produção usam PostgreSQL 17 e os mesmos profiles do Spring, mudando só as variáveis de ambiente.

---

## Como rodar

### Opção 1 — tudo em Docker (só precisa do Docker instalado)

```bash
docker compose up --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

O compose sobe PostgreSQL, MongoDB e a API com o profile `dev`, que carrega dados de exemplo (duas campanhas, personagens, um NPC e sessões).
Para subir sem os dados de exemplo: `SPRING_PROFILES_ACTIVE=default docker compose up --build`.

### Opção 2 — banco no Docker, API na IDE (Eclipse/IntelliJ)

```bash
docker compose up -d postgres mongo
```

Depois importe como **Existing Maven Project** e rode `RpgManagerApplication` (adicione `-Dspring.profiles.active=dev` nos VM arguments para ter dados de exemplo), ou pela linha de comando:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### Testes

```bash
mvn verify
```

Os testes de integração usam **Testcontainers**: sobem PostgreSQL e MongoDB reais em containers, rodam as migrations do Flyway e exercitam a API via MockMvc. Precisa do Docker rodando.

---

## Contas e permissões

Toda rota exige token, menos cadastro, login, health check e Swagger: `Authorization: Bearer <token>`. No Swagger, chame `/api/auth/login`, copie o `accessToken` e cole em **Authorize**.

Os papéis são **por campanha**: quem cria a campanha é o mestre dela (`GM`), e quem entra pelo código de convite é jogador (`PLAYER`). A mesma pessoa pode mestrar uma mesa e jogar em outra.

| Ação | Mestre | Jogador | Quem não participa |
|---|---|---|---|
| Ver campanha, personagens, fichas, NPCs e sessões | ✅ | ✅ | `404` |
| Ver as notas secretas dos NPCs | ✅ | ocultas | `404` |
| Editar campanha, NPCs e sessões; gerenciar convites | ✅ | `403` | `404` |
| Criar personagem | ✅ | ✅ (já nasce do jogador) | `404` |
| Editar ou excluir personagem e ficha | ✅ qualquer um | ✅ só os próprios | `404` |

Quem não participa recebe `404` em vez de `403`, para ninguém descobrir campanhas dos outros testando ids. As senhas são guardadas como hash BCrypt; os tokens são JWT HS256 assinados com `RPG_JWT_SECRET` e valem 7 dias por padrão.

No profile `dev`, o seed cria duas contas: `mestre@rpg.local` / `mestre123` (mestre das duas campanhas de exemplo) e `jogador@rpg.local` / `jogador123` (jogador em "A Maldição de Valdren", código de convite `VALDREN7`).

## Endpoints

Todos os recursos filhos ficam aninhados na campanha, o que garante que um personagem/NPC/sessão só é acessível pela campanha a que pertence.

| Método | Rota | Descrição |
|---|---|---|
| POST | `/api/auth/register` | Cria uma conta (devolve o token) |
| POST | `/api/auth/login` | Faz login (devolve o token) |
| GET | `/api/auth/me` | Usuário atual |
| GET | `/api/me/characters` | Meus personagens em todas as campanhas |
| POST | `/api/campaigns/join` | Entra numa campanha com o código de convite |
| GET | `/api/campaigns/{id}/members` | Mestre e jogadores |
| DELETE | `/api/campaigns/{id}/members/{userId}` | Remove um jogador (mestre) ou sai da campanha (o próprio jogador) |
| POST / DELETE | `/api/campaigns/{id}/invite-code` | Gera um novo código de convite / desliga os convites (mestre) |
| GET | `/api/campaigns?gameSystem=&status=&page=&size=&sort=` | Minhas campanhas, com meu papel em cada uma (filtros opcionais) |
| POST | `/api/campaigns` | Cria campanha (quem cria vira o mestre) |
| GET / PUT / DELETE | `/api/campaigns/{id}` | Busca / atualiza / remove (remoção em cascata) |
| GET / POST | `/api/campaigns/{id}/characters` | Lista / cria personagens |
| GET / PUT / DELETE | `/api/campaigns/{id}/characters/{characterId}` | |
| PUT | `/api/campaigns/{id}/characters/{characterId}/owner` | Define o jogador dono do personagem (mestre) |
| GET / PUT / DELETE | `/api/campaigns/{id}/characters/{characterId}/sheet` | Ficha do personagem (MongoDB), com valores calculados |
| GET / POST | `/api/campaigns/{id}/npcs?attitude=` | Lista (filtro por atitude) / cria NPCs |
| GET / PUT / DELETE | `/api/campaigns/{id}/npcs/{npcId}` | |
| GET / POST | `/api/campaigns/{id}/sessions?status=` | Lista (filtro por status) / agenda sessões |
| GET / PUT / DELETE | `/api/campaigns/{id}/sessions/{sessionId}` | Remarcar, concluir com resumo, cancelar |

### Exemplos

```bash
# Fazer login e guardar o token
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"mestre@rpg.local","password":"mestre123"}' | jq -r .accessToken)

# Criar campanha
curl -X POST localhost:8080/api/campaigns -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Protocolo Silêncio","gameSystem":"ORDEM_PARANORMAL","gameMaster":"Mestre"}'

# Adicionar NPC
curl -X POST localhost:8080/api/campaigns/1/npcs -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Dr. Halvorsen","role":"Informante","attitude":"NEUTRAL","secretNotes":"Trabalha para a seita"}'

# Agendar sessão
curl -X POST localhost:8080/api/campaigns/1/sessions -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"sessionNumber":3,"title":"O arquivo perdido","scheduledAt":"2026-12-05T20:00:00-03:00"}'
```

### Fichas de personagem

Cada campanha tem um sistema de RPG, e a ficha do personagem precisa ser do mesmo sistema. O campo `system` define o formato:

| `system` | Formato |
|---|---|
| `DND_5E` | Espécie, classes (com multiclasse), atributos, PV, CA, salvaguardas, perícias (proficiência/especialização), espaços de magia, magias, inventário, características |
| `ORDEM_PARANORMAL` | Classe, origem, trilha, NEX (aceita 0 para civis), atributos, PV/PE/Sanidade, perícias com grau de treinamento, rituais por elemento e círculo, poderes, inventário |
| `TRES_D_T_ALPHA` | 3D&T Alpha: as cinco Características (F, H, R, A, PdF), PV/PM, vantagens e desvantagens com custo em pontos, perícias, magias, kit, inventário |
| `OTHER` | Objeto `fields` livre, para sistemas sem modelo próprio |

Exemplo:

```bash
curl -X PUT localhost:8080/api/campaigns/1/characters/1/sheet -H "Content-Type: application/json" -d '{
  "system": "ORDEM_PARANORMAL",
  "characterClass": "OCULTISTA",
  "nex": 10,
  "attributes": {"agility": 1, "strength": 1, "intellect": 3, "presence": 2, "vigor": 1},
  "hitPoints": {"max": 13, "current": 13},
  "effortPoints": {"max": 6, "current": 6},
  "sanity": {"max": 24, "current": 18},
  "skills": [{"skill": "OCULTISMO", "training": "TREINADO"}],
  "rituals": [{"name": "Decadência", "element": "MORTE", "circle": 1}]
}'
```

A resposta devolve a ficha e um bloco `derived` com valores calculados (modificadores, bônus de proficiência, bônus de perícias, percepção passiva, porcentagem de sanidade, FA/FD do 3D&T antes da rolagem de 1d, PV/PM base, pontos gastos e restantes...), para que nenhum cliente precise reimplementar as regras.

### Erros (RFC 9457 — Problem Details)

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

`401` sem token válido, `403` quando o seu papel não permite a ação, `404` para recurso inexistente (ou de outra campanha, ou de campanha da qual você não participa), `409` para conflitos (ex.: número de sessão repetido ou edição simultânea da ficha), `422` para regra de negócio violada (ex.: ficha de D&D numa campanha de Ordem Paranormal).

---

## Arquitetura e decisões

```
src/main/java/com/rpgmanager
├── auth/         Cadastro, login, emissão/validação de JWT, configuração do Spring Security
├── user/         AppUser
├── membership/   CampaignMember (GM/PLAYER), CampaignAccess (regras de permissão), convites
├── campaign/     Campaign, CampaignService, CampaignController, dto/
├── character/    PlayerCharacter (PC), ...
├── npc/          Npc, ...
├── session/      GameSession (agenda + histórico), ...
├── sheet/        Fichas no MongoDB: model/dnd, model/ordem, FreeformSheet
├── common/       BaseEntity, exceções e handler global
└── config/       OpenAPI
```

- **Pacotes por funcionalidade** (não por camada): cada módulo tem entidade, repositório, serviço, controller e DTOs juntos. Facilita extrair um módulo para outro serviço no futuro.
- **DTOs como `record`**: a API nunca expõe entidades JPA; validação fica nos DTOs de entrada.
- **Flyway como dono do schema** (`ddl-auto: validate`): mudanças no banco são versionadas e revisáveis. Dados de exemplo ficam numa migration repetível carregada só no profile `dev`.
- **Cascata no banco** (`ON DELETE CASCADE`) em vez de coleções JPA na campanha: evita carregar listas inteiras na memória para remover uma campanha.
- **`PlayerCharacter`** em vez de `Character`, para não colidir com `java.lang.Character`.
- **Configuração por variáveis de ambiente** (`RPG_DB_URL`, `RPG_DB_USERNAME`, `RPG_DB_PASSWORD`, `RPG_MONGO_URI`, `RPG_JWT_SECRET`, `RPG_JWT_TTL`, `RPG_PORT`), com prefixo `RPG_` para nunca colidir com variáveis que já existam na máquina, usadas sem alteração em produção (RDS + Atlas).
- **Autenticação sem estado com o resource server do próprio Spring:** a API emite e valida os próprios JWT HS256 (Nimbus), sem provedor de identidade externo e sem biblioteca extra de JWT. A aplicação se recusa a subir sem um segredo de pelo menos 32 bytes.
- **Permissão fica no domínio, não em regras de URL:** o Spring Security só responde "quem é você?"; o `CampaignAccess` responde "o que você pode fazer nesta campanha?", porque a resposta depende do seu papel em cada campanha.
- **Health probes do Actuator** (`/actuator/health/liveness` e `/readiness`) usados pelo `HEALTHCHECK` do Docker e pelo job de deploy para confirmar que a nova versão subiu.
- **Persistência poliglota:** dados relacionais e fortemente ligados (campanhas, personagens, NPCs, sessões) ficam no PostgreSQL; fichas, cujo formato muda por sistema, ficam no MongoDB. Cada banco é usado onde seu modelo faz sentido.
- **Um único contrato para API e armazenamento:** as fichas são records Java com Bean Validation, desserializados de forma polimórfica pelo Jackson a partir do campo `system`. O mesmo mapeamento converte para o documento do Mongo, então o banco não guarda nomes de classes Java e adicionar um campo à ficha não exige migration.
- **Consistência entre bancos sem transação distribuída:** remover um personagem ou campanha publica um evento de domínio; um `@TransactionalEventListener(AFTER_COMMIT)` apaga as fichas no MongoDB só depois do commit no PostgreSQL. Se a limpeza falhar, sobra uma ficha órfã inofensiva (fichas sempre são acessadas por um personagem existente): é uma troca explícita por consistência eventual.
- **Lock otimista** (`@Version`) nas fichas: duas edições simultâneas resultam em `409`, em vez de uma sobrescrever a outra em silêncio.
- **Valores derivados são calculados, nunca salvos** (modificadores, bônus de proficiência, bônus de perícias), então nunca ficam desatualizados em relação à ficha.
- **Sessões com `scheduledAt` em UTC** e índice `(status, scheduled_at)`: base para o job de notificações que busca sessões próximas e publica na fila.

### Ganchos para as próximas etapas

- **Novos sistemas (ex.: 3DeT Victory):** um novo record implementando `CharacterSheetData`, registrado em `@JsonSubTypes`, e um valor novo em `GameSystem` (com migration do Flyway para a constraint).
- **Notificações (fila):** `GameSessionService.create/update` publica um evento `SessionScheduled` quando a sessão está `SCHEDULED`; um consumidor envia a notificação.
