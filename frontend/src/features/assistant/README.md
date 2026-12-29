# M5 Knowledge assistant frontend

Page at `/assistant` for every logged-in user. The call is in `services/assistantApi.js`.

- Ask: `POST /api/v1/ask` with `{ question, session_id }`. The gateway sends it to the P4 app
  (repo p4-rag-assistant).
- Follow-up questions send back the `session_id` from the last answer. New conversation drops it.
- Answers with `grounded: false` show a note that no approved document confirms them.
- Sources show the document name, page and section. There are no links yet, because P4 has no
  route that opens a document.
- The conversation is kept in memory only. Leaving the page clears it.
