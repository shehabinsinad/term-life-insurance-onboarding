# Spring Boot API

Java 21 and Spring Boot 4.1.3. The [Maven wrapper](.mvn/wrapper/maven-wrapper.properties) selects Maven 3.10.1. Set `JAVA_HOME` to the JDK. Commands run from `backend/`. On Windows substitute `.\mvnw.cmd` for `./mvnw`. If executable permission was lost in transit, use `sh mvnw` on Unix.

## First start

1. Start PostgreSQL 18. Use a fresh local database. In an administrator's **psql** session run these separately, outside a transaction. The password prompts avoid storing passwords in SQL files.

```sql
CREATE ROLE onboarding_app LOGIN;
\password onboarding_app
CREATE DATABASE term_life_onboarding OWNER onboarding_app;
```

2. Export the two required values in the terminal that starts Spring. This project does not automatically read a local dotenv file. A new key invalidates previously signed tokens. Keep it private.

**Bash**

```bash
read -rs -p 'PostgreSQL password: ' DB_PASSWORD
export DB_PASSWORD
export AUTH_JWT_SECRET="$(openssl rand -base64 32)"
./mvnw spring-boot:run
```

**PowerShell**

```powershell
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'PostgreSQL password' -AsSecureString)).Password
$key = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($key)
$env:AUTH_JWT_SECRET = [Convert]::ToBase64String($key)
.\mvnw.cmd spring-boot:run
```

3. Flyway applies [V1 through V10](src/main/resources/db/migration/) on startup and Hibernate validates mappings. An existing populated pre-ownership schema cannot assume an owner for each legacy proposal. Use a separate empty database for this version. Preserve the old data. See [integrity rules](../specs/10-data-integrity-and-concurrency.md).
4. Start the [prediction service](../ml-service/README.md) before submitting for automated assessment. Start the [portal](../frontend/README.md) and register using synthetic information.

## Configuration

[Application defaults](src/main/resources/application.properties) bind Spring to port 8080. If using `SERVER_PORT`, align the Vite proxy separately.

| Variable | Default or requirement |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/term_life_onboarding` |
| `DB_USERNAME` / `DB_PASSWORD` | `onboarding_app` / required for this setup |
| `AUTH_JWT_SECRET` | Required Base64 encoding of at least 32 random bytes |
| `ML_BASE_URL` | `http://127.0.0.1:8000` |
| `ML_CONNECT_TIMEOUT` / `ML_READ_TIMEOUT` | `2s` / `5s` |
| `ML_EXPECTED_MODEL_VERSION` | `rf-v3` |

## Code and verification

Under [the Java package](src/main/java/com/insurance/onboarding/), presentation handles HTTP, application services coordinate ownership and transactions, domain objects protect transitions and terms, and infrastructure implements persistence, security, worker execution and the ML adapter. [API map](../docs/api.md) · [Architecture and transaction boundaries](../docs/architecture.md).

- `./mvnw -DskipTests package` compiles and repackages the executable JAR in `target/`. With runtime variables set, run `java -jar target/term-life-onboarding-0.0.1-SNAPSHOT.jar`.
- `./mvnw verify` runs the suite including PostgreSQL tests. **First provision an isolated disposable test database.** See [testing](../docs/testing.md) for the exact catalog, variables, optional FastAPI tests and cleanup behavior.
- Stop the running backend before switching compilers or cleaning its class directory. Restart after rebuilding to avoid loading inconsistent classes.
