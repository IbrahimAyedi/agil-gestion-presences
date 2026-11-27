# CampusPrésence — Guide d’exécution Backend

## Prérequis
- Java 21 (`C:\Program Files\Java\jdk-21.0.12` sous Windows, `/usr/lib/jvm/java-21-openjdk-amd64` sous WSL)
- Maven Wrapper (`./mvnw` / `mvnw.cmd`)
- Docker Engine (requis pour les tests d'intégration PostgreSQL Testcontainers `*IT`)

## 1. Tests unitaires et MockMvc sous Windows

```powershell
Set-Location "D:\AGIL\agil-gestion-presences\backend"
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.12"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:SPRING_PROFILES_ACTIVE = "test"

.\mvnw.cmd -o test '-DargLine=-javaagent:D:\dev\outils\Maven\depot_local\net\bytebuddy\byte-buddy-agent\1.17.8\byte-buddy-agent-1.17.8.jar'
```

## 2. Validation complète avec PostgreSQL 17 Testcontainers sous WSL Ubuntu

```bash
cd /mnt/d/AGIL/agil-gestion-presences/backend

export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PATH"

mvnw_linux() {
    bash -c "$(sed 's/\r$//' ./mvnw)" ./mvnw "$@"
}

unset POSTGRES_DB POSTGRES_USER POSTGRES_PASSWORD POSTGRES_PORT
unset SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME SPRING_DATASOURCE_PASSWORD

export SPRING_PROFILES_ACTIVE=test

mvnw_linux -B -ntp clean verify
```

## 3. Démarrage local (profil `dev` avec PostgreSQL dédié)

1. Configurer `backend/.env` (non versionné) avec `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`.
2. Pour initialiser un premier compte `ADMIN` en développement local uniquement :
   - `APP_BOOTSTRAP_ADMIN_ENABLED=true`
   - `APP_BOOTSTRAP_ADMIN_NAME=<nom>`
   - `APP_BOOTSTRAP_ADMIN_EMAIL=<email>`
   - `APP_BOOTSTRAP_ADMIN_PASSWORD=<mot-de-passe-local>`
3. Lancer `.\mvnw.cmd spring-boot:run`.
4. Vérifier `http://127.0.0.1:8080/actuator/health` (`{"status":"UP"}`).
5. Arrêt propre : `Ctrl+C` dans le terminal du serveur.
