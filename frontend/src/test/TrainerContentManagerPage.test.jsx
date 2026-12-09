import React from "react";
import {
  render,
  screen,
  waitFor,
  fireEvent,
  act,
} from "@testing-library/react";
import TrainerContentManagerPage from "../pages/TrainerContentManagerPage";
import * as contentService from "../services/contentService";
import * as courseApi from "../features/courses/services/courseApi";
import { useAuth } from "../features/identity/auth/AuthContext.jsx";

// ✅ Mock paths MUST match the import paths character-for-character.
jest.mock("../services/contentService");
jest.mock("../features/courses/services/courseApi");
jest.mock("../features/identity/auth/AuthContext.jsx", () => ({
  useAuth: jest.fn(),
}));

function deferred() {
  let resolve;
  let reject;
  const promise = new Promise((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

describe("TrainerContentManagerPage", () => {
  beforeEach(() => {
    jest.clearAllMocks();

    useAuth.mockReturnValue({
      user: { id: 42, username: "trainer-user" },
    });

    courseApi.listManageableCourses.mockResolvedValue({
      items: [
        { id: 1, title: "Course One", description: "First course" },
        { id: 2, title: "Course Two", description: "Second course" },
      ],
      page: 0,
      size: 20,
      totalElements: 2,
      totalPages: 1,
    });
  });

  test("shows loading state initially", () => {
    contentService.getCourseContent.mockReturnValue(new Promise(() => {}));

    render(<TrainerContentManagerPage />);

    expect(screen.getByText(/loading your courses/i)).toBeInTheDocument();
  });

  test("selects the initial course and loads its content", async () => {
    contentService.getCourseContent.mockResolvedValue([
      {
        id: 101,
        title: "Module A",
        description: "First module",
        position: 1,
        lessons: [],
      },
    ]);

    render(<TrainerContentManagerPage />);

    expect(await screen.findByText(/module a/i)).toBeInTheDocument();

    const select = screen.getByDisplayValue("Course One");
    expect(select).toBeInTheDocument();

    expect(contentService.getCourseContent).toHaveBeenCalledWith("1");
    expect(screen.getByText(/managing content for:/i)).toBeInTheDocument();
    //expect(screen.getByText(/course one/i)).toBeInTheDocument();
  });

  test("switching courses loads the newly selected course", async () => {
    contentService.getCourseContent
      .mockResolvedValueOnce([
        {
          id: 101,
          title: "Module A",
          description: "First module",
          position: 1,
          lessons: [],
        },
      ])
      .mockResolvedValueOnce([
        {
          id: 202,
          title: "Module B",
          description: "Second module",
          position: 1,
          lessons: [],
        },
      ]);

    render(<TrainerContentManagerPage />);

    expect(await screen.findByText(/module a/i)).toBeInTheDocument();

    fireEvent.change(screen.getByRole("combobox"), {
      target: { value: "2" },
    });

    expect(await screen.findByText(/module b/i)).toBeInTheDocument();
    expect(contentService.getCourseContent).toHaveBeenLastCalledWith("2");
  });

  test("switching courses resets create-module form input", async () => {
    contentService.getCourseContent
      .mockResolvedValueOnce([
        {
          id: 101,
          title: "Module A",
          description: "First module",
          position: 1,
          lessons: [],
        },
      ])
      .mockResolvedValueOnce([
        {
          id: 202,
          title: "Module B",
          description: "Second module",
          position: 1,
          lessons: [],
        },
      ]);

    render(<TrainerContentManagerPage />);

    await screen.findByText(/module a/i);

    const titleInput = screen.getByPlaceholderText(/module title/i);
    const descriptionInput = screen.getByPlaceholderText(/module description/i);

    fireEvent.change(titleInput, { target: { value: "Unsaved module title" } });
    fireEvent.change(descriptionInput, {
      target: { value: "Unsaved module description" },
    });

    expect(titleInput.value).toBe("Unsaved module title");
    expect(descriptionInput.value).toBe("Unsaved module description");

    fireEvent.change(screen.getByRole("combobox"), {
      target: { value: "2" },
    });

    await screen.findByText(/module b/i);

    expect(screen.getByPlaceholderText(/module title/i).value).toBe("");
    expect(screen.getByPlaceholderText(/module description/i).value).toBe("");
  });

  test("shows error message when content fetch fails", async () => {
    contentService.getCourseContent.mockRejectedValue(
      new Error("Failed to load course content.")
    );

    render(<TrainerContentManagerPage />);

    await waitFor(() => {
      expect(
        screen.getByText(/failed to load course content/i)
      ).toBeInTheDocument();
    });
  });

  test("out-of-order content responses do not overwrite the current course", async () => {
    const firstCourseRequest = deferred();
    const secondCourseRequest = deferred();

    contentService.getCourseContent.mockImplementation((courseId) => {
      if (String(courseId) === "1") {
        return firstCourseRequest.promise;
      }
      if (String(courseId) === "2") {
        return secondCourseRequest.promise;
      }
      return Promise.resolve([]);
    });

    render(<TrainerContentManagerPage />);

    await waitFor(() => {
      expect(contentService.getCourseContent).toHaveBeenCalledWith("1");
    });

    fireEvent.change(screen.getByRole("combobox"), {
      target: { value: "2" },
    });

    await waitFor(() => {
      expect(contentService.getCourseContent).toHaveBeenCalledWith("2");
    });

    await act(async () => {
      secondCourseRequest.resolve([
        {
          id: 202,
          title: "Module B",
          description: "Second module",
          position: 1,
          lessons: [],
        },
      ]);
    });

    expect(await screen.findByText(/module b/i)).toBeInTheDocument();

    await act(async () => {
      firstCourseRequest.resolve([
        {
          id: 101,
          title: "Module A",
          description: "First module",
          position: 1,
          lessons: [],
        },
      ]);
    });

    await waitFor(() => {
      expect(screen.getByText(/module b/i)).toBeInTheDocument();
    });

    expect(screen.queryByText(/module a/i)).not.toBeInTheDocument();
  });
  
  test("switching courses while module creation is pending does not update the newly selected course", async () => {
    const createRequest = deferred();

    contentService.getCourseContent
      .mockResolvedValueOnce([
        {
          id: 101,
          title: "Module A",
          description: "First module",
          position: 1,
          lessons: [],
        },
      ])
      .mockResolvedValueOnce([
        {
          id: 202,
          title: "Module B",
          description: "Second module",
          position: 1,
          lessons: [],
        },
      ]);

    contentService.createModule.mockImplementation(() => createRequest.promise);

    render(<TrainerContentManagerPage />);

    expect(await screen.findByText(/module a/i)).toBeInTheDocument();

    fireEvent.change(screen.getByPlaceholderText(/module title/i), {
      target: { value: "Pending Module" },
    });
    fireEvent.change(screen.getByPlaceholderText(/module description/i), {
      target: { value: "Still saving" },
    });

    fireEvent.click(screen.getByRole("button", { name: /create module/i }));

    await waitFor(() => {
      expect(contentService.createModule).toHaveBeenCalledWith("1", {
        title: "Pending Module",
        description: "Still saving",
        createdBy: 42,
      });
    });

    fireEvent.change(screen.getByRole("combobox"), {
      target: { value: "2" },
    });

    expect(await screen.findByText(/module b/i)).toBeInTheDocument();

    await act(async () => {
      createRequest.resolve({
        id: 999,
        title: "Pending Module",
        description: "Still saving",
      });
    });

    await waitFor(() => {
      expect(screen.getByText(/module b/i)).toBeInTheDocument();
    });

    expect(screen.queryByText(/module a/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/module created successfully/i)).not.toBeInTheDocument();
    expect(contentService.getCourseContent).toHaveBeenCalledTimes(2);
  });

  test("create module sends createdBy from the authenticated user", async () => {
    contentService.getCourseContent
      .mockResolvedValueOnce([])
      .mockResolvedValueOnce([
        {
          id: 501,
          title: "Created Module",
          description: "Newly created module",
          position: 1,
          lessons: [],
        },
      ]);

    contentService.createModule.mockResolvedValue({
      id: 501,
      title: "Created Module",
    });

    render(<TrainerContentManagerPage />);

    await waitFor(() => {
      expect(contentService.getCourseContent).toHaveBeenCalledWith("1");
    });

    fireEvent.change(screen.getByPlaceholderText(/module title/i), {
      target: { value: "Created Module" },
    });
    fireEvent.change(screen.getByPlaceholderText(/module description/i), {
      target: { value: "Newly created module" },
    });

    fireEvent.click(screen.getByRole("button", { name: /create module/i }));

    await waitFor(() => {
      expect(contentService.createModule).toHaveBeenCalledWith("1", {
        title: "Created Module",
        description: "Newly created module",
        createdBy: 42,
      });
    });
  });
});