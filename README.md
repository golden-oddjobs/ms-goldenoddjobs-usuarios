# ms-goldenoddjobs-usuarios

Microservicio de **perfil de usuario** y **asignación de rol** después del registro. Además, su carpeta `infra/` tiene el `docker-compose.yml` que levanta los tres servicios de la EC2 apps.

> Documentación del sistema completo en [`ms-goldenoddjobs-bff/docs`](https://github.com/golden-oddjobs/ms-goldenoddjobs-bff/tree/main/docs).

**Stack:** Java 21, Spring Boot 3.3, Spring Security, AWS SDK v2 (DynamoDB Enhanced Client y Cognito Identity Provider), spring-kafka · **Corre en:** EC2 apps, puerto `8082`.

## C3: componentes

```mermaid
flowchart TB
    GW["API Gateway"] --> F

    subgraph USR["ms-goldenoddjobs-usuarios · Spring Boot 3"]
        F["ApiSecretFilter<br/><i>[Filtro]</i>"]
        SEC["SecurityConfig<br/><i>[Config]</i><br/>JWT → ROLE_* · /api/auth/** sin JWT"]
        PC["ProfileController<br/><i>[REST]</i><br/>GET /api/usuarios/perfil"]
        RC["RegistrationController<br/><i>[REST]</i><br/>POST /api/auth/asignar-grupo"]
        DTO["AssignGroupRequest<br/><i>[DTO]</i>"]
        P["Profile<br/><i>[Modelo DynamoDB]</i><br/>sub, name, mainRole, skills"]
        DC["DynamoDbConfig<br/><i>[Config]</i><br/>DynamoDbTable&lt;Profile&gt;"]
        CC["CognitoConfig<br/><i>[Config]</i><br/>CognitoIdentityProviderClient"]
        EP["EventPublisher → KafkaEventPublisher<br/><i>[Puerto / Adaptador]</i>"]
    end

    F --> SEC
    SEC --> PC
    SEC --> RC
    RC --> DTO
    PC --> DC --> P
    RC --> CC
    RC --> EP
    DC --> DDB[("DynamoDB · Perfil")]
    CC --> COG["Cognito · AdminAddUserToGroup"]
    EP --> KF[("Kafka · operaciones<br/>USER_REGISTERED")]
```

## Endpoints

| Método | Ruta | Protección | Qué hace |
|---|---|---|---|
| GET | `/api/usuarios/perfil` | JWT (cualquier rol) + `x-api-secret` | Devuelve el perfil desde DynamoDB |
| POST | `/api/auth/asignar-grupo` | Solo `x-api-secret` (se llama justo después de confirmar el registro) | Agrega el usuario a `SOLICITANTE` o `DESARROLLADOR`. Si piden cualquier otro rol, lo deja como `SOLICITANTE`. Emite `USER_REGISTERED` |

El grupo `ADMIN` nunca se asigna por API: se crea a mano en la consola de Cognito.

## `infra/`: los servicios de la EC2 apps

[`golden-oddjobs-infra`](https://github.com/golden-oddjobs/golden-oddjobs-infra) genera el `.env` desde SSM Parameter Store al arrancar la EC2. Los servicios usan el rol de la instancia, sin claves de AWS.

`infra/docker-compose.yml` levanta `ms-goldenoddjobs-solicitudes` (8081), `ms-goldenoddjobs-usuarios` (8082) y `ms-goldenoddjobs-bff` (8083), todos con `restart: unless-stopped`. Los repos se clonan juntos en `~/golden-oddjobs/` y el `.env` (ver `infra/.env.example`) vive junto al compose.

```bash
cd ~/golden-oddjobs/ms-goldenoddjobs-usuarios/infra
docker-compose up -d --build     # en esta EC2 el comando lleva guion
docker-compose ps
```

## Probar y desplegar

```bash
mvn clean test
```

El workflow despliega con el runner self-hosted `apps` y espera el log `Started UsersApplication`.
