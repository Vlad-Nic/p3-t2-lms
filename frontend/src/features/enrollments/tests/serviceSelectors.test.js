
describe("Module 4 service selectors", () => {

    beforeEach(() => {
        jest.resetModules();
    });

    afterEach(() => {
        jest.dontMock("../../../config/apiConfig.js");
        jest.resetModules();
    });

    describe("enrollmentService", () => {

        test("selects the mock service when mock mode is enabled", () => {
            jest.doMock("../../../config/apiConfig.js", () => ({
                USE_MOCK_API: true,
                API_BASE_URL: "/api/v1"
            }));

            const { enrollmentService } =
                require("../services/enrollmentService.js");

            const { enrollmentMock } =
                require("../mocks/enrollmentMock.js");

            expect(enrollmentService).toBe(enrollmentMock);
        });

        test("selects the real API when mock mode is disabled", () => {
            jest.doMock("../../../config/apiConfig.js", () => ({
                USE_MOCK_API: false,
                API_BASE_URL: "/api/v1"
            }));

            const { enrollmentService } =
                require("../services/enrollmentService.js");

            const { enrollmentApi } =
                require("../services/enrollmentApi.js");

            expect(enrollmentService).toBe(enrollmentApi);
        });
    });

    describe("assessmentService", () => {

        test("selects the mock service when mock mode is enabled", () => {
            jest.doMock("../../../config/apiConfig.js", () => ({
                USE_MOCK_API: true,
                API_BASE_URL: "/api/v1"
            }));

            const { assessmentService } =
                require("../services/assessmentService.js");

            const { assessmentMock } =
                require("../mocks/assessmentMock.js");

            expect(assessmentService).toBe(assessmentMock);
        });

        test("selects the real API when mock mode is disabled", () => {
            jest.doMock("../../../config/apiConfig.js", () => ({
                USE_MOCK_API: false,
                API_BASE_URL: "/api/v1"
            }));

            const { assessmentService } =
                require("../services/assessmentService.js");

            const { assessmentApi } =
                require("../services/assessmentApi.js");

            expect(assessmentService).toBe(assessmentApi);
        });
    });
});
