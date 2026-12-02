# Note editing

Status: ready-for-agent

## Problem Statement

A **Note** can only be added or deleted. Fixing a typo, adding a detail after an interview, or flagging a **Note** as important (or unflagging it) means deleting it and re-adding it. That loses its creation time and moves it to the end of the list, which is ordered oldest first.

## Solution

A **User** can replace a **Note**'s content and important flag in place. The **Note** keeps its id, its creation time and its position in the list.

## User Stories

1. As a **User**, I want to fix a typo in a **Note**, so that my notes stay readable without being recreated.
2. As a **User**, I want to add details to a **Note** after the fact, so that my notes on an **Interview** stay in one place.
3. As a **User**, I want to flag an existing **Note** as important, so that I can highlight it later without rewriting it.
4. As a **User**, I want to unflag a **Note** that is no longer important, so that the flag stays meaningful.
5. As a **User**, I want an edited **Note** to keep its creation time and its place in the list, so that the notes still read as a timeline.
6. As a **User**, I want an edited **Note** to be rejected if its content is blank or too long, so that I get the same rules as when adding one.
7. As a **User**, I want to edit only my own **Notes**, so that no one else can change what I wrote.
8. As a **User**, I want another **User**'s **Note** to look like it doesn't exist when I try to edit it, so that ids can't be probed.
9. As a client developer, I want the edit to return the updated **Note**, so that I can update my view without fetching the list again.
10. As a client developer, I want leaving out `important` to mean "not important", as it does on create, so that one request shape serves both create and edit forms.
11. As a client developer, I want a **Note** id combined with the wrong **Job Application** id to return 404, so that the URL hierarchy means something.
12. As a client developer, I want the endpoint documented in Swagger UI with its errors, so that I can build the edit form against it.
13. As a **User**, I want an edited **Note** to show when it was last changed, once **Notes** have an `updatedAt`, so that I can tell edited notes apart from untouched ones.

## Implementation Decisions

- **Endpoint**: `PUT /api/job-applications/{jobApplicationId}/notes/{noteId}`. It is a full replacement of the editable fields, matching how `PUT` works on **Job Applications**.
- **Request**: the existing `NoteRequest` with its validation (content required, not blank, at most 2000 characters). An omitted or null `important` becomes false, exactly as on create. So editing content without sending `important` clears the flag. That is deliberate: `PUT` replaces, and clients send the current value to keep it.
- **Response**: 200 with the existing `NoteResponse`.
- **Ownership**: the same rule the notes service applies on delete. First load the **Job Application** by id and owner: if it is missing or belongs to someone else, return the job-application 404. Then load the **Note** by id within that **Job Application**: if it is missing or under a different **Job Application**, return the note 404.
- **Entity**: the **Note** entity gains a method that replaces content and the important flag. `createdAt` is never touched. The service changes the managed entity inside a transaction, with no explicit save, as the job application update already does.
- **updatedAt**: if the statuses-and-dates work has already added `updatedAt` to **Notes**, a successful edit moves it forward. This spec does not add `updatedAt` itself.
- **OpenAPI**: summary "Edit a note", with 200, 400 and 404 responses referencing the shared error responses. The 401 is inherited from the controller.
- **README**: add a row to the API overview table.

## Testing Decisions

- One seam, the HTTP API: new cases in `NotesApiTest`, following its existing create, delete and ownership tests.
- **Success**: 200 with the new content and flag. A follow-up list shows the edited **Note** with the same id and `createdAt`, in its original position.
- **Default flag**: editing a **Note** that was important, without sending `important`, returns `important: false`.
- **Validation**: 400 with a `content` field error for blank content and for content over 2000 characters. A follow-up list shows the **Note** unchanged.
- **Ownership**:
  - Another **User** editing my **Note** gets 404, and the **Note** is unchanged.
  - My **Note** id under my other **Job Application** gets 404.
  - An unknown **Note** id gets 404.
- Prior art: `NotesApiTest` (`delete_fromAnotherUser_returns404`, `delete_fromAnotherJobApplication_returns404`, `create_withBlankContent_…`, `create_withoutImportant_defaultsToFalse`).

## Out of Scope

- Partial updates (`PATCH`).
- Moving a **Note** to a different **Job Application**.
- Edit history or showing what changed.
- Adding `updatedAt` to **Notes**. That belongs to statuses-and-dates.

## Further Notes

- This spec is independent of statuses-and-dates. If both land, whichever lands second adds the `updatedAt` assertion for a **Note** edit.
