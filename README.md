# aspora-service

Created from `base-project`.

- Main class: `com.orders.Application`
- Run: `./mvnw spring-boot:run` (or the **Application** run configuration in IntelliJ)
- Test: `./mvnw verify`
- Health check: `curl localhost:8080/ping`
- Postman: `postman/aspora-service.postman_collection.json`; run `postman/sync-postman.sh` once to create it in Postman
  (afterwards a Claude Code hook keeps it in sync)

## Local MySQL

The app connects with the settings in `src/main/resources/application.properties` (database `aspora_service`).
`create-project.sh` created the database and applied `db/migration.sql` when MySQL was reachable. To (re)apply:

```bash
mysql -u root -e "CREATE DATABASE IF NOT EXISTS aspora_service"
mysql -u root aspora_service < src/main/resources/db/migration.sql
```
