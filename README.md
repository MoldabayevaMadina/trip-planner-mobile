# Trip Planner (Android)

An Android app that helps you get ready for a trip: plan the places you want to visit,
pack your bag with smart checklists, move the trip through its stages from planning to the end,
keep trip notes, check the weather for every day of the trip and share the plan with your travel companions.

Built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Navigation Compose**, **Room** and **Retrofit**.

## Weather for the trip (REST API, Task 4)

The trip screen has a **🌤 Weather for the trip** button. It opens a screen with the weather for every day of the trip,
loaded from the free [Open-Meteo](https://open-meteo.com/) REST API (no API key) with **Retrofit** and **coroutines**.

| Weather by day | Same dates last year | No internet |
|---|---|---|
| ![Forecast for every day of the trip](screenshots/weather_forecast.png) | ![A far trip: real weather on the same dates last year](screenshots/weather_last_year.png) | ![Error state with a Try again button](screenshots/weather_error.png) |

### How it works

1. **Geocoding** — `GET https://geocoding-api.open-meteo.com/v1/search?name=Istanbul&count=5`
   turns the trip's city into coordinates (a result in the trip's country is preferred: Paris, France — not Paris, Texas).
2. **Weather** — one of two endpoints, chosen by the trip dates:

| Trip dates | Endpoint | Shown as |
|---|---|---|
| within the next 16 days | `api.open-meteo.com/v1/forecast` | Forecast (with the chance of rain) |
| more than 16 days ahead | `archive-api.open-meteo.com/v1/archive`, dates minus one year | Same dates last year |
| more than 60 days ago | `archive-api.open-meteo.com/v1/archive` | Actual weather |

The two requests run one after another inside one coroutine, so the code reads like ordinary sequential code
and the main thread is never blocked.

### Requirements

| Requirement | Implementation |
|---|---|
| Kotlin data classes for the API response | `data/remote/WeatherDtos.kt`: `GeocodingResponse`, `GeocodingResult`, `WeatherResponse`, `DailyDto`; `@SerializedName` maps JSON names such as `temperature_2m_max` |
| Retrofit | `data/remote/WeatherApi.kt` — interface with `@GET` / `@Query`; `data/remote/RetrofitClient.kt` — one Retrofit + OkHttp instance, Gson converter, logging interceptor |
| Coroutines | API functions are `suspend`; `WeatherViewModel` calls them in `viewModelScope.launch` |
| Loading, success and error states | `WeatherUiState` sealed interface: `Loading` (progress indicator), `Success` (the list), `Error` (no internet / server error / city not found) with a **Try again** button |
| LazyColumn | `WeatherScreen.kt`: a header card + one card per day (date, icon, description, max / min temperature, rain) with stable keys |
| Repository + ViewModel, no Retrofit in the UI | `WeatherScreen` → `WeatherViewModel` → `WeatherRepository` → `WeatherApi`; the UI only sees `WeatherUiState` |

- **DTO vs model:** `WeatherDtos.kt` mirrors the JSON (Open-Meteo returns the days as parallel arrays),
  `Weather.kt` is the app model (`DayWeather` — one object per day). The repository converts one into the other,
  so the screen does not depend on the API format.
- **Errors** are turned into user messages in the ViewModel: `IOException` → "No internet connection",
  `HttpException` → "Weather service error (code)", `CityNotFoundException` → "City … was not found".
  `CancellationException` is rethrown, so closing the screen just stops the request.
- **Rotation:** the request is made in the ViewModel's `init`, and the ViewModel survives rotation, so the data is not loaded again.
- **Refresh** in the top bar loads the data again.
- Requests are logged to Logcat (filter `okhttp`).

## Trip status workflow (additional feature)

Every trip goes through stages. Moving to the next stage is allowed only when its condition is met,
and every change is saved to the history in the database.

| Trips with statuses | Planning: blocked step | Ready | History |
|---|---|---|---|
| ![Trips list with a status badge on every card](screenshots/trip_status.png) | ![Planning: "Mark as ready" is disabled until everything is packed](screenshots/status_planning.png) | ![Ready: the trip can start only on its start date](screenshots/status_ready.png) | ![History of status changes](screenshots/status_history.png) |

