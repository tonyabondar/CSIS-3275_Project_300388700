# mysql-rest-api (Spring Boot 4.2 + Java 21 + MySQL)

Starter project built with **Spring Boot 4.2** and **Java 21**:
- **MySQL** (configured via `src/main/resources/application.properties`)
- **Spring Data JPA** (Hibernate `ddl-auto=update`, `show-sql=true`)
- **Swagger / OpenAPI 3** (`springdoc-openapi-starter-webmvc-ui`)
- **Simple Error Handling** (`try..catch` blocks directly in controller methods)
- **Session & Role Authorization** (`@RequireAuth` + `AuthInterceptor` backed by `EmployeeRepository`)
- **Packages**: `care.queue`, `care.queue.controller`, `care.queue.db_models`

## Import into Eclipse
1. `File` -> `Import...` -> `Maven` -> `Existing Maven Projects`
2. Select the extracted `mysql-rest-api` folder (containing `pom.xml`) and click `Finish`.
3. If needed, run `Right Click on Project` -> `Maven` -> `Update Project...` (`Alt + F5`).

## Run & Test with Swagger
Run `care.queue.ApiApplication` as a **Java Application**.

Swagger UI will be available at:
http://localhost:8080/swagger-ui.html