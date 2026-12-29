import { useState } from "react";
import Button from "../../../components/atoms/Button.jsx";
import ChatMessage from "../components/molecules/ChatMessage.jsx";
import { askQuestion, MAX_QUESTION_LENGTH, MIN_QUESTION_LENGTH } from "../services/assistantApi.js";
import "../assistant.css";

function messageFor(error) {
    switch (error?.status) {
        case 400:
            return "The assistant could not read that question. Please rephrase it.";
        case 401:
            return "Please sign in again to use the assistant.";
        case 403:
            return "You do not have access to this content.";
        case 429:
            return "Too many questions at once. Please wait a moment and try again.";
        case 502:
        case 503:
            return "The assistant is not available right now. Please try again later.";
        case 504:
            return "The assistant took too long to answer. Please try again.";
        default:
            return "Unable to get an answer. Please try again.";
    }
}

export default function AssistantPage({ ask = askQuestion }) {
    const [messages, setMessages] = useState([]);
    const [question, setQuestion] = useState("");
    const [sessionId, setSessionId] = useState(null);
    const [pending, setPending] = useState(false);
    const [error, setError] = useState(null);

    async function send(text) {
        setError(null);
        setPending(true);
        try {
            const result = await ask({ question: text, sessionId });
            setMessages((current) => [
                ...current,
                { role: "assistant", text: result.answer, sources: result.sources, grounded: result.grounded },
            ]);
            setSessionId(result.sessionId);
        } catch (failure) {
            setError({ message: messageFor(failure), question: text });
        } finally {
            setPending(false);
        }
    }

    function handleSubmit(event) {
        event.preventDefault();
        if (pending) return;
        const text = question.trim();
        if (text.length < MIN_QUESTION_LENGTH) {
            setError({ message: `Please enter at least ${MIN_QUESTION_LENGTH} characters.` });
            return;
        }
        setMessages((current) => [...current, { role: "user", text }]);
        setQuestion("");
        send(text);
    }

    function handleKeyDown(event) {
        if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) {
            handleSubmit(event);
        }
    }

    function startOver() {
        setMessages([]);
        setSessionId(null);
        setError(null);
    }

    return (
        <article aria-label="Knowledge assistant" className="m4-theme m4-page m5-chat">
            <header className="m4-page-header m4-page-header--structured">
                <div className="m4-page-header-content">
                    <h1 className="m4-page-title">Knowledge assistant</h1>
                    <p className="m4-page-description">
                        Ask about courses, policies and learning materials. Answers come from approved documents.
                    </p>
                </div>
                {messages.length > 0 && (
                    <Button className="m4-button-secondary" disabled={pending} onClick={startOver}>
                        New conversation
                    </Button>
                )}
            </header>

            <div role="log" aria-label="Conversation" aria-busy={pending}>
                {messages.length === 0 && <p className="m5-chat-empty">Your conversation will appear here.</p>}
                <ol className="m5-chat-messages">
                    {messages.map((message, index) => (
                        <ChatMessage key={index} message={message} />
                    ))}
                </ol>
            </div>

            {pending && <p role="status" className="m5-chat-pending">Looking for an answer...</p>}

            {error && (
                <div role="alert" className="m4-feedback-message m4-feedback-message--error">
                    <span className="m4-feedback-message-text">{error.message}</span>
                    {error.question && (
                        <Button className="m4-button-secondary" onClick={() => send(error.question)}>
                            Try again
                        </Button>
                    )}
                </div>
            )}

            <form className="m5-chat-form" aria-label="Ask the assistant" onSubmit={handleSubmit} noValidate>
                <label htmlFor="assistant-question">Your question</label>
                <textarea
                    id="assistant-question"
                    value={question}
                    maxLength={MAX_QUESTION_LENGTH}
                    rows={3}
                    aria-describedby="assistant-question-help"
                    onChange={(event) => setQuestion(event.target.value)}
                    onKeyDown={handleKeyDown}
                />
                <small id="assistant-question-help">Press Enter to send, Shift+Enter for a new line.</small>
                <Button type="submit" className="m4-button-primary" disabled={pending}>
                    {pending ? "Asking..." : "Ask"}
                </Button>
            </form>
        </article>
    );
}