```
PLANNING ──→ READY ──→ IN PROGRESS ──→ COMPLETED
   │  ↑        │
   │  └────────┘  back to planning
   ↓
CANCELLED ──→ PLANNING  (restore)
```

| Transition | Condition |
|---|---|
| Planning → Ready | at least one place, and every packing item is packed |
| Ready → In progress | the start date has come |
| In progress → Completed | all places are visited, or the last day has come |
| Ready → Planning, → Cancelled, Cancelled → Planning | always |

- A disabled button shows the reason, e.g. "⛔ Pack 2 more items" or "⛔ You can start on 2026-11-20".
- The **Status** tab shows the current stage on a 4-step bar, the possible next steps and the full history with date and time.
- Every trip card in the list shows a colored status badge; a change on the Status tab appears in the list at once.
- The rules live in `data/TripWorkflow.kt` and are checked again in the repository before saving,
  so the UI can't skip them.
- The new status and its history record are saved in one Room transaction.
- A snackbar confirms every change ("Status changed to 🎒 Ready").

## Screenshots (Tasks 2–3)

| Trips | New trip | Form validation |
|---|---|---|
| ![Trips list with search, filters and trip status](screenshots/image1.png) | ![New trip form with days preview](screenshots/image2.png) | ![Validation errors in the trip form](screenshots/image3.png) |

| Places | Packing list | Undo delete |
|---|---|---|
| ![Places tab with categories and visited checkboxes](screenshots/image4.png) | ![Packing list with templates](screenshots/image5.png) | ![Snackbar with Undo after deleting a place](screenshots/image8.png) |

| Share | Delete trip |
|---|---|
| ![Sharing the trip plan](screenshots/image6.png) | ![Delete confirmation dialog](screenshots/image7.png) |

## Features

- **Trips list** — search by city, country or title (debounced), filter *All / Upcoming / Past*, sorted by date, a status badge on every card.
- **Trip status workflow** — *Planning → Ready → In progress → Completed* (or *Cancelled*) with conditions and history (see above).
- **Countdown** — "In 5 days", "Tomorrow", "Now · day 2 of 5", "Finished".
- **Create and edit trips** — a separate form screen with validation (city required, valid dates, end not before start) and a live "N days" preview.
- **Trip notes** — hotel, booking number, contacts; shown on the trip screen and included when sharing.
- **Places to visit** — add a place with a category (🏛 🖼 🍽 🚶 🛍 📍), tick it off when visited, progress bar.
- **Packing list** — add items, tick them off (packed items move to the bottom), progress bar.
- **Packing templates** — one tap adds a ready list (*Essentials, City, Beach, Mountains*); duplicates are skipped.
- **Undo** — deleted places and packing items can be restored from a snackbar, at their old position.
- **Safe delete** — deleting a trip asks for confirmation; the trip's places, packing list and history are deleted with it.
- **Share** — sends the trip plan (status, dates, notes, places, what is still to pack) to Telegram, WhatsApp, SMS, etc.
- **Weather for the trip** — forecast for every day from the Open-Meteo REST API, or the same dates last year for far trips (see above).
- **Persistent data** — everything is stored in a local Room database and stays after the app is closed.
- **Configuration changes** — data, open tab, dialogs and typed text survive screen rotation.

## How to run

1. Clone the repository and open the folder in **Android Studio**.
2. Wait for Gradle sync to finish.
3. Select an emulator or device with **Android 8.0 (API 26) or newer** and press **Run ▶**.

On the first launch the database is filled with three demo trips, so there is something to try right away.
After that, all trips you create, change or delete are kept in the database between launches.

The weather screen needs an internet connection (the app has the `INTERNET` permission). No API key is needed.
To see the error state, turn on airplane mode on the emulator and press **Refresh**.

## Navigation

Four screens connected with **Navigation Compose** (`ui/TripPlannerNavHost.kt`):

```
trips ──tap a trip──► trip/{tripId} ──Edit──► trip_form?tripId={tripId}
  │                        │
  │                        └──🌤 Weather──► weather/{tripId}
  │
  └──+ New trip──► trip_form ──Create──► trip/{newId}   (the form is removed from the back stack)
```

