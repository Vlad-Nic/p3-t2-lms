import { USE_MOCK_API } from "../../../config/apiConfig.js";
import { assessmentApi } from "./assessmentApi.js";
import { assessmentMock } from "../mocks/assessmentMock.js";

export const assessmentService = USE_MOCK_API
    ? assessmentMock
    : assessmentApi;