# The API docs are checked against every test response

Clients generate their types from the OpenAPI document, so it must say exactly what the server sends. Every response an integration test receives is validated against it (`ResponseMatchesDocs`): an undocumented status, a body the schema rejects or a field the schema doesn't list fails the test, and a request the server accepts with a query parameter the document refuses fails too. The document is also committed as `docs/openapi.json`, and `OpenApiSnapshotTest` fails when it drifts from what the server serves, so every change to the docs shows in a pull request's diff.

## Considered Options

- **Trusting the annotations to describe the server**: what the project did first. The `docs-drift` tickets found the document promising an empty body where the server sent `problem+json`, and listing fields the server never sent.
