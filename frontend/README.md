The React frontend for the Team 2 Learning Management System (P2). One app holds the screens for all six modules. It talks to the Spring Boot backend under `/api/v1`, so start the backend first (see `backend/README.md`).

## Prerequisites

| Tool | Version | Check with |
| --- | --- | --- |
| Node.js | 22 (20.19 or newer works) | `node -v` |
| npm | comes with Node | `npm -v` |

The CI pipeline uses Node 22, so use 22 locally to get the same results.

## Getting started

All commands run from the `frontend` folder.

```powershell
cd frontend
npm ci          # install exactly what package-lock.json lists
npm run dev     # start the dev server
```

Open http://localhost:5173. Vite forwards every `/api` request to the backend on http://localhost:8080.

Use `npm ci` rather than `npm install` unless you are adding or upgrading a package on purpose.

### Dev logins

Every account uses the password `Password123!`. They come from the backend `data-dev.sql`, so load that file into your local MySQL `lms` database once.

| Email | Roles | Lands on |
| --- | --- | --- |
| `admin1@lms.dev` | ADMIN, TRAINER | `/admin` |
| `trainer1@lms.dev` | TRAINER | `/trainer` |
| `learner1@lms.dev` | LEARNER | `/dashboard` |
| `inactive@lms.dev` | LEARNER (inactive) | login is refused |

Accounts created on the Register screen are saved in the database through `POST /api/v1/auth/register`.

## Scripts

| Command | What it does |
| --- | --- |
| `npm run dev` | Dev server with hot reload on port 5173 |
| `npm run build` | Production build into `dist/` |
| `npm run preview` | Serves the `dist/` build locally |
| `npm test` | Runs all Jest tests once |
| `npm run test:watch` | Re-runs tests when files change |
| `npm run test:coverage` | Runs tests and writes a coverage report to `coverage/` |
| `npm run test:run` | Runs tests one at a time (`--runInBand`), useful when debugging |
| `npm run test:e2e` | Playwright browser tests in `e2e/` (backend must be running on 8080) |
| `npm run test:e2e:report` | Opens the last Playwright HTML report |

There is no lint script yet.

## Configuration

