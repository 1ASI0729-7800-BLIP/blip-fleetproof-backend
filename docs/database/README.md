# Local MySQL with IntelliJ IDEA

MySQL Workbench is the database client. MySQL Server stores the data; Spring Boot connects through JDBC. Dockerfile packages the backend for Railway and does not replace Workbench.

1. Open this backend checkout in IntelliJ IDEA and select JDK 21.
2. In Workbench, connect to the existing local MySQL server and run `create-blip.sql`.
3. In the Run Configuration for `FleetProofBackendApplication`, configure environment variables:
   - `DB_URL=jdbc:mysql://127.0.0.1:3306/blip`
   - `DB_USERNAME=root` (or an existing application user)
   - `DB_PASSWORD`: the local MySQL user's password, entered privately in IntelliJ.
   - `DB_DRIVER=com.mysql.cj.jdbc.Driver`
4. Stop the temporary QA backend on port 8080, if running, then run the application. Hibernate updates the tables from the current entity mappings.
5. Refresh Schemas in Workbench, expand `blip`, and execute `bounded-contexts.sql`. Bounded contexts are code boundaries; this query groups their actual tables without inventing separate databases.
6. Verify that a new vehicle or case remains after restarting the backend before claiming MySQL persistence.

Do not commit credentials or include them in screenshots. The `prod` profile still requires Railway variables and is not changed by this local setup. A separately deployed IoT Mobile origin must be added to `APP_CORS_ALLOWED_ORIGINS` only after its real HTTPS domain is known and the Railway change is approved.

Automated tests use their dedicated H2 profile. Passing those tests does not prove connectivity or persistence against MySQL.
