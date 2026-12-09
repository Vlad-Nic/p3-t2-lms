# Module 2 — Course & Curriculum frontend

Structure only: screens and course APIs have not been implemented.

Use React/Vite and the existing JavaScript convention (.jsx/.js).
Follow Atomic Design within this feature:

- Shared atoms: reuse src/components/atoms (Button, Input, Badge).
- Molecules: CourseSearchBar, CourseFilters, CourseObjectiveField, CoursePrerequisiteSelect.
- Organisms: CourseCard, CourseList, CourseForm, CategoryForm.
- Templates: CourseManagementLayout.
- Pages: CourseCatalogPage, CourseDetailsPage, ManageCoursesPage, CourseEditorPage, ManageCategoriesPage.
- Services: courseApi.js, using the shared API client and VITE_API_BASE_URL.
- Types: course.types.js can hold JSDoc contracts; do not introduce TypeScript without team agreement.
- Mocks: clearly identified Sprint 1 fixtures, not silent production fallbacks.
- Tests: component, service and role-aware page tests; configure Jest with M1.

Pages own data fetching and pass data down. Atoms are stateless.
Trainer assignment, categories, objectives, prerequisites, search, publish and
archive controls belong here. Lessons and content delivery belong to M3.
UI role guards do not replace backend JWT/RBAC, ownership and team isolation.

Add tests alongside implementation using TDD; overall coverage must exceed 95%.
Do not add empty .jsx files or imports for components that do not exist.