| Setting | Where | Default | Meaning |
| --- | --- | --- | --- |
| `USE_MOCK_API` | `src/config/apiConfig.js` | `false` | `false` calls the real backend. `true` switches login/register (and M4's services) to in-memory mock data for a backend-free preview. |
| `API_BASE_URL` | `src/config/apiConfig.js` | `/api/v1` | Prefix for every backend call |
| Dev proxy | `vite.config.js` | `/api` to `http://localhost:8080` | In dev, calls to `/api/...` are forwarded to the Spring Boot app |

No secrets belong in the frontend. Never put database passwords or the JWT signing key in this folder.

## Routes

| Path | Who can open it | Page |
| --- | --- | --- |
| `/` | everyone | Redirects to your home page, or to `/login` |
| `/login` | logged-out users | Login (M1) |
| `/register` | logged-out users | Register (M1) |
| `/dashboard` | any logged-in user | Learner home (M1, M6 widgets later) |
| `/courses` | any logged-in user | Course catalogue (M2) |
| `/courses/:courseId` | any logged-in user | Course details (M2), with Enrol (M4) and rating (M5) |
| `/courses/:courseId/reviews` | any logged-in user | Course reviews (M5) |
| `/courses/manage` | TRAINER, ADMIN | Manage my courses (M2; admins see all) |
| `/courses/new`, `/courses/:courseId/edit` | TRAINER, ADMIN | Create or edit a course (M2) |
| `/courses/categories` | ADMIN | Manage categories (M2) |
| `/my-learning` | LEARNER | My Learning: enrolments and progress (M4) |
| `/my-learning/:courseId/assessments` | LEARNER | Assessments and attempts for one course (M4) |
| `/trainer` | TRAINER, ADMIN | Trainer workspace: course content (M3) |
| `/trainer/assessments` | TRAINER | Manage assessments (M4) |
| `/admin` | ADMIN | Admin dashboard (M6) |
| `/admin/users` | ADMIN | Manage users (M1) |
| `/admin/reviews` | ADMIN | Review moderation (M5) |
| `/forbidden` | everyone | 403 page |
| anything else | everyone | 404 page |

How access works:

- Not logged in and opening a protected page: you go to `/login`, then back to that page after logging in.
- Logged in without the right role: you go to `/forbidden`.
- The nav bar only shows links your roles allow.
- These checks only control what the screen shows. The backend must still reject unauthorised API calls.

The notification bell (M6) appears in the nav bar for every logged-in user.

## Folder structure

```text
frontend/
├── index.html
├── package.json
├── vite.config.js
├── jest.config.cjs
├── babel.config.cjs
├── playwright.config.js         # browser (E2E) tests
├── e2e/                         # course-journeys (M2), m4-journeys (M4)
└── src/
    ├── main.jsx                 # entry point, wraps App in BrowserRouter
    ├── App.jsx                  # AuthProvider + routes
    ├── routes/AppRoutes.jsx     # every route in one place
    ├── config/
    │   ├── apiConfig.js         # USE_MOCK_API, API_BASE_URL
    │   └── navigation.js        # nav links and the roles allowed on each page
    ├── services/                # apiClient.js (adds the JWT, 401 logs out), apiError.js, contentService.js (M3)
    ├── styles/theme.css         # team colours and fonts ("Fieldwork" design)
    ├── components/              # shared, reusable by every module
    │   ├── atoms/               # Button, TextInput
    │   ├── organisms/           # NavBar
    │   └── templates/           # AppLayout (nav bar + notification bell + page)
    ├── pages/                   # shared pages: Dashboard, 403, 404, Placeholder,
    │                            # CourseContentPage and TrainerContentManagerPage (M3)
    ├── features/                # one folder per module
    │   ├── identity/            # M1: login, register, manage users, auth context, route guard
    │   ├── courses/             # M2: catalogue, details, course and category management
    │   ├── enrollments/         # M4: enrolment, My Learning, assessments and results
    │   ├── reviews/             # M5: ratings, reviews, moderation
    │   ├── notifications/       # M6: bell and list
    │   └── reporting/           # M6: admin dashboard, learner completion summary
    └── test/
        ├── setupTests.js        # jest-dom + TextEncoder fix for React Router
        ├── styleMock.cjs        # lets tests import .css files
        └── *.test.jsx           # tests for the M3 shared pages
```

Inside a feature folder, follow the same layout:

```text
features/<module>/
├── components/{atoms,molecules,organisms,templates}/
├── pages/
├── services/    # API calls
├── mocks/       # sample data until the backend exists
├── tests/
└── README.md
```

### Atomic Design rules

- **Atoms** (Button, TextInput): no state and no logic, everything comes from props.
- **Molecules** (FormField = label + input + error): small groups of atoms.
- **Organisms** (LoginForm, NavBar): can hold local UI state and validation.
- **Templates** (AuthLayout, AppLayout): layout only, they place children.
- **Pages** (LoginPage): connect to the API, routing and state, and pass data down.

Use the shared atoms in `src/components/atoms` before creating new ones. If your module needs a new atom that others could reuse, add it there.

## Adding your module's page

1. Build the page under `src/features/<module>/pages/`.
2. Add (or update) its entry in `src/config/navigation.js`: path, label, and the roles allowed.
3. In `src/routes/AppRoutes.jsx`, replace the `PlaceholderPage` for that path with your page. Put it inside the matching `ProtectedRoute` so the role check applies.
4. Add tests (see below) and run `npm test`.

Example `navigation.js` entry:

```js
{ to: "/courses", label: "Course catalogue", roles: ALL_ROLES },
```

## Calling the backend

- Put API calls in `src/features/<module>/services/`.
- Call the backend through the shared `src/services/apiClient.js`. It adds `API_BASE_URL` and the login token, and a 401 answer logs the user out. Do not hard-code `http://localhost:8080`.
- Keep a mock with the same methods in `src/features/<module>/mocks/`, and choose between them with `USE_MOCK_API`. See `features/identity/services/authApi.js` and `features/identity/mocks/authMock.js`.
- Errors come back in the shared backend shape (`status`, `code`, `message`, `fieldErrors`, `traceId`). Show users a safe message, never raw server text.
- The logged-in user and token are kept in `sessionStorage` for the current tab only. Read the user with `useAuth()` from `features/identity/auth/AuthContext.jsx`.

## Testing

Tests use Jest, React Testing Library and `@testing-library/user-event`, running in jsdom.

- Name test files `*.test.js` or `*.test.jsx`, anywhere under `src/`.
- Query by role and label (`getByRole`, `getByLabelText`), the way a user or screen reader finds things.
- Components that use routing must be rendered inside `MemoryRouter`:

```jsx
render(
  <MemoryRouter initialEntries={["/admin"]}>
    <App authApi={createMockAuthApi()} />
  </MemoryRouter>,
);
```

- Pass mocks in as props (for example `authApi`) instead of calling the real API.
- A test file must contain at least one test. Use `test.todo("...")` for planned cases.

Current totals: 95 suites, 1496 tests passing (`npm test`).

### Browser (E2E) tests

Playwright tests live in `e2e/` and drive a real Chromium browser against the running backend.

```powershell
npx playwright install chromium   # first time only
npm run test:e2e                  # backend must be running on 8080 with data-dev.sql loaded
```

Each run adds test rows to your local database, so reload `data-dev.sql` into a fresh database before a demo.

## Continuous integration

Every pull request and push to `Development` or `main` runs `.github/workflows/ci.yml`. The frontend job runs `npm ci`, `npm test` and `npm run build` on Node 22. Do not merge a PR whose checks are red.

## Branches and pull requests

- Work on your module branch (for example `M2_<YourName>`), started from `Development`.
- Pull from `Development` often: `git fetch origin` then `git merge origin/Development`.
- Open pull requests into `Development` and ask at least one teammate to review.
- Never commit `node_modules/`, `dist/`, `coverage/`, `playwright-report/` or `test-results/`. They are already in `.gitignore`.

## Troubleshooting

| Problem | Fix |
| --- | --- |
| `npm ci` fails with a lock file error | Your `package.json` and `package-lock.json` disagree. Run `npm install`, then commit both files. |
| Port 5173 already in use | Stop the other dev server, or run `npm run dev -- --port 5174`. |
| `TextEncoder is not defined` in tests | Make sure `src/test/setupTests.js` is the shared version (it adds TextEncoder for React Router). |
| `Your test suite must contain at least one test` | Add `test.todo("...")` to the empty test file. |
| A test cannot find a CSS import | CSS is mapped to `src/test/styleMock.cjs` in `jest.config.cjs`. Check that mapping is still there. |
| Login fails for every account | Check that the backend is running on 8080 and that `data-dev.sql` was loaded into `lms`. |
| A page shows an error message instead of data | The backend stopped. Start it again, then click Retry or reload the page. |
| Git warns `LF will be replaced by CRLF` | Harmless on Windows. |

## Module owners

| Module | Owner | Frontend folder |
| --- | --- | --- |
| M1 Identity, Users & Roles (integration lead) | Kervin Benoit | `features/identity`, shared `components`, `routes`, `config` |
| M2 Course & Curriculum | Elizabeth Amin | `features/courses` |
| M3 Learning Content & Delivery | Phillip Niskanovic | `features/content` |
| M4 Enrolment & Assessment | Ashley Metzler | `features/enrollments` |
| M5 Reviews & Feedback | Vladjimir Nicolas | `features/reviews` |
| M6 Notifications & Reporting | Eoin Nash | `features/notifications`, `features/reporting` |
