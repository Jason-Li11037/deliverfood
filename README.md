# DeliverFood

Full-stack food ordering app: sign up, browse restaurant menus, build a cart and check out.
A Spring Boot REST API secured with Spring Security and backed by PostgreSQL, with a React + Ant Design client.

![Java 21](https://img.shields.io/badge/Java-21-orange) ![Spring Boot 4.1](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F) ![React 18](https://img.shields.io/badge/React-18-61DAFB) ![PostgreSQL 15](https://img.shields.io/badge/PostgreSQL-15-336791) ![Docker](https://img.shields.io/badge/Docker-ready-2496ED)

## Highlights

- **Session-based auth with Spring Security**: form login, `JdbcUserDetailsManager`, bcrypt-hashed passwords, route-level authorization, a CSRF token on every state-changing request and a limit on failed logins.
- **Layered backend**: controllers, services and Spring Data JDBC repositories, with DTOs kept apart from entities.
- **Safe under concurrency**: cart totals are added up inside the database and a unique constraint keeps one row per dish, so simultaneous adds and checkouts cannot corrupt a cart. A test runs them in parallel against a real PostgreSQL.
- **Containerized and configured from the environment**: Dockerfile for linux/amd64, PostgreSQL through Docker Compose, and a deployment outline for AWS App Runner with RDS.
- **Tested**: JUnit 5 and Mockito for the service logic, plus integration tests over real HTTP for error responses, sign-in state and concurrency.

## Tech stack

- Java 21
- Spring Boot 4.1.0 (Spring MVC)
- Gradle (Groovy DSL), YAML configuration
- PostgreSQL 15 (runs in Docker; schema and seed data in `src/main/resources/database-init.sql`)
- Spring Data JDBC
- Spring Security (form login, session-based)
- Spring Cache with Caffeine (in-memory)
- JUnit 5 and Mockito for tests
- React 18 and Ant Design 4 for the client (Create React App, Node.js 20 or later)

## Project structure

```
src/main/java/com/deliverfood/
├── DeliverfoodApplication.java   # Spring Boot entry point (@SpringBootApplication)
├── AppConfig.java                # Spring Security: filter chain, JDBC user store, password encoder
├── DevRunner.java                # development runner: seeds sample data and exercises the repositories on startup
├── hello/                        # first REST endpoint: HelloController and the Person/Address/Book records
├── controller/                   # REST controllers (menu, cart, customer) and the API error handler
├── entity/                       # Spring Data JDBC entities (customer, restaurant, menu item, order item, cart)
├── repository/                   # Spring Data JDBC repositories
├── model/                        # DTOs and request bodies
├── exception/                    # domain errors, mapped to HTTP statuses by the error handler
├── security/                     # failed-login limit and the CSRF cookie filter
└── service/                      # business logic (restaurants and menus, cart)
src/main/resources/
├── application.yaml              # application configuration
├── application-dev.yaml          # local development: recreate the schema on start
└── database-init.sql             # database schema and seed data
docker-compose.yml                # local PostgreSQL
frontend/                         # React client (Create React App)
Dockerfile                        # container image of the application
practice/
└── java-basics/                  # small standalone Java exercises (not part of the Gradle build)
```

## Demo

[docs/demo.md](docs/demo.md) is a short guide to the app: the architecture and data model, a step-by-step walkthrough of the user flow, the same flow with `curl`, and the known limitations.

## Getting started

Requirements: JDK 21 and Docker.

```bash
docker compose up -d   # start PostgreSQL on localhost:5432
./gradlew build        # compile and run tests (the tests need the database and recreate its tables)
SPRING_PROFILES_ACTIVE=dev ./gradlew bootRun   # start the application on http://localhost:8080
docker compose down    # stop the database (data is kept in a Docker volume)
```

With the `dev` profile the application runs `database-init.sql` on startup, which drops and recreates all tables and loads the seed data (3 restaurants and their menus). Then `DevRunner` inserts a few sample customers, carts, restaurants and menu items, exercises delete and custom update queries, and calls the services (menu lookups, adding items to a cart, clearing it). The SQL it issues is logged at DEBUG level. Because the schema is recreated on every start, this development data does not accumulate.

Without the profile neither happens: the application leaves the database as it is, so data survives a restart. To create the schema once without the sample data, start with `INIT_DB=always`.

### Configuration

The datasource is configured in `application.yaml` and can be overridden with environment variables:

| Variable | Default | Description |
| --- | --- | --- |
| `DATABASE_URL` | `localhost` | database host |
| `DATABASE_PORT` | `5432` | database port |
| `DATABASE_USERNAME` | `postgres` | database user |
| `DATABASE_PASSWORD` | `secret` | database password (local development default) |
| `INIT_DB` | `never` (`always` with the `dev` profile) | `always` runs `database-init.sql`, which **drops and recreates every table** |
| `SPRING_PROFILES_ACTIVE` | none | `dev` for local development: recreates the schema and runs `DevRunner` |

If port 5432 is already in use on your machine, change the host side of the port mapping in `docker-compose.yml` (for example `"5433:5432"`) and set `DATABASE_PORT=5433`.

## API

| Method | Path | Access | Description |
| --- | --- | --- | --- |
| POST | `/signup` | public | register; body `{"email", "password", "first_name", "last_name"}`; returns 201, 400 without an email or password, or 409 if the email is taken |
| POST | `/login` | public | form login with `username` (the email, in any letter case) and `password`; returns 200, 401 on bad credentials, or 429 after five failed attempts for that email |
| POST | `/logout` | public | end the session; returns 200 |
| GET | `/me` | signed in | the signed-in user's email and name |
| GET | `/restaurants/menu` | public | all restaurants, each with its menu items |
| GET | `/restaurant/{restaurantId}/menu` | public | the menu items of one restaurant |
| GET | `/cart` | signed in | the signed-in user's cart with its order items and total price |
| POST | `/cart` | signed in | add one menu item to the signed-in user's cart; body `{"menu_id": 1}`; returns 400 without `menu_id`, or 404 for an unknown one |
| POST | `/cart/checkout` | signed in | check out, which empties the cart |
| GET | `/hello?name=Guest` | signed in | returns a `Person` as JSON; `name` is optional and defaults to `Guest` |

Anything that is not listed as public returns 401 until you sign in. Every `POST` also needs the CSRF token (see below), or it returns 403.

```bash
# register, sign in and call a protected endpoint; cookies (session and CSRF token) are kept in cookies.txt
token() { awk '/XSRF-TOKEN/ {print $7}' cookies.txt; }   # the current CSRF token
curl -c cookies.txt http://localhost:8080/me                # any request makes the server set the token cookie
curl -b cookies.txt -c cookies.txt -X POST http://localhost:8080/signup -H "X-XSRF-TOKEN: $(token)" \
  -H "Content-Type: application/json" \
  -d '{"email": "jane@example.com", "password": "pass1234", "first_name": "Jane", "last_name": "Doe"}'
curl -b cookies.txt -c cookies.txt -X POST http://localhost:8080/login -H "X-XSRF-TOKEN: $(token)" \
  -d "username=jane@example.com&password=pass1234"
curl -b cookies.txt http://localhost:8080/cart
```

### CSRF protection

The server sends an `XSRF-TOKEN` cookie that the page's JavaScript can read, and every `POST` must repeat its value in an `X-XSRF-TOKEN` header. Another website can make the browser send our cookies but cannot read them, so it cannot add the header. The cookie changes after a login, so read it again for the next request, as the `token` function above does. The React client does this in `src/utils.js`.

### Failed logins

After five failed logins for the same email, further attempts return 429 without looking at the password, until 15 minutes pass with no new failed attempt (`app.login.max-failures` and `app.login.block-minutes`). An unknown email is limited the same way, so the response does not reveal whether an account exists. A successful login resets the count. The counts are kept in memory in each instance, and a single email can be blocked by someone else's wrong guesses; with several instances a shared store such as Redis would be needed.

JSON keys, in both responses and request bodies, are snake_case, and `null` fields are omitted (see `application.yaml`).

Authentication uses Spring Security with form login and a server-side session. Users and their authorities are stored in the `customers` and `authorities` tables through `JdbcUserDetailsManager`, and passwords are hashed with the delegating password encoder (bcrypt by default). Sign-up lower-cases the email, and so does the login lookup, so the email can be typed in any letter case. Sign-up also creates an empty cart for the new user.

Known limitations for now:
- The sample customers created by `DevRunner` store a plain password without an encoder prefix, so they cannot sign in. Register a new user instead.
- Credentials are sent in the request body over plain HTTP, so use HTTPS in any real deployment.
- The CSRF cookie has no `SameSite` or `Secure` attribute; set them when serving over HTTPS.

## Frontend

The React client lives in `frontend/`. In development it runs on port 3000 and forwards API calls to the backend on port 8080 through the `proxy` setting in `frontend/package.json`, so the browser only talks to one origin and the session cookie works.

```bash
# the backend and the database must be running first
cd frontend
npm install
npm start      # http://localhost:3000
```

| File | Purpose |
| --- | --- |
| `src/utils.js` | `fetch` helpers for every backend endpoint, the CSRF header on every `POST`, and a global handler for 401 responses |
| `src/App.js` | page layout and the signed-in state, asked from `GET /me` on load: signed out shows the login form and a Register button, signed in shows the restaurant list, a Cart button and a Log out button; a 401 from any protected request switches back to the login form |
| `src/components/LoginForm.js` | login form |
| `src/components/SignupForm.js` | sign-up form in a modal (email, password, first and last name) |
| `src/components/FoodList.js` | restaurant dropdown and the menu as a card grid, with an add-to-cart button on each card |
| `src/components/MyCart.js` | drawer with the cart items, the total price and a Checkout button |

The flow: register, log in, pick a restaurant, add dishes, open the cart and check out. The cart is reloaded from the backend each time the drawer opens.

### Production build

`npm run build` writes the optimized client to `frontend/build/`, which is git-ignored. The back end can serve that folder itself, so the whole application runs on one port with no dev server and no proxy:

```bash
cd frontend && npm run build && cd ..
SPRING_PROFILES_ACTIVE=dev ./gradlew bootRun --args="--spring.web.resources.static-locations=file:frontend/build/"   # http://localhost:8080
```

The security configuration already allows anonymous `GET` requests for `/`, `/index.html`, `/static/**` and the manifest and icon files. The session cookie decides whether you are signed in, so reloading the page keeps you signed in.

Create React App is no longer maintained, but it is what the course material uses. React is pinned to version 18 because Ant Design 4 does not support React 19.

## Docker image and deployment

The `Dockerfile` packages the application jar on top of the Eclipse Temurin 21 JRE image, built for `linux/amd64`. The `.dockerignore` keeps everything except the built jar out of the build context.

```bash
./gradlew build
docker buildx build --platform=linux/amd64 -t deliverfood:latest --load .
```

Run it against the database from `docker-compose.yml`, which must already be running. Inside a container `localhost` is the container itself, so point the application at the host:

```bash
docker run --rm -p 8081:8080 \
  -e DATABASE_URL=host.docker.internal -e DATABASE_PORT=5432 -e DATABASE_PASSWORD=secret \
  -e INIT_DB=always \
  deliverfood:latest
```

`INIT_DB=always` creates the tables, and empties them if they already exist, so leave it out when you want to keep the data.

The application reads its database settings from environment variables (see the configuration table), so the same image works anywhere.

### Deploying to AWS (outline)

The image is meant to run on AWS App Runner with Amazon RDS for PostgreSQL and Amazon ECR as the image registry. These steps have not been run for this repository; values in angle brackets are placeholders, and real account IDs, endpoints and keys must never be committed.

1. Create an ECR repository and an RDS PostgreSQL instance (database name `deliverfood`).
2. Install the AWS CLI and run `aws configure` with an IAM user that can push to ECR.
3. Log in to the registry, tag the image and push it:
   ```bash
   aws ecr get-login-password --region <region> | docker login --username AWS --password-stdin <account-id>.dkr.ecr.<region>.amazonaws.com
   docker buildx build --platform=linux/amd64 -t <account-id>.dkr.ecr.<region>.amazonaws.com/deliverfood:latest --load .
   docker push <account-id>.dkr.ecr.<region>.amazonaws.com/deliverfood:latest
   ```
4. Create an App Runner service from that image on port 8080 and set the environment variables `DATABASE_URL` (the RDS endpoint), `DATABASE_PORT` and `DATABASE_PASSWORD`; also set `DATABASE_USERNAME` if the master user is not `postgres`.
5. For the first start only, also set `INIT_DB=always` to create the schema, then remove it. It drops and recreates every table each time it runs, which would wipe production data. The default is `never`.

## Caching

`RestaurantService.getRestaurants()` is cached in memory with Caffeine (`spring.cache.caffeine.spec: expireAfterWrite=60s`, so entries expire 60 seconds after they are written). Changes made directly in the database can take up to a minute to show up in the restaurant list.

Carts are deliberately not cached. A cache inside one instance cannot be invalidated by another, so with several instances a user could be shown an old cart.

## Concurrency and money

- Adding to the cart increments the total with `total_price = total_price + ?` and inserts or increments the dish with `INSERT ... ON CONFLICT`, so there is no read-modify-write in Java.
- `order_items` has a unique constraint on `(cart_id, menu_item_id)`.
- Adding and checking out both update the `carts` row first, which locks it, so changes to one cart run one after the other.
- Prices are `NUMERIC(10, 2)` in the database and `BigDecimal` in Java.

A database created before the unique constraint was added has to be recreated once (start with `INIT_DB=always`).

## Tests

```bash
./gradlew test
```

The tests need the database running, and most of them recreate its tables, so do not point them at data you want to keep.

| Test | What it covers |
| --- | --- |
| `CartServiceTests` | cart logic with mocked repositories: locking order and one query for all dishes |
| `CartConcurrencyTests` | parallel adds, and adds racing with checkout, against PostgreSQL |
| `ApiErrorTests` | error statuses, `/me`, email case, login limits and CSRF over real HTTP, through the security filters |
| `DeliverfoodApplicationTests` | the application starts and `DevRunner` completes |

## Progress

- [x] Project setup: Spring Boot application skeleton, Gradle build, YAML configuration
- [x] First REST endpoint: `/hello` with records and a request parameter
- [x] Service layer: DTOs and services for restaurants, menus and the cart (add item, view, clear)
- [x] REST API: restaurant menus and the cart
- [x] Sign-up, login and logout, with route-level authorization
- [x] Cart bound to the signed-in user
- [x] Caching with Caffeine and unit tests for the cart service
- [x] Dockerfile and deployment notes (the AWS steps are an outline and have not been run)
- [x] PostgreSQL in Docker, datasource configuration, schema and seed data
- [x] Data access with Spring Data JDBC entities and repositories
- [x] Authentication and authorization with Spring Security
- [x] React client: project setup, API helpers, layout and login form
- [x] React client: sign-up, restaurant list and the cart
- [x] Production build of the client served by the back end, and the demo guide
- [x] Hardening: credentials in the request body, safe schema defaults, clear error statuses, atomic cart updates, `BigDecimal` money, sign-in state kept across reloads
- [x] Hardening, part two: back to the login form on 401, one query for a cart's dishes, case-insensitive email login, failed-login limit, CSRF protection

The version before the hardening step is tagged `course-version`.

## License

Released under the [MIT License](LICENSE).
