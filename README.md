# Trip Planner (Android)

**Trip Planner** helps you get ready for a trip. Plan the places you want to visit, pack your bag with smart checklists,
move the trip from planning to the end, check the weather for every day, and keep everything in sync with the
**Trip Planner website**. A trip created on the phone, even offline, appears on the website, and the other way round.

The app works with its **own backend**: the Django REST API of the Trip Planner web project
(`https://github.com/MoldabayevaMadina/trip-planner.git`). The website and the app share one account and one list of trips.

Built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Navigation Compose**, **Room**, **Retrofit + OkHttp**,
**DataStore**, **WorkManager** and **Coroutines / Flow**.

---

## Features

| Area | What the user can do |
|---|---|
| **Account** | Sign up, log in, log out. The session is kept after the app is closed. |
| **Profile** | Data from the server (username, email, date joined, trips on the server), sync status, notification settings |
| **Explore** | Places planned in the most trips by all travellers; countries with visa info and a *Visa-free* filter |
| **My trips** | Create, edit and delete trips; search, *All / Upcoming / Past* filter, countdown, status badge, sync badge |
| **Synchronization** | Trips are synced with the website in both directions: create, edit and delete, also after working offline |
| **Places** | Places to visit with a category (🏛 🖼 🍽 🚶 🛍 📍), visited checkboxes, progress bar, Undo |
| **Packing list** | Items, packed checkboxes, ready templates (*Essentials, City, Beach, Mountains*), Undo |
| **Status workflow** | *Planning → Ready → In progress → Completed* (or *Cancelled*) with conditions and history |
| **Weather** | Forecast for every day of the trip from the Open-Meteo API, or the same dates last year for far trips |
| **Notes and sharing** | Trip notes (synced); share the plan to Telegram, WhatsApp, SMS… |
| **Notifications** | Reminder the day before a trip; result of a sync that was waiting for the internet |
| **Offline** | Trips, places, packing list, the Explore catalog and the profile work without the internet |

## Guest and authenticated user

| | Guest | Logged-in user |
|---|---|---|
| Explore: popular places and countries | ✅ (cached, works offline) | ✅ + **how many of my trips** go to each country |
| My trips, trip details, weather | ❌ login prompt | ✅ |
| Profile | ❌ login prompt | ✅ |
| Sync with the website, notifications | ❌ | ✅ |

- A guest who opens **My trips** or **Profile** sees a *Log in / Sign up* card, not the screen.
  Every restricted route (`trip/{id}`, `trip_form`, `weather/{id}`) is wrapped in the same `RequireLogin` guard,
  so it can't be opened by navigation either.
- The server checks it too: trips are returned only with a valid JWT and only to their owner.
- There are no demo users or demo trips in the app. Every user creates their own account.

## Screenshots

**Guest and account**

| Explore: places | Explore: countries | Login prompt | Sign up | Validation errors | Log in |
|---|---|---|---|---|---|
| ![Explore — popular places](screenshots/explore_places.png) | ![Explore — countries with the visa-free filter](screenshots/explore_countries.png) | ![Guest opens My trips](screenshots/guest_prompt.png) | ![Sign up form](screenshots/signup.png) | ![Errors under the fields](screenshots/signup_errors.png) | ![Log in form](screenshots/login.png) |

**Logged-in user**

| My trips | Waiting to sync | Profile | Log out | Notification permission | Notifications |
|---|---|---|---|---|---|
| ![Trips list with the Sync button](screenshots/trips.png) | ![Offline: change waiting to sync](screenshots/trips_pending.png) | ![Profile with sync and notifications](screenshots/profile.png) | ![Log out confirmation](screenshots/logout_dialog.png) | ![Android permission dialog](screenshots/notification_permission.png) | ![Reminder and sync notifications](screenshots/notifications.png) |

**Offline**

| Explore offline | Profile offline | No data and no internet |
|---|---|---|
| ![Cached catalog with the offline banner](screenshots/explore_offline.png) | ![Cached profile with the offline banner](screenshots/profile_offline.png) | ![Error state with Try again](screenshots/error_state.png) |

**Trip screens**

| New trip | Form validation | Places | Packing list | Status | History |
|---|---|---|---|---|---|
| ![New trip form](screenshots/image2.png) | ![Validation errors](screenshots/image3.png) | ![Places tab](screenshots/image4.png) | ![Packing list with templates](screenshots/image5.png) | ![Status tab](screenshots/status_planning.png) | ![Status history](screenshots/status_history.png) |

