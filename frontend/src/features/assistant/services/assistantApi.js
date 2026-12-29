import { apiClient } from "../../../services/apiClient.js";

export const MIN_QUESTION_LENGTH = 3;
export const MAX_QUESTION_LENGTH = 4000;

export async function askQuestion({ question, sessionId = null }, client = apiClient) {
    const body = sessionId ? { question, session_id: sessionId } : { question };
    const result = await client.post("/ask", body);
    if (typeof result?.answer !== "string" || !Array.isArray(result.sources)) {
        throw new Error("Expected an answer with sources");
    }
    return {
        answer: result.answer,
        sources: result.sources.map((source) => ({
            document: source.document,
            chunkId: source.chunk_id,
            page: source.page ?? null,
            section: source.section ?? null,
        })),
        grounded: result.grounded === true,
        sessionId: result.session_id ?? null,
    };
}