- The trip id is passed as a route argument (`NavType.LongType`); the ViewModel reads it from `SavedStateHandle`.
- System "Back" works through the navigation back stack.
- When a trip disappears from the database, its screen returns to the list automatically.

## Architecture (MVVM)

```
UI (Route + stateless Screen) ──events──► ViewModel ──suspend calls──► TripRepository ──► TripDao ──► Room (SQLite)
            ▲                                │                                                │
            └──── UiState (StateFlow) ◄──────┴────────────── Flow<List<Trip>> ◄───────────────┘

WeatherScreen ──retry──► WeatherViewModel ──trip──► TripRepository (Room)
      ▲                        │
      │                        └──suspend──► WeatherRepository ──► WeatherApi (Retrofit) ──► Open-Meteo REST API
      └── WeatherUiState (StateFlow): Loading / Success / Error
```

| Layer | Files | Responsibility |
|---|---|---|
| **UI** | `TripsListScreen`, `TripDetailScreen`, `TripFormScreen`, `WeatherScreen`, `components/` | `...Route` connects to the ViewModel; `...Screen` is stateless and only gets state + callbacks |
| **ViewModel** | `TripsListViewModel`, `TripDetailViewModel`, `TripFormViewModel`, `WeatherViewModel` | One ViewModel per screen; exposes `StateFlow<UiState>`; handles all user actions |
| **Domain** | `data/Models.kt`, `data/Weather.kt`, `data/TripWorkflow.kt`, `data/PackingTemplates.kt` | Immutable models (`Trip`, `Place`, `PackingItem`, `TripStatus`, `StatusChange`, `DayWeather`, `TripWeather`) and the status rules |
| **Repository** | `data/TripRepository.kt`, `data/RoomTripRepository.kt`, `data/WeatherRepository.kt` | Trips: single source of truth on Room. Weather: API calls and mapping DTO → model |
| **Data source** | `data/local/` (Room), `data/remote/` (Retrofit) | Room entities, DAO, database, type converter; Retrofit interface, client and DTOs |
| **App** | `TripPlannerApplication`, `MainActivity` | Creates the database, Room and weather repositories once; hosts the navigation graph (single-activity) |

- **Unidirectional data flow:** state goes down, events go up. Composables never change data themselves.
- **Reactive UI:** Room returns `Flow`, so after every insert, update or delete the new data reaches every screen without manual refreshing.
- **Lifecycle-aware collection:** screens use `collectAsStateWithLifecycle()`, so collection pauses when the app is in the background.
- **Coroutines:** DAO writes are `suspend` functions called with `viewModelScope.launch`, off the main thread;
  the list screen combines trips, search and filter with `combine` + `debounce` + `stateIn`.
- **Dependency injection (manual):** the database and both repositories are created once in `TripPlannerApplication`
  and passed to every ViewModel through `viewModelFactory`.
- **Network:** Retrofit `suspend` functions are called only from `WeatherRepository`; the UI never calls Retrofit directly.

## Database (Room)

| Entity (table) | Fields | Relation |
|---|---|---|
| `TripEntity` (`trips`) | id, title, city, country, startDate, endDate, notes, status | — |
| `PlaceEntity` (`places`) | id, tripId, name, category, visited, position | many → one trip, `CASCADE` |
| `PackingItemEntity` (`packing_items`) | id, tripId, name, packed, position | many → one trip, `CASCADE` |
| `StatusChangeEntity` (`status_changes`) | id, tripId, fromStatus, toStatus, changedAt | many → one trip, `CASCADE` |

- `TripDao` reads a trip together with its places, packing list and history as `TripWithDetails`
  (`@Embedded` + `@Relation`) and returns it as `Flow`.
- Full CRUD: `insert...`, `observeTrips` / `observeTrip` / `getTrip`, `updateTrip` / `updateStatus` / `toggle...`, `delete...`.
- Several related writes (new trip + its first history record, status + history) run in `withTransaction`.
- `position` keeps the order of places and packing items, so Undo puts an item back where it was.
- `LocalDate` is stored as an epoch day with a `TypeConverter`; enums are stored as text.
- Demo trips are added only on the very first launch.

## State management

