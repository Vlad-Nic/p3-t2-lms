import { USE_MOCK_API } from "../../../config/apiConfig.js";
import { enrollmentApi } from "./enrollmentApi.js";
import { enrollmentMock } from "../mocks/enrollmentMock.js";

export const enrollmentService = USE_MOCK_API
    ? enrollmentMock
    : enrollmentApi;