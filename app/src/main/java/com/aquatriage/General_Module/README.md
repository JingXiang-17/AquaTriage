# Core Module (Android, Java)

The shared foundation every other module in the app depends on. Native Android app written in **Java**.

| Part | What it does | Where |
|------|--------------|-------|
| **Auth** | Login, signup, logout, password reset, stay logged in | `auth/AuthService.java`, `ui/Login/Signup/ResetPassword*Activity` |
| **User accounts** | Profile screen, roles (Student / Admin), admin user management | `model/`, `ui/ProfileFragment`, `ui/AdminFragment` |
| **App shell** | Top bar, bottom navigation, home screen, shared theme | `ui/MainActivity`, `ui/HomeFragment`, `res/values/themes.xml` |
| **Shared setup** | SQLite database connection and the common `User` model | `storage/SqliteUserRepository`, `CoreApp.java`, `model/User` |

## Run it

1. Install **Android Studio** (current version) and open this folder (`File > Open`).
2. Wait for the Gradle sync to finish (it downloads what it needs the first time).
3. Create an emulator (`Device Manager`) or plug in a phone with USB debugging, then press **Run**.

Requirements: Android 8.0 (API 26) or newer, JDK 17 (bundled with Android Studio).

Run the unit tests (no phone needed): `./gradlew test` or right-click `app/src/test` > Run.

### First login

A default admin is created on the first launch:

- Username: `admin`
- Password: `Admin@1234`

Change it on the **Profile** tab. New signups are always **Student** accounts; admins can promote users in the **Admin** tab (only visible to admins).

## Plug your module in (for teammates)

1. Create your screen as a `Fragment` (for example `CoursesFragment`).
2. Register it in `CoreApp.java`:

```java
modules.register(new AppModule("courses", "Courses", "Browse and join courses",
        R.drawable.ic_home, Role.STUDENT, CoursesFragment::new));
```

It automatically gets a bottom-navigation tab and a card on the Home screen, and is hidden from users without the required role. The bottom bar shows up to 5 tabs; extra modules are still reachable from Home.

Handy things inside your fragment:

- `CoreApp.auth().getCurrentUser()` gives the logged-in user.
- `Background.run(this, () -> slowWork(), (result, error) -> { ... })` runs slow work (database, network) off the main thread and returns to the UI safely.
- Colors live in `res/values/colors.xml`, text styles in `themes.xml`; use them so everything looks consistent.

## Data storage

Users are stored in the phone's SQLite database (passwords are salted PBKDF2 hashes, never plain text), and the logged-in user id is kept in SharedPreferences.

To use Firebase, Supabase or your own server later, write a class that implements `data/UserRepository` and pass it to `AuthService` in `CoreApp`. Nothing else changes.

## Notes

- **Password reset** is a demo flow: the username and email must match an account. A real app should email a one-time code or link.
- Add your own tables (courses, grades, ...) in `SqliteUserRepository.onCreate` or a new repository next to it; raise `DB_VERSION` when you change the schema.

## Structure

```
app/src/main/java/com/example/coremodule/
  CoreApp.java            app start-up: storage, auth, module list
  model/                  User, Role
  data/                   UserRepository (interface)
  auth/                   AuthService, PasswordHasher, SessionStore, AuthException
  storage/                SqliteUserRepository, PrefsSessionStore
  shell/                  AppModule, ModuleRegistry, Navigator
  ui/                     activities, fragments, adapter
  util/                   Background, UiUtil
app/src/main/res/         layouts, theme, colors, icons
app/src/test/             unit tests for the auth logic
```
