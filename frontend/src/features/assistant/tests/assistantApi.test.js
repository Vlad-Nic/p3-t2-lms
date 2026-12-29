import { askQuestion } from "../services/assistantApi.js";

const sessionId = "20000000-0000-4000-8000-000000000001";
const response = {
    answer: "A programming language.",
    sources: [{ document: "java.pdf", chunk_id: "java-v1-p004-c02", page: 4, section: null }],
    grounded: true,
    session_id: sessionId,
    request_id: "req-1",
};

function fakeClient(result = response) {
    return { post: jest.fn().mockResolvedValue(result) };
}

test("posts the question and returns the answer in frontend names", async () => {
    const client = fakeClient();

    await expect(askQuestion({ question: "What is Java?" }, client)).resolves.toEqual({
        answer: "A programming language.",
        sources: [{ document: "java.pdf", chunkId: "java-v1-p004-c02", page: 4, section: null }],
        grounded: true,
        sessionId,
    });
    expect(client.post).toHaveBeenCalledWith("/ask", { question: "What is Java?" });
});

test("sends the session of a follow-up question", async () => {
    const client = fakeClient();
    await askQuestion({ question: "And Spring?", sessionId }, client);
    expect(client.post).toHaveBeenCalledWith("/ask", { question: "And Spring?", session_id: sessionId });
});

test("only an explicit true counts as grounded", async () => {
    const result = await askQuestion({ question: "What is Java?" }, fakeClient({ answer: "x", sources: [] }));
    expect(result).toEqual({ answer: "x", sources: [], grounded: false, sessionId: null });
});

test.each([
    ["nothing", null],
    ["no answer", { sources: [] }],
    ["no sources", { answer: "x" }],
])("rejects a response with %s", async (_label, body) => {
    await expect(askQuestion({ question: "What is Java?" }, fakeClient(body))).rejects.toThrow(
        "Expected an answer with sources",
    );
});
