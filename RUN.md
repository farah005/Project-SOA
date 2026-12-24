# How to run and test

Needs JDK 21 (`java -version`) and Python 3. Maven is not needed (wrapper included). The first build needs internet.

## 1. Configure credentials

Set these environment variables before starting the services. Use unique, non-empty values:

- `INTERNAL_TOKEN`
- `DEMO_USER_ALICE_PASSWORD`
- `DEMO_USER_BOB_PASSWORD`
- `DEMO_USER_ADMIN_PASSWORD`
- `DEMO_USER_FARAH_PASSWORD`

For Docker Compose, copy `.env.example` to `.env` and fill in the values. The `.env` file is ignored by Git.

## 2. Run: four terminals
On Windows use `mvnw.cmd` in place of `./mvnw`.

    cd paiement-service && ./mvnw quarkus:dev -Ddebug=false
    cd hotel-service    && ./mvnw quarkus:dev -Ddebug=false
    cd vol-service      && ./mvnw quarkus:dev -Ddebug=false
    cd platform-api     && ./mvnw quarkus:dev -Ddebug=false

## 3. End-to-end test (fifth terminal, project root)

    python test_e2e.py

## 4. Unit and integration tests

    cd hotel-service && ./mvnw test
    cd platform-api  && ./mvnw test

## 5. Web page: http://localhost:8080
Users: `alice`, `bob`, `admin`, and `farah`; passwords come from the environment variables above. API: http://localhost:8080/q/swagger-ui

To get data to search, run in a terminal (Git Bash on Windows), with future dates in the page:

    curl -X POST localhost:8083/vols -H "Content-Type: application/json" -d '{"numero":"TU1","siegesDispo":20,"origine":"Tunis","destination":"Paris","prix":300}'
    curl -X POST localhost:8082/chambres -H "Content-Type: application/json" -d '{"type":"DOUBLE","capacite":2,"nombreDispo":5,"hotel":"Demo","ville":"Paris","prix":100}'
    curl -X POST localhost:8081/comptes -H "Content-Type: application/json" -d '{"numero":"C001","solde":2000,"proprietaire":"alice"}'

Payment account in the page: C001.

## 6. Outage check
Stop hotel-service and book: the result is REQUIRES_RECONCILIATION. Restart it; within about a minute "My bookings" shows FAILED.

## Optional
- Docker: `./mvnw package -DskipTests` in all four folders, then `docker compose up --build`. Traces: http://localhost:16686
- Load test: `k6 run load-test.js`

Reset data: stop the services and delete each `data` folder.
