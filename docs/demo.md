# DeliverFood demo guide

A walkthrough of the DeliverFood online ordering app: what it does, how the pieces fit together, and how to see it working in about five minutes.

## What it does

A customer can register, sign in, browse restaurants and their menus, put dishes in a cart, review the cart with its total price, and check out. Browsing is public; the cart is private to the signed-in user.

## Architecture

```mermaid
flowchart LR
    B[Browser<br/>React 18 + Ant Design 4] -->|JSON over HTTP<br/>session cookie| C[Controllers<br/>Spring MVC]
    C --> S[Services<br/>cart, menu, restaurant, customer]
    S --> R[Repositories<br/>Spring Data JDBC]
    R --> D[(PostgreSQL)]
    S -.->|restaurant menus| K[(Caffeine cache)]
    SEC[Spring Security<br/>form login + session] -.-> C
```

| Layer | What it does | Where |
| --- | --- | --- |
| Client | login and sign-up forms, restaurant list, cart drawer; talks to the API with `fetch` | `frontend/src/` |
| Controllers | map URLs to calls, read the request body, return DTOs | `controller/` |
| Services | business logic and transactions; the cart is bound to the signed-in customer | `service/` |
| Repositories | Spring Data JDBC interfaces with a few custom `@Query` methods | `repository/` |
| Security | form login, 401 for anonymous access to protected paths, bcrypt password hashes, CSRF token on every `POST`, failed-login limit, users in the database | `AppConfig.java`, `security/` |
| Cache | the restaurant list, 60 seconds; carts are always read from the database | `RestaurantService` |

### Data model

```mermaid
erDiagram
    customers ||--o| carts : has
    customers ||--o{ authorities : has
    carts ||--o{ order_items : contains
    restaurants ||--o{ menu_items : offers
    menu_items ||--o{ order_items : "is ordered as"
```

Deleting a customer, restaurant, cart or menu item cascades to the rows that depend on it. With the `dev` profile, `database-init.sql` recreates the schema and loads the seed restaurants and menus at every start.

## Run it

Requirements: JDK 21, Docker, Node.js 20 or later.

```bash
docker compose up -d                 # PostgreSQL on localhost:5432
SPRING_PROFILES_ACTIVE=dev ./gradlew bootRun   # API on http://localhost:8080
```

In a second terminal:

```bash
cd frontend
npm install
npm start                            # client on http://localhost:3000
```

Or build the client once and let the back end serve it on a single port:

```bash
cd frontend && npm run build && cd ..
SPRING_PROFILES_ACTIVE=dev ./gradlew bootRun --args="--spring.web.resources.static-locations=file:frontend/build/"
```

## Walkthrough

1. **Register.** Click *Register* in the header, fill in email, password and your name, and submit. A message confirms the sign-up and the modal closes.
2. **Sign in.** Enter the email as the username with the password. The header switches from *Register* to *Cart* and the restaurant list appears.
3. **Browse.** Pick a restaurant in the dropdown. Its menu appears as a grid of cards with a picture and a price.
4. **Add dishes.** Click the `+` button on a card. Each button has its own loading state and shows a message when the item is added.
5. **Review the cart.** Click *Cart*. The drawer lists the items and the total price at the bottom.
6. **Check out.** Click *Checkout*. The drawer closes with a confirmation, and opening the cart again shows it empty.
7. **Reload and log out.** Reloading the page keeps you signed in. *Log out* returns to the login form. If the session expires while the page is open, the next request returns you to the login form with a message.

## The same flow with curl

This is what the client does underneath, and it is a quick way to check the API without a browser. The session cookie is kept in `cookies.txt`.

```bash
token() { awk '/XSRF-TOKEN/ {print $7}' cookies.txt; }    # the current CSRF token
curl -c cookies.txt localhost:8080/me                         # sets the XSRF-TOKEN cookie (and returns 401)

curl -b cookies.txt -c cookies.txt -X POST localhost:8080/signup -H "X-XSRF-TOKEN: $(token)" \
  -H "Content-Type: application/json" \
  -d '{"email": "demo@example.com", "password": "demo-pass", "first_name": "Demo", "last_name": "User"}'
curl -b cookies.txt -c cookies.txt -X POST localhost:8080/login -H "X-XSRF-TOKEN: $(token)" \
  -d "username=demo@example.com&password=demo-pass"        # the token changes here

curl localhost:8080/restaurants/menu                         # public
curl -b cookies.txt -c cookies.txt -X POST localhost:8080/cart -H "X-XSRF-TOKEN: $(token)" \
  -H "Content-Type: application/json" -d '{"menu_id": 1}'    # add a dish
curl -b cookies.txt localhost:8080/cart                      # items and total_price
curl -b cookies.txt -c cookies.txt -X POST localhost:8080/cart/checkout \
  -H "X-XSRF-TOKEN: $(token)"                                # empties the cart
curl -b cookies.txt -X POST localhost:8080/cart/checkout     # 403 without the token header
curl localhost:8080/cart                                     # 401 without the cookie
```

Every `POST` needs the `X-XSRF-TOKEN` header: this is the CSRF protection, and the React client adds it for you.

## Things worth pointing out

- **One request path, three layers.** `POST /cart` goes from `CartController` to `CartService` to the repositories. The controller never touches the database, and the service never sees HTTP.
- **The user comes from the session, not from the request.** The cart endpoints take the signed-in `User` from Spring Security, so a client cannot read or change someone else's cart by changing an id.
- **No lost updates.** The total is added up inside the database and a unique constraint keeps one row per dish. `CartConcurrencyTests` fires twenty requests at once to check it.
- **Caching only where it is safe.** The restaurant list is cached; carts are not, because an in-memory cache in one instance cannot be cleared by another.
- **Everything is configurable from the environment.** The database host, port, user and password, and whether the schema is recreated, are environment variables, so the same jar or Docker image runs locally and in the cloud. By default the schema is never touched.
- **JSON naming.** Requests and responses use snake_case keys and omit `null` fields, set once in `application.yaml`.

## Known limitations

- Checkout empties the cart; it does not store an order or take payment.
- The sign-up password box is a plain text input.
- Failed-login counts and sessions are kept in memory, so with several instances they would need a shared store.
- The schema has no migration tool, so a change to it means recreating the tables.
- The Docker image contains only the API. To serve the client from it, build the client and put the files on the classpath under `static/`.
- The AWS deployment steps in the README are an outline and have not been run.
- Menu pictures are external image links, so they need an internet connection.