| Tool | Used for | Why |
|---|---|---|
| Room `Flow` → `ViewModel` + `StateFlow` | trips, trip details, status buttons | persistent app state; outlives the Activity, so it survives rotation |
| `MutableStateFlow<WeatherUiState>` (sealed interface) | weather screen: Loading / Success / Error | the screen is always in exactly one state; `when` shows the matching content |
| `MutableStateFlow` in the ViewModel | search query, filter, trip form fields | screen state that is not stored in the database |
| `Channel` → `receiveAsFlow()` | snackbar messages after an action | one-time events: shown once, not repeated after rotation |
| `SavedStateHandle` | `tripId` navigation argument | passed from the route into the ViewModel |
| `rememberSaveable` | open tab, chosen category, typed place / item name, delete dialog | UI state the user would not want to lose on rotation (saved to `Bundle`) |
| `remember` | `SnackbarHostState`, coroutine scope | temporary UI objects that can't be saved and needn't be |
| **State hoisting** | all `...Screen` composables, `TripFormScreen` fields | values come from the state, changes go up through callbacks |

## Project structure

```
app/src/main/java/com/example/tripplanner/
├── MainActivity.kt              # entry point: theme + navigation
├── TripPlannerApplication.kt    # creates the database and the repositories, adds demo trips once
├── data/
│   ├── Models.kt                # Trip, Place, PackingItem, PlaceCategory, TripStatus, StatusChange
│   ├── Weather.kt               # DayWeather, TripWeather, WeatherSource, weather codes -> icon / text
│   ├── WeatherRepository.kt     # weather repository: API calls + DTO -> model
│   ├── TripWorkflow.kt          # status transitions and their conditions
│   ├── PackingTemplates.kt      # ready-made packing lists
│   ├── SampleData.kt            # demo trips for the first launch
│   ├── TripRepository.kt        # repository interface
│   ├── RoomTripRepository.kt    # repository implementation on Room
│   ├── local/
│   │   ├── Entities.kt          # 4 Room entities + TripWithDetails
│   │   ├── TripDao.kt           # queries (Flow) and writes (suspend)
│   │   ├── TripDatabase.kt      # @Database, single instance
│   │   ├── Converters.kt        # LocalDate <-> Long
│   │   └── Mappers.kt           # entities <-> domain models
│   └── remote/
│       ├── WeatherDtos.kt       # data classes for the Open-Meteo JSON
│       ├── WeatherApi.kt        # Retrofit interface (@GET, @Query, suspend)
│       └── RetrofitClient.kt    # Retrofit + OkHttp + Gson, single instance
└── ui/
    ├── TripPlannerNavHost.kt    # routes and navigation graph
    ├── TripsListScreen.kt       # screen 1: list, search, filters, status badges
    ├── TripsListViewModel.kt
    ├── TripDetailScreen.kt      # screen 2: header, Places / Packing / Status tabs, undo, share
    ├── TripDetailViewModel.kt
    ├── TripFormScreen.kt        # screen 3: create / edit form
    ├── TripFormViewModel.kt
    ├── WeatherScreen.kt         # screen 4: loading / error / LazyColumn of days
    ├── WeatherViewModel.kt      # WeatherUiState, coroutines, error messages
    ├── components/
    │   ├── Components.kt        # reusable composables
    │   └── StatusComponents.kt  # status badge, step bar, transition button, history row
    └── theme/                   # colors, typography, shapes (Material 3)
```

## Compose components

Reusable composables: `TripCard`, `TripCountdown`, `CityBadge`, `VisitedProgress` (places and packing),
`PlaceRow`, `PackingRow`, `AddItemField` (both tabs), `LabeledTextField` (trip form), `AppLogo`, `EmptyState`,
`StatusBadge` (card and header), `StatusStepper`, `StatusActionRow`, `HistoryRow`, `DayWeatherCard` (weather screen).

Material 3: `Scaffold`, `TopAppBar`, `LazyColumn` (stable item keys), `Card`, `TabRow`, `FilterChip`, `AssistChip`,
`OutlinedTextField`, `Checkbox`, `Button`, `OutlinedButton`, `AlertDialog`, `SnackbarHost`, `LinearProgressIndicator`, `CircularProgressIndicator`, `Image`.

The app uses its own Material 3 color scheme (sea teal + sunset coral) for light and dark themes.