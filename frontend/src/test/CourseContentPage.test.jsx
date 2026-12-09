import React from "react";
import { render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import CourseContentPage from "../pages/CourseContentPage";
import * as contentService from "../services/contentService";
import { useAuth } from "../features/identity/auth/AuthContext.jsx";

// ✅ Mock paths MUST match the import paths character-for-character.
jest.mock("../services/contentService");
jest.mock("../features/identity/auth/AuthContext.jsx", () => ({
  useAuth: jest.fn(),
}));

function renderWithRouter(courseId = "1") {
  return render(
    <MemoryRouter initialEntries={[`/my-learning/${courseId}/content`]}>
      <Routes>
        <Route
          path="/my-learning/:courseId/content"
          element={<CourseContentPage />}
        />
      </Routes>
    </MemoryRouter>
  );
}

describe("CourseContentPage", () => {
  beforeEach(() => {
    jest.clearAllMocks();

    useAuth.mockReturnValue({
      user: { id: 100, username: "learner-user" },
    });
  });

  test("shows loading state initially", () => {
    contentService.getCourseContent.mockReturnValue(new Promise(() => {}));
    contentService.getCourseProgress.mockReturnValue(new Promise(() => {}));

    renderWithRouter("1");

    expect(screen.getByText(/loading course content/i)).toBeInTheDocument();
  });

  test("renders modules and lessons after successful fetch", async () => {
    contentService.getCourseContent.mockResolvedValue([
      {
        id: 1,
        courseId: 1,
        title: "Module 1",
        description: "Intro module",
        position: 1,
        lessons: [
          {
            id: 10,
            moduleId: 1,
            title: "Lesson 1",
            description: "Intro lesson",
            position: 1,
            required: true,
            resources: [],
          },
        ],
      },
    ]);

    contentService.getCourseProgress.mockResolvedValue({
      learnerId: 100,
      courseId: 1,
      completionPercent: 0,
      completed: false,
      lessonProgress: [],
    });

    renderWithRouter("1");

    expect(await screen.findByText(/module 1/i)).toBeInTheDocument();
    expect(screen.getByText(/lesson 1/i)).toBeInTheDocument();
    expect(screen.getByText(/completion:/i)).toBeInTheDocument();
  });

  test("shows error message when fetch fails", async () => {
    contentService.getCourseContent.mockRejectedValue(
      new Error("Failed to fetch course content.")
    );
    contentService.getCourseProgress.mockResolvedValue({
      learnerId: 100,
      courseId: 1,
      completionPercent: 0,
      completed: false,
      lessonProgress: [],
    });

    renderWithRouter("1");

    await waitFor(() => {
      expect(
        screen.getByText(/failed to fetch course content/i)
      ).toBeInTheDocument();
    });
  });
});