| Weather | Same dates last year | Weather error | Undo | Share | Delete trip |
|---|---|---|---|---|---|
| ![Forecast by day](screenshots/weather_forecast.png) | ![Last year's weather](screenshots/weather_last_year.png) | ![Weather error](screenshots/weather_error.png) | ![Undo snackbar](screenshots/image8.png) | ![Share the plan](screenshots/image6.png) | ![Delete confirmation](screenshots/image7.png) |

---

## Network integration

### Own backend (Django REST Framework + JWT)

| Endpoint | Used for |
|---|---|
| `POST api/auth/register/` | sign up → user + `access` and `refresh` tokens |
| `POST api/auth/login/` | log in → tokens |
| `POST api/auth/refresh/` | new `access` token when the old one expires (30 min) |
| `POST api/auth/logout/` | the `refresh` token is blacklisted on the server |
| `GET api/auth/me/` | profile screen |
| `GET / POST api/trips/`, `PATCH / DELETE api/trips/{id}/` | trip synchronization (paginated list, `page_size=50`) |
| `GET api/countries/` | Explore → Countries (all pages) |
| `GET api/places/popular/?limit=20` | Explore → Popular places |

- **Retrofit** interface `BackendApi` with `suspend` functions, called from repositories inside coroutines.
- **Authentication:**
  - `AuthInterceptor` adds `Authorization: Bearer <access>` to every request.
  - `TokenAuthenticator`: when the server answers **401**, it gets a new access token with the refresh token and repeats the request once.
    If the refresh token is also rejected, the session is cleared and the user sees the login prompt.
- **Session:** tokens are saved in **DataStore** (`SessionStore`), so the user stays logged in after a restart.
- **Errors:**
  - `ApiErrors.kt` turns exceptions into messages: no connection, wrong username or password, server error, or the server's own message.
  - Validation errors from DRF (`{"username": ["…"]}`) are shown under the matching form field.
- **Retries:**
  - `retryIO` makes up to 3 attempts with growing pauses (0.5 s, 1 s) when the network fails.
  - Every error screen has a **Try again** button.
- **Weather:** the public Open-Meteo API (geocoding + forecast / archive), no API key.

### Synchronization of trips

```
Phone (Room) ──push──►  Django  ──pull──► Phone (Room)
  CREATE  → POST                          new on the server        → insert
  UPDATE  → PATCH                         changed on the server    → update (if not changed on the phone)
  DELETE  → DELETE                        deleted on the server    → delete
```

- Every trip in Room has `serverId` and `syncState` (`SYNCED`, `CREATE`, `UPDATE`, `DELETE`).
  - A change on the phone is saved **immediately** to Room with the matching state, and the UI updates through `Flow`.
  - Then a sync is started.
- **Deleting** a trip that is already on the server marks it `DELETE` (soft delete). The row is removed only after the server confirmed.
- `TripSyncer` first **pushes** the local changes, then **pulls** all pages from the server.
- **Conflicts:**
  - A trip changed on the phone and not sent yet keeps the phone's version.
  - A trip deleted on the website is removed from the phone.
- **Bad data:** if the server rejects a trip (e.g. the city is not found), the error is saved in `syncError` and shown on the trip card.
- **What is synced:** title, city, dates and notes; the country is set by the server.
  Places, packing list and statuses are features of the phone and are stored only in Room.

## Offline functionality

| Data | Stored in | Offline |
|---|---|---|
| Trips with places, packing list, statuses | Room (`trips`, `places`, `packing_items`, `status_changes`) | full create / edit / delete; changes wait for the internet |
| Explore catalog | Room cache (`countries_cache`, `popular_places_cache`) | shown with an *Offline* banner and the time of the last update |
| Profile | Room cache (`profile_cache`) | shown with an *Offline* banner |
| Session | DataStore | the user stays logged in |

- **Cache refresh:** Explore and Profile show the cached data at once and refresh it from the server **every time the screen is opened**
  (and with the **⟳ Refresh** button). The cache is replaced in one transaction.
- With nothing cached and no internet, the screen shows an error with **Try again**.
- The trips list shows *"N change(s) saved on the phone…"* while some changes are not on the server yet,
  and every such trip has a *"⏳ Waiting to sync"* badge.

## Background tasks (WorkManager)

| Work | When | Constraint | What it does |
|---|---|---|---|
| `SyncWorker` (one-time) | after every change, after login, **⟳ Sync** | network connected | push + pull trips, refresh Explore and the profile, check reminders |
| `SyncWorker` (periodic) | every 6 hours | network connected | same, so the phone gets trips created on the website |
| `ReminderWorker` (periodic) | every 12 hours | none | reminder for trips that start tomorrow |

- With no internet, the work **waits** for the network: it runs by itself when the connection is back, even if the app is closed.
- A network error or server error (5xx) → `Result.retry()` with **exponential backoff** (30 s, 1 min, 2 min…), up to 5 attempts.
- `401` (session expired) → the work stops.
- Unique work names (`sync_now`, `APPEND_OR_REPLACE`) prevent two syncs running at the same time.
- The **⟳ Sync** button and the Profile screen show a progress indicator while a sync is running (`getWorkInfosForUniqueWorkFlow`).
- Logout cancels the sync work.

## Notifications

| Channel | Importance | Triggered by |
|---|---|---|
| `trip_reminders` — *Trip reminders* | default | a trip that is not completed or cancelled starts **tomorrow** (once per trip and date) |
| `sync` — *Synchronization* | low | a sync brought trips created or deleted **on the website**, uploaded changes that were **waiting for the internet**, or the server rejected a trip |

- Android 13+: the app asks for `POST_NOTIFICATIONS` once after the first login.
  The Profile screen shows whether notifications are on and has a button to ask again or open the system settings.
- Tapping a notification opens the app.
- Notifications are shown only when something really happened. A sync with no changes is silent.

---

## Architecture (MVVM + Repository)

```
UI (Compose)                 ViewModel                    Repository                       Data sources
─────────────                ─────────                    ──────────                       ────────────
ExploreScreen   ◄─StateFlow─ ExploreViewModel  ──────────► ExploreRepository ──┬─► BackendApi (Retrofit)
LoginScreen     ◄─StateFlow─ LoginViewModel    ──────────► AuthRepository   ──┤   + Room cache (CacheDao)
ProfileScreen   ◄─StateFlow─ ProfileViewModel  ──────────► AuthRepository   ──┘   + SessionStore (DataStore)
TripsListScreen ◄─StateFlow─ TripsListViewModel ─────────► TripRepository  ────► TripDao (Room)
TripDetail / TripForm / Weather ... (as before)                    │
                                                                   └─ onTripsChanged ─► WorkScheduler ─► SyncWorker ─► TripSyncer
```

- **Room is the single source of truth.** Screens read only from Room through `Flow`; the network only updates Room.
- **ViewModels** expose `StateFlow<UiState>`; screens collect it with `collectAsStateWithLifecycle()`.
- Every ViewModel combines several flows (`combine` + `stateIn`): data from Room, session, sync state, screen controls.
- **Three kinds of models:**
  - **DTO** (`data/remote/BackendDtos.kt`, `WeatherDtos.kt`) mirror the JSON;
  - **Entities** (`data/local/Entities.kt`, `CacheEntities.kt`) are Room tables;
  - **domain models** (`data/Models.kt`, `AccountModels.kt`, `Weather.kt`) are used by the UI.

  Mappers convert between them (`data/local/Mappers.kt`, `TripSyncer`).
- **Manual dependency injection:** `TripPlannerApplication` creates the database, `SessionStore`, Retrofit clients, repositories,
  `TripSyncer` and `WorkScheduler` once; ViewModels get them through `viewModelFactory`.
- **Navigation:** a bottom bar (*Explore / My trips / Profile*) + `login`, `trip/{id}`, `trip_form`, `weather/{id}`.
  The start screen is *My trips* for a logged-in user and *Explore* for a guest.

### Database (Room, version 2)

| Table | Purpose |
|---|---|
| `trips` | trips + `serverId` (unique index), `syncState`, `syncError` |
| `places`, `packing_items`, `status_changes` | data of a trip, `CASCADE` on delete; read with the trip as `TripWithDetails` (`@Embedded` + `@Relation`) |
| `countries_cache`, `popular_places_cache`, `profile_cache` | cached server data for offline use |

- **Migration `MIGRATION_1_2`** (`data/local/Migrations.kt`) adds the sync columns and the cache tables **without losing the user's data**.
  Trips that existed before the update get `syncState = CREATE` and are uploaded after the first login.
- Logout or a login as another user clears the local trips and the profile, so one user never sees another user's data.

### Project structure (new and changed in the End-term)

```
app/src/main/java/com/example/tripplanner/
├── TripPlannerApplication.kt   # dependency container, notification channels, periodic work
├── data/
│   ├── AccountModels.kt        # UserProfile, Country, PopularPlace, SyncReport (domain)
│   ├── AuthRepository.kt       # sign up, log in, log out, profile
│   ├── ExploreRepository.kt    # countries + popular places: server → Room cache
│   ├── Models.kt               # + SyncState, Trip.serverId / syncState / syncError
│   ├── RoomTripRepository.kt   # local changes mark the trip for sync
│   ├── local/
│   │   ├── CacheEntities.kt    # cache tables
│   │   ├── CacheDao.kt         # cache queries (Flow) and replace in a transaction
│   │   ├── Migrations.kt       # Room migration 1 → 2
│   │   ├── TripDao.kt          # + queries for synchronization
│   │   └── TripDatabase.kt     # version 2
│   ├── remote/
│   │   ├── BackendApi.kt       # Retrofit interface of our Django API
│   │   ├── BackendDtos.kt      # DTOs for the backend JSON
│   │   ├── BackendClient.kt    # OkHttp + Retrofit with auth
│   │   ├── AuthHttp.kt         # AuthInterceptor + TokenAuthenticator
│   │   └── ApiErrors.kt        # error messages, field errors, retryIO
│   ├── session/SessionStore.kt # tokens in DataStore
│   └── sync/TripSyncer.kt      # two-way synchronization of trips
├── notifications/Notifications.kt  # channels and notifications
├── work/
│   ├── WorkScheduler.kt        # starts, schedules and cancels the work
│   ├── SyncWorker.kt           # background sync with retries
│   └── ReminderWorker.kt       # trip reminders
└── ui/
    ├── ExploreScreen.kt / ExploreViewModel.kt
    ├── LoginScreen.kt   / LoginViewModel.kt
    ├── ProfileScreen.kt / ProfileViewModel.kt
    ├── TripPlannerNavHost.kt   # bottom bar, routes, login guard, permission request
    └── components/StateViews.kt  # Loading, Error, Offline banner, Login prompt
```

## Technologies

| | |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3, Navigation Compose |
| Architecture | MVVM, Repository, unidirectional data flow, manual DI |
| Async | Coroutines, Flow, StateFlow, `collectAsStateWithLifecycle` |
| Local data | Room (entities, DAO, relations, transactions, migration), DataStore Preferences |
| Network | Retrofit, OkHttp (interceptor, authenticator, logging), Gson |
| Background | WorkManager (constraints, backoff, periodic and unique work) |
| Backend | Django + Django REST Framework + Simple JWT + PostgreSQL, run with Docker Compose |
| External API | Open-Meteo (weather) |

---

## Installation and configuration

### 1. Start the backend

The backend is the Trip Planner web project (Django + PostgreSQL + nginx in Docker Compose).

```bash
git clone https://github.com/MoldabayevaMadina/trip-planner.git
cd <trip-planner>
cp .env.example .env          # fill in your own values (database password, secret key…)
docker compose up -d --build
```

- In `.env`, `DJANGO_ALLOWED_HOSTS` must contain `localhost`.
- Check that `http://localhost:8080/api/countries/` opens in the browser.
- `.env` contains secrets and is **not** in Git. Only `.env.example` with empty values is committed.

### 2. Connect the emulator to the backend

The app calls `http://localhost:8080/` (set in `app/build.gradle.kts` → `buildConfigField("API_BASE_URL")`).
Forward the emulator's port 8080 to the computer:

```bash
adb reverse tcp:8080 tcp:8080
```

On Windows, if `adb` is not in `PATH`:

```bat
:: cmd
"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" reverse tcp:8080 tcp:8080
```
```powershell
# PowerShell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8080 tcp:8080
```

> `adb reverse` is reset when the emulator restarts. Run it again after every restart.
> For a real phone in the same Wi-Fi network, set `API_BASE_URL` to `http://<computer IP>:8080/`
> and add that IP to `DJANGO_ALLOWED_HOSTS`.

Plain HTTP is allowed only for `localhost`, `127.0.0.1` and `10.0.2.2` (`res/xml/network_security_config.xml`).
All other traffic (Open-Meteo) uses HTTPS.

### 3. Run the app

1. Open the project in **Android Studio** and wait for Gradle sync.
2. Choose an emulator with **Android 8.0 (API 26)** or newer and press **Run ▶**.
3. Create an account on the **Profile** tab → *Sign up*. Allow notifications when asked.

### How to try the main scenarios

- **Sync:** create a trip in the app → **⟳ Sync** → it is on the website (`http://localhost:8080`, same account).
  Create a trip on the website → **⟳ Sync** in the app.
- **Offline:** on the emulator the backend is reached through `adb reverse`, which keeps working in airplane mode.
  To be really offline, turn on airplane mode **and** remove the forwarding: `adb reverse --remove tcp:8080`.
  1. Create or edit a trip: it shows *⏳ Waiting to sync*.
  2. Explore and Profile → **⟳ Refresh**: cached data with the *Offline* banner.
  3. Run `adb reverse tcp:8080 tcp:8080` again, then turn airplane mode off:
     the change is sent by itself and a notification appears.
- **Reminder:** create a trip that starts tomorrow → **⟳ Sync** → a *starts tomorrow* notification.
- **Session:** close the app completely and open it again. You are still logged in.
- **Logs:** Logcat, filter `okhttp`, shows every request and response code.