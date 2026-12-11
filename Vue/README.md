# QueueCare (Vue 3 Starter)

A **Vue 3** starter project (JavaScript, Composition API `<script setup>`, without JSX or Vitest) based on the standard `npm create vue@latest` template, featuring a unified strict design system, panel separation via `vue-router` and `views`, and reusable UI/layout parts in `components`.

Configured to connect to the **Spring Boot MySQL API Starter** backend (`http://localhost:8080` by default, configurable via `VITE_API_BASE_URL`).

## Scaffolding the Base Template

When initializing a project with:

```bash
npm create vue@latest
```

select the following options:

- **TypeScript**: No
- **JSX Support**: No
- **Vue Router**: Yes
- **Pinia**: Yes
- **Vitest / End-to-End Testing**: No
- **ESLint**: Yes
- **Prettier**: Yes

## Installing Dependencies

Install all dependencies defined in `package.json`:

```bash
npm install
```

Individual installation commands for runtime and development dependencies:

```bash
# Runtime dependencies
npm install vue vue-router pinia lucide-vue-next

# Development dependencies (bundler, styling, linting, formatting)
npm install -D vite @vitejs/plugin-vue tailwindcss @tailwindcss/vite eslint @eslint/js eslint-plugin-vue eslint-config-prettier prettier globals
```

## Available Scripts

```bash
# Start the development server (port 3000)
npm run dev

# Build for production
npm run build

# Preview production build
npm run preview

# Lint code with ESLint
npm run lint

# Format code with Prettier
npm run format
```

## Project Structure

```text
src/
├── assets/
│   └── main.css                      # Base styles and strict design tokens (Tailwind CSS v4)
├── components/                       # Reusable UI and layout components
│   ├── AppFooter.vue                 # Shared footer
│   ├── AppHeader.vue                 # Shared panel navigation header
│   ├── EmergencyListTable.vue        # Clickable emergency departments list
│   ├── HomeDepartmentsTable.vue      # Home departments table with queue and wait times
│   ├── PanelEntryButton.vue          # Workspace entry button component
│   ├── PanelLayout.vue               # Unified strict page shell
│   ├── PanelTitleCard.vue            # Reusable panel title header block
│   ├── QueueStatusTable.vue          # High-density ticket queue table
│   └── StateFeedback.vue             # Reusable loading, error, and empty state view
├── config/
│   └── settings.js                   # Application settings (API_BASE_URL, CURRENT_DATE)
├── router/
│   └── index.js                      # Routing between the landing page and separate panels
├── services/
│   └── api.js                        # HTTP client for Spring Boot API endpoints
├── stores/
│   ├── auth.js                       # Pinia store for auth credentials and 401 return URL
│   ├── dashboard.js                  # Pinia store for departments and 30s queue polling
│   ├── home.js                       # Pinia store for home departments and wait-time estimates
│   ├── panels.js                     # Pinia store for panel registry and active state
│   └── triage.js                     # Pinia store for triage queue, intake, and updates
├── utils/
│   └── waitTime.js                   # Reusable wait time estimation helper
├── views/                            # Pages and separate user-group panels
│   ├── DepartmentDetailsView.vue     # Department details and coordinates (/departments/:emergencyId)
│   ├── HomeView.vue                  # Common landing page with departments list and city filter
│   ├── LoginView.vue                 # Authentication page with redirect back after sign-in
│   ├── dashboard/
│   │   ├── QueuePanelView.vue        # Queue status view (/dashboard/queue/:emergencyId)
│   │   └── dashboard.vue             # Departments list view (/dashboard)
│   ├── triage/
│   │   ├── TriageAddPatientView.vue  # New patient registration (/triage/new)
│   │   ├── TriageEditPatientView.vue # Patient CTAS and state editor (/triage/patient/:ticketId)
│   │   └── TriageQueueView.vue       # Triage nurse queue list (/triage)
│   └── visitor/
│       └── visitorPanel.vue          # Ticket number entry panel (/visitor)
├── App.vue
└── main.js
```
