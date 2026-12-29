# Contributing to Budzy

Thank you for helping. Reports from real earbuds are as useful as code: the README lists the pairs nobody has confirmed yet.

## Branches

`master` is the only branch you need. Start your branch there and open your pull request against it. The branches `dev` and `staging` hold BudBuddy's old code and are not used.

For anything bigger than a small fix, please open an issue first, so nobody does the same work twice.

## Code Quality & Architecture

We try to keep our codebase clean, responsive, and robust. It's super helpful if you can try to align with our general patterns:

### 1. Modern Kotlin & Compose
- We prefer using **Jetpack Compose** for the UI, styled with **Material Design 3**.
- We're currently targeting **JVM 21**. 

### 2. Unidirectional Data Flow (UDF)
- **State Holders:** We generally expose state from `ViewModel`s using `StateFlow` and collect them in the UI via `collectAsState()`.
- **Flow Combining Quirks:** When combining many flows into a single UI State (like in `BudsViewModel`), consider grouping them into private data classes first (e.g., `ConnectionGroup`, `MediaGroup`). *Kotlin's standard `combine` limits us to 5 flows, so grouping helps us get around this cleanly.*
- **Subscription:** Try to use `.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialValue)` when exposing state to help save background resources.
- **Local State:** We typically save `remember { mutableStateOf(...) }` for transient UI states (like active tabs or dialog toggles).

### 3. Fluid Animations
- **Motion matters:** We enjoy using fluid animations! It's nice when new components use Compose APIs like `AnimatedVisibility`, `animateDpAsState`, and `spring()` physics to match the existing dynamic aesthetic. 
- **Side Effects:** Try to handle UI events thoughtfully: `LaunchedEffect` for state-driven side effects and `rememberCoroutineScope()` for callback-driven actions (like button clicks) usually work best.

### 4. Dependency Injection
- We use a lightweight manual DI approach via `ServiceLocator`. 
- We'd prefer to avoid heavy frameworks like Hilt, Dagger, or Koin for now. If you need a dependency, you can usually just inject it through the `ServiceLocator` as seen in the existing ViewModels.

### 5. AI-Assisted Development
- We **encourage** the use of AI tools to help write and review code.
- However, **AI slop will not be tolerated.** Please make sure any generated code is reviewed, fully understood, and generally aligns with the core patterns defined above before opening a PR.

### How to contribute

1. Fork the repository and create a branch from `master`.
2. Make your change, with a test where one fits.
3. Run `./gradlew testGithubDebugUnitTest`.
4. If you changed `tools/render-buds/models.js`, copy it to `site/models.js`.
5. Open a pull request against `master`, and say which earbuds and phone you tried it on.

GitHub then runs the tests and builds every edition. A pull request never gets the signing key. [RELEASING.md](RELEASING.md) explains how versions are made.
