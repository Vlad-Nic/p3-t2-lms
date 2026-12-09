import "@testing-library/jest-dom";
import { TextEncoder, TextDecoder } from "node:util";

// React Router 7 needs TextEncoder/TextDecoder, which Jest's jsdom environment lacks.
if (typeof globalThis.TextEncoder === "undefined") {
    globalThis.TextEncoder = TextEncoder;
    globalThis.TextDecoder = TextDecoder;
}
