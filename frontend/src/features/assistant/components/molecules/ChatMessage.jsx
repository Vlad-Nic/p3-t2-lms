import SourceList from "./SourceList.jsx";

export default function ChatMessage({ message }) {
    const fromUser = message.role === "user";

    return (
        <li className={`m5-chat-message m5-chat-message--${message.role}`}>
            <strong className="m5-chat-author">{fromUser ? "You" : "Assistant"}</strong>
            <p className="m5-chat-text">{message.text}</p>
            {!fromUser && !message.grounded && (
                <p className="m5-chat-note">This answer is not confirmed by an approved document.</p>
            )}
            {!fromUser && <SourceList sources={message.sources} />}
        </li>
    );
}